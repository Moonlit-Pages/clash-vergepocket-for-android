package io.github.moonlitpages.vergepocket.region

import android.app.Application
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.moonlitpages.vergepocket.VergePocketApp
import io.github.moonlitpages.vergepocket.region.carrier.CarrierConfigManager
import io.github.moonlitpages.vergepocket.region.carrier.OperationState
import io.github.moonlitpages.vergepocket.region.carrier.ShizukuHelper
import io.github.moonlitpages.vergepocket.region.carrier.toSimCardsUserMessage
import io.github.moonlitpages.vergepocket.region.model.SimCardInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.integration.EmbeddedShizuku
import rikka.shizuku.Shizuku

data class RegionUiState(
    val snapshot: PrivilegedSnapshot? = null,
    val initialLoading: Boolean = true,
    val sims: List<SimCardInfo> = emptyList(),
    val simsLoading: Boolean = false,
    val simsError: String? = null,
    val applyingSlot: Int? = null,
    val pairingRequested: Boolean = false,
    val message: String? = null,
)

/**
 * Host-side controller for the embedded privileged backend and carrier override.
 * All provider/ADB/Telephony work runs off the main thread.
 */
class RegionViewModel(application: Application) : AndroidViewModel(application) {
    private val app: VergePocketApp get() = getApplication()
    private val _ui = MutableStateFlow(RegionUiState())
    val ui = _ui.asStateFlow()

    private var pollJob: Job? = null
    private var screenActive = false
    private var simsLoadAttempted = false

    fun setScreenActive(active: Boolean) {
        screenActive = active
        if (active) startPolling() else stopPolling()
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive && screenActive) {
                pollOnce()
                delay(2_000)
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    private suspend fun pollOnce() {
        val result = withContext(Dispatchers.IO) { runCatching { call("snapshot") } }
        result.fold(
            onSuccess = { applySnapshot(it) },
            onFailure = { error ->
                _ui.update {
                    it.copy(
                        initialLoading = false,
                        message = if (it.snapshot == null) "内嵌特权服务不可用：${error.toRegionMessage()}" else it.message,
                    )
                }
            },
        )
    }

    fun refreshNow() {
        if (!screenActive) screenActive = true
        if (pollJob?.isActive != true) startPolling()
    }

    private suspend fun applySnapshot(snapshot: PrivilegedSnapshot) {
        _ui.update { it.copy(snapshot = snapshot, initialLoading = false) }
        if (snapshot.running) {
            val bridgeError = withContext(Dispatchers.IO) { ensureBridge() }
            if (bridgeError != null) {
                _ui.update { it.copy(message = bridgeError) }
            } else if (!simsLoadAttempted && _ui.value.sims.isEmpty() && !_ui.value.simsLoading) {
                simsLoadAttempted = true
                loadSimsInternal()
            }
        } else {
            simsLoadAttempted = false
            if (_ui.value.sims.isNotEmpty() || _ui.value.simsError != null) {
                _ui.update { it.copy(sims = emptyList(), simsError = null, simsLoading = false) }
            }
        }
    }

    private fun call(command: String, args: Bundle = Bundle()): PrivilegedSnapshot {
        val reply = EmbeddedShizuku.manage(app, command, args)
        val protocol = reply.getInt("protocolVersion", 0)
        require(protocol == 1) { "不兼容的内嵌特权服务协议版本：$protocol" }
        val expected = reply.getString("applicationId")
        require(expected == null || expected == app.packageName) { "内嵌特权服务标识与当前应用不一致" }
        return PrivilegedSnapshot(
            protocolVersion = protocol,
            running = reply.getBoolean("running", false),
            uid = reply.getInt("uid", -1),
            launchMode = reply.getString("launchMode") ?: "unknown",
            busy = reply.getBoolean("busy", false),
            operation = reply.getString("operation") ?: "idle",
            errorCode = reply.getString("errorCode")?.takeIf { it.isNotBlank() },
            output = reply.getString("output") ?: "",
            pairingSupported = reply.getBoolean("pairingSupported", false),
            wirelessDebuggingEnabled = if (reply.containsKey("wirelessDebuggingEnabled")) reply.getBoolean("wirelessDebuggingEnabled") else null,
            pairingNotificationsEnabled = reply.getBoolean("pairingNotificationsEnabled", false),
            notificationPairingState = reply.getString("notificationPairingState") ?: "idle",
            adbAccess = reply.getString("adbAccess") ?: "unknown",
            applicationId = expected ?: "",
            lastPairedAt = reply.getLong("lastPairedAt", 0L),
            writeSecureSettings = reply.getBoolean("writeSecureSettings", false),
            readAtElapsedMs = reply.getLong("readAtElapsedMs", 0L),
        )
    }

    private fun ensureBridge(): String? {
        val service = runCatching { EmbeddedShizuku.getService(app) }.getOrNull()
            ?: return "特权服务尚未运行或 Binder 尚未就绪"
        val serverBinder = service.asBinder()
        val current = Shizuku.getBinder()
        if (current == null || !current.pingBinder()) {
            runCatching { Shizuku.onBinderReceived(serverBinder, app.packageName) }
        }
        if (!Shizuku.pingBinder()) return "特权服务 Binder 不可用"
        if (!ShizukuHelper.hasPermission()) return "特权服务已运行，但本应用尚未获得其 API 授权"
        return null
    }

    // ---------------------------------------------------------------------
    // Pairing and backend lifecycle
    // ---------------------------------------------------------------------

    fun pair(portText: String, pairingCode: String) {
        val port = portText.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            post("配对端口必须是 1 到 65535 的整数")
            return
        }
        val code = pairingCode.trim()
        if (code.length != 6 || code.any { !it.isDigit() }) {
            post("配对码必须是系统弹窗中的 6 位数字")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { call("pair", Bundle().apply { putInt("port", port); putString("code", code) }) }
            }
            result.fold(
                onSuccess = {
                    _ui.update { state -> state.copy(pairingRequested = false) }
                    applySnapshot(it)
                },
                onFailure = { post("发起配对失败：${it.toRegionMessage()}") },
            )
        }
    }

    fun startNotificationPairing(onStarted: () -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { call("pair_notification") } }
            result.fold(
                onSuccess = {
                    _ui.update { state -> state.copy(pairingRequested = true) }
                    applySnapshot(it)
                    onStarted()
                },
                onFailure = {
                    _ui.update { state -> state.copy(pairingRequested = false) }
                    post("发起通知配对失败：${it.toRegionMessage()}")
                },
            )
        }
    }

    fun cancelNotificationPairing() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { call("cancel_pair_notification") } }
            result.fold(
                onSuccess = {
                    _ui.update { state -> state.copy(pairingRequested = false) }
                    applySnapshot(it)
                },
                onFailure = { post("取消配对失败：${it.toRegionMessage()}") },
            )
        }
    }

    fun startService(root: Boolean = false) {
        viewModelScope.launch {
            val args = Bundle().apply {
                putBoolean("root", root)
                putBoolean("restart", _ui.value.snapshot?.running == true)
            }
            val result = withContext(Dispatchers.IO) { runCatching { call("start", args) } }
            result.fold(
                onSuccess = { applySnapshot(it) },
                onFailure = { post("启动特权服务失败：${it.toRegionMessage()}") },
            )
        }
    }

    fun stopService() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { call("stop") } }
            result.fold(
                onSuccess = { applySnapshot(it) },
                onFailure = { post("停止特权服务失败：${it.toRegionMessage()}") },
            )
        }
    }

    fun cancelOperation() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { call("cancel") } }
            result.fold(
                onSuccess = { applySnapshot(it) },
                onFailure = { post("取消失败：${it.toRegionMessage()}") },
            )
        }
    }

    // ---------------------------------------------------------------------
    // SIM carrier override
    // ---------------------------------------------------------------------

    fun refreshSims() {
        if (_ui.value.simsLoading) return
        viewModelScope.launch {
            try {
                _ui.update { it.copy(simsLoading = true, simsError = null) }
                loadSimsInternal()
            } catch (e: Exception) {
                _ui.update { it.copy(simsLoading = false, simsError = e.toRegionMessage()) }
            }
        }
    }

    private suspend fun loadSimsInternal() {
        _ui.update { it.copy(simsLoading = true, simsError = null) }
        try {
            val sims = withContext(Dispatchers.IO) {
                val bridgeError = ensureBridge()
                if (bridgeError != null) throw IllegalStateException(bridgeError)
                if (!OperationState.begin()) throw IllegalStateException("另一个区域配置操作正在进行，请稍候")
                try {
                    CarrierConfigManager.getSimCards(app)
                } finally {
                    OperationState.end()
                }
            }
            _ui.update { it.copy(sims = sims, simsLoading = false, simsError = null) }
        } catch (e: Exception) {
            _ui.update { it.copy(simsLoading = false, simsError = e.toRegionMessage()) }
        }
    }

    fun applyOverride(slot: Int, countryCodeText: String, carrierName: String) {
        if (_ui.value.snapshot?.running != true) {
            post("请先启动内嵌特权服务")
            return
        }
        if (_ui.value.applyingSlot != null) return
        val countryCode = countryCodeText.trim().uppercase()
        if (countryCode.length != 2 || countryCode.any { !it.isLetter() }) {
            post("国家码必须是两个字母（ISO 3166-1 alpha-2），例如 US 或 JP")
            return
        }
        if (!OperationState.begin()) {
            post("另一个区域配置操作正在进行，请稍候")
            return
        }
        _ui.update { it.copy(applyingSlot = slot) }
        viewModelScope.launch {
            try {
                val sims = withContext(Dispatchers.IO) {
                    try {
                        val bridgeError = ensureBridge()
                        if (bridgeError != null) throw IllegalStateException(bridgeError)
                        val sim = CarrierConfigManager.getSimCards(app).firstOrNull { it.slot == slot }
                            ?: throw IllegalStateException("SIM 卡槽 $slot 当前没有可用的活动 SIM")
                        CarrierConfigManager.setCarrierConfig(
                            app,
                            sim.subId,
                            countryCode,
                            carrierName.trim().takeIf { it.isNotEmpty() },
                        )
                        delay(300)
                        CarrierConfigManager.getSimCards(app)
                    } finally {
                        OperationState.end()
                    }
                }
                val nameSuffix = carrierName.trim().takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""
                _ui.update {
                    it.copy(
                        sims = sims,
                        simsError = null,
                        applyingSlot = null,
                        message = "SIM $slot 已写入区域覆盖：$countryCode$nameSuffix",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(applyingSlot = null, message = "保存失败：${e.toRegionMessage()}") }
            }
        }
    }

    fun restoreOverride(slot: Int) {
        if (_ui.value.snapshot?.running != true) {
            post("请先启动内嵌特权服务")
            return
        }
        if (_ui.value.applyingSlot != null) return
        if (!OperationState.begin()) {
            post("另一个区域配置操作正在进行，请稍候")
            return
        }
        _ui.update { it.copy(applyingSlot = slot) }
        viewModelScope.launch {
            try {
                val sims = withContext(Dispatchers.IO) {
                    try {
                        val bridgeError = ensureBridge()
                        if (bridgeError != null) throw IllegalStateException(bridgeError)
                        val sim = CarrierConfigManager.getSimCards(app).firstOrNull { it.slot == slot }
                            ?: throw IllegalStateException("SIM 卡槽 $slot 当前没有可用的活动 SIM")
                        CarrierConfigManager.resetCarrierConfig(app, sim.subId)
                        delay(300)
                        CarrierConfigManager.getSimCards(app)
                    } finally {
                        OperationState.end()
                    }
                }
                _ui.update {
                    it.copy(
                        sims = sims,
                        simsError = null,
                        applyingSlot = null,
                        message = "SIM $slot 的运营商配置覆盖已还原",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(applyingSlot = null, message = "还原失败：${e.toRegionMessage()}") }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Messages
    // ---------------------------------------------------------------------

    fun clearMessage() {
        _ui.update { it.copy(message = null) }
    }

    private fun post(message: String) {
        _ui.update { it.copy(message = message) }
    }

    private fun Throwable.toRegionMessage(): String {
        val message = (cause?.message ?: message).orEmpty().trim()
        return when {
            message.isBlank() -> "未知错误"
            message.contains("management_unavailable") -> "内嵌特权服务组件不可用"
            message.contains("Permission") || message.contains("permission") || message.contains("SecurityException") ->
                "权限不足或当前系统/厂商限制了该操作"
            else -> toSimCardsUserMessage()
        }
    }
}
