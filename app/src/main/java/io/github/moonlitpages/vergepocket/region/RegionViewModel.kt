package io.github.moonlitpages.vergepocket.region

import android.app.Application
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.moonlitpages.vergepocket.VergePocketApp
import io.github.moonlitpages.vergepocket.region.carrier.CarrierConfigManager
import io.github.moonlitpages.vergepocket.region.carrier.OperationState
import io.github.moonlitpages.vergepocket.region.carrier.PrivilegedShell
import io.github.moonlitpages.vergepocket.region.carrier.ShizukuHelper
import io.github.moonlitpages.vergepocket.region.carrier.toSimCardsUserMessage
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfile
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import io.github.moonlitpages.vergepocket.region.data.TargetCities
import io.github.moonlitpages.vergepocket.region.model.SimCardInfo
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    val targetCountry: String = "",
    val targetProfile: TargetCountryProfile? = null,
    val targetCityId: String = "",
    val syncSystemLocale: Boolean = false,
    val previousSystemLocales: String = "",
    val consistency: LocationConsistencySnapshot = LocationConsistencySnapshot(),
    val syncingTarget: Boolean = false,
    val syncReport: String? = null,
)

/**
 * Host-side controller for the embedded privileged backend and carrier override.
 * All provider/ADB/Telephony work runs off the main thread.
 */
class RegionViewModel(application: Application) : AndroidViewModel(application) {
    private data class RegionSettingsView(
        val targetCountry: String,
        val targetCityId: String,
        val customTargetProfile: String,
        val syncSystemLocale: Boolean,
        val previousSystemLocales: String,
    )

    private val app: VergePocketApp get() = getApplication()
    private val _ui = MutableStateFlow(RegionUiState())
    val ui = _ui.asStateFlow()

    private var pollJob: Job? = null
    private var screenActive = false
    private var simsLoadAttempted = false
    private var lastSnapshotRunning: Boolean? = null
    private var mockRestoreChecked = false
    private var mockRestoreInFlight = false

    init {
        viewModelScope.launch {
            app.container.settingsStore.settings
                .map {
                    RegionSettingsView(
                        targetCountry = it.targetCountry,
                        targetCityId = it.targetCityId,
                        customTargetProfile = it.customTargetProfile,
                        syncSystemLocale = it.syncSystemLocale,
                        previousSystemLocales = it.previousSystemLocales,
                    )
                }
                .distinctUntilChanged()
                .collect { settings ->
                    val code = settings.targetCountry
                    val customJson = settings.customTargetProfile
                    val custom = code == TargetCountryProfiles.CUSTOM_KEY
                    val profile = if (custom) {
                        TargetCountryProfiles.decodeCustom(customJson)
                    } else {
                        TargetCountryProfiles.forCode(code)
                    }?.let {
                        TargetCities.apply(it, settings.targetCityId, allowPresets = true, includeOwnCity = custom)
                    }
                    _ui.update {
                        it.copy(
                            targetCountry = code,
                            targetProfile = profile,
                            targetCityId = settings.targetCityId,
                            syncSystemLocale = settings.syncSystemLocale,
                            previousSystemLocales = settings.previousSystemLocales,
                        )
                    }
                    refreshConsistency()
                }
        }
    }

    fun setScreenActive(active: Boolean) {
        screenActive = active
        if (active) {
            mockRestoreChecked = false
            startPolling()
            refreshConsistency()
            viewModelScope.launch { maybeRestoreMockGps() }
        } else {
            stopPolling()
        }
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
        val wasRunning = lastSnapshotRunning == true
        lastSnapshotRunning = snapshot.running
        _ui.update { it.copy(snapshot = snapshot, initialLoading = false) }
        if (snapshot.running) {
            if (!wasRunning) refreshConsistency()
            val bridgeError = withContext(Dispatchers.IO) { ensureBridge() }
            if (bridgeError != null) {
                _ui.update { it.copy(message = bridgeError) }
            } else {
                if (!simsLoadAttempted && _ui.value.sims.isEmpty() && !_ui.value.simsLoading) {
                    simsLoadAttempted = true
                    loadSimsInternal()
                }
                // Retry after a previous bridge failure instead of waiting
                // for another running/not-running transition that may never
                // arrive (the service snapshot can already report running
                // before its Binder/authorization is ready).
                if (!mockRestoreChecked) {
                    viewModelScope.launch { maybeRestoreMockGps() }
                }
            }
        } else {
            simsLoadAttempted = false
            if (_ui.value.sims.isNotEmpty() || _ui.value.simsError != null) {
                _ui.update { it.copy(sims = emptyList(), simsError = null, simsLoading = false) }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Target-country location consistency
    // ---------------------------------------------------------------------

    fun selectTargetCountry(code: String) {
        if (code == TargetCountryProfiles.CUSTOM_KEY) {
            viewModelScope.launch {
                val settings = app.container.settingsStore.settings.first()
                val profile = TargetCountryProfiles.decodeCustom(settings.customTargetProfile) ?: run {
                    post("请先编辑自定义目标档案")
                    return@launch
                }
                app.container.settingsStore.setTargetCountry(TargetCountryProfiles.CUSTOM_KEY)
                app.container.settingsStore.setTargetCity("")
                _ui.update {
                    it.copy(
                        targetCountry = TargetCountryProfiles.CUSTOM_KEY,
                        targetProfile = profile,
                        targetCityId = "",
                        syncReport = null,
                    )
                }
                refreshConsistency()
            }
            return
        }
        val profile = TargetCountryProfiles.forCode(code) ?: return
        viewModelScope.launch {
            app.container.settingsStore.setTargetCountry(profile.code)
            app.container.settingsStore.setTargetCity("")
            _ui.update {
                it.copy(
                    targetCountry = profile.code,
                    targetProfile = profile,
                    targetCityId = "",
                    syncReport = null,
                )
            }
            refreshConsistency()
        }
    }

    /** Validates and saves a user-authored target profile, then selects it. */
    fun saveCustomProfile(raw: TargetCountryProfile) {
        val profile = TargetCountryProfiles.validateCustom(raw) ?: run {
            post("自定义档案无效：国家码需两位字母、时区需有效 IANA（如 Asia/Tokyo）、语言标签如 ja-JP、纬度 -90..90、经度 -180..180")
            return
        }
        viewModelScope.launch {
            app.container.settingsStore.setCustomTargetProfile(TargetCountryProfiles.encode(profile))
            app.container.settingsStore.setTargetCountry(TargetCountryProfiles.CUSTOM_KEY)
            app.container.settingsStore.setTargetCity("")
            _ui.update {
                it.copy(
                    targetCountry = TargetCountryProfiles.CUSTOM_KEY,
                    targetProfile = profile,
                    targetCityId = "",
                    syncReport = null,
                )
            }
            refreshConsistency()
        }
    }

    /** Applies a major-city preset within the current country; no-op for a custom profile. */
    fun setTargetCity(cityId: String) {
        val state = _ui.value
        val base = state.targetProfile ?: return
        val custom = state.targetCountry == TargetCountryProfiles.CUSTOM_KEY
        val chosen = TargetCities.selected(base, cityId, allowPresets = true, includeOwnCity = custom)
        viewModelScope.launch {
            app.container.settingsStore.setTargetCity(chosen.id)
            _ui.update {
                it.copy(
                    targetCityId = chosen.id,
                    targetProfile = TargetCities.apply(base, chosen.id, allowPresets = true, includeOwnCity = custom),
                    syncReport = null,
                )
            }
            refreshConsistency()
        }
    }

    /** Re-reads timezone, locale, TikTok permissions and (when available) mock GPS state. */
    fun refreshConsistency() {
        viewModelScope.launch {
            val device = withContext(Dispatchers.IO) { LocationConsistencyReader.read(app) }
            val mock = withContext(Dispatchers.IO) { detectMockGps() }
            _ui.update { it.copy(consistency = device.copy(mockGpsActive = mock)) }
        }
    }

    private fun detectMockGps(): Boolean? {
        if (_ui.value.snapshot?.running != true) return null
        if (ensureBridge() != null) return null
        // grep exits 1 when the mock provider is absent: treat that as false.
        return PrivilegedShell.runBestEffort("dumpsys location 2>/dev/null | grep -m1 'gps provider \\[mock\\]'")
    }

    /**
     * Applies the selected target profile to all device-side signals the shell
     * backend can change. Failures are reported per step and never stop the
     * remaining steps. The VPN exit node is switched separately by MainViewModel.
     */
    fun applyTargetCountry() {
        val profile = _ui.value.targetProfile ?: run {
            post("请先选择目标国家")
            return
        }
        if (_ui.value.syncingTarget) return
        viewModelScope.launch {
            _ui.update { it.copy(syncingTarget = true, syncReport = null) }
            val report = withContext(Dispatchers.IO) { runTargetSync(profile) }
            if (_ui.value.snapshot?.running == true) {
                val gpsApplied = withContext(Dispatchers.IO) { detectMockGps() == true }
                withContext(Dispatchers.IO) {
                    val stored = if (!gpsApplied) {
                        ""
                    } else if (_ui.value.targetCountry == TargetCountryProfiles.CUSTOM_KEY) {
                        TargetCountryProfiles.CUSTOM_KEY
                    } else {
                        profile.code
                    }
                    app.container.settingsStore.setMockGpsCountry(stored)
                }
                mockRestoreChecked = true
            }
            _ui.update { it.copy(syncingTarget = false, syncReport = report) }
            refreshConsistency()
        }
    }

    fun setSyncSystemLocale(enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { app.container.settingsStore.setSyncSystemLocale(enabled) }
            post(
                if (enabled) {
                    "已开启系统语言/地区自动切换：下次“应用目标国家”会同时切换整机语言（会改变所有应用的界面语言）。"
                } else {
                    "已关闭系统语言/地区自动切换；已经切换过的语言可用“恢复原系统语言”还原。"
                }
            )
        }
    }

    fun restoreSystemLocale() {
        if (_ui.value.syncingTarget) return
        viewModelScope.launch {
            _ui.update { it.copy(syncingTarget = true) }
            val report = withContext(Dispatchers.IO) {
                val previous = app.container.settingsStore.settings.first().previousSystemLocales
                if (previous.isBlank()) return@withContext "没有已保存的原系统语言可恢复。"
                if (_ui.value.snapshot?.running != true) {
                    return@withContext "特权服务未运行：请先启动特权服务后再恢复原系统语言/地区。"
                }
                ensureBridge()?.let {
                    return@withContext "特权服务 Binder 不可用：$it；请重启特权服务后重试。"
                }
                try {
                    val result = SystemLocaleSync.apply(app, previous)
                    app.container.settingsStore.setPreviousSystemLocales("")
                    "已恢复原系统语言/地区 → ${result.after}（自动切换开关保持不变）"
                } catch (e: Exception) {
                    "恢复原系统语言/地区失败：${e.message?.take(180)}"
                }
            }
            _ui.update { it.copy(syncingTarget = false, syncReport = report) }
            mockRestoreChecked = true
            refreshConsistency()
        }
    }

    private suspend fun runTargetSync(profile: TargetCountryProfile): String {
        val lines = mutableListOf<String>()
        lines += "目标：${profile.code} · ${profile.name}（${profile.timezone} · ${profile.locale}）"
        val snapshot = _ui.value.snapshot
        if (snapshot?.running != true) {
            lines += "特权服务未运行：请先完成步骤 1 启动服务，再点“应用目标国家”以同步 SIM / 时区 / TikTok 语言 / 定位权限 / 模拟 GPS。"
            return lines.joinToString("\n")
        }
        val bridgeError = ensureBridge()
        if (bridgeError != null) {
            lines += "特权服务 Binder 不可用：$bridgeError；请启动/重启特权服务后重试。"
            return lines.joinToString("\n")
        }
        if (!OperationState.begin()) {
            lines += "另一个区域配置操作正在进行，请稍候重试。"
            return lines.joinToString("\n")
        }
        try {
            lines += syncSims(profile)
            lines += syncTimezone(profile)
            lines += syncSystemLocale(profile)
            val apps = withContext(Dispatchers.IO) { LocationConsistencyReader.read(app).tiktokApps }
            lines += syncTiktokApps(profile, apps)
            lines += syncLocationAndGps(profile, snapshot)
            lines += "设备指纹：硬件/ROM Build 指纹保持真机原值（配置层不可改）；已尝试对齐 TikTok 应用语言、时区、SIM 与 VPN 出口；系统语言/地区在开启自动切换时已设为 ${profile.locale}，未开启时可在系统设置手动设为 ${profile.locale}。"
        } finally {
            OperationState.end()
        }
        return lines.joinToString("\n")
    }

    private suspend fun syncSims(profile: TargetCountryProfile): String {
        return try {
            val sims = CarrierConfigManager.getSimCards(app)
            if (sims.isEmpty()) return "SIM：未检测到活动 SIM，未写入运营商覆盖（需先插入/启用 SIM）。"
            for (sim in sims) {
                CarrierConfigManager.setCarrierConfig(app, sim.subId, profile.code, profile.defaultCarrier)
            }
            delay(300)
            val refreshed = CarrierConfigManager.getSimCards(app)
            _ui.update { it.copy(sims = refreshed, simsError = null) }
            val carrierNote = profile.defaultCarrier?.let { " · $it" } ?: "（该国家无预设运营商名，仅覆盖国家码）"
            "SIM ${sims.joinToString("/") { "SIM${it.slot}" }} → ${profile.code}$carrierNote"
        } catch (e: Exception) {
            "SIM 覆盖失败：${e.toRegionMessage()}；可在步骤 2 手动保存目标国家码与运营商名。"
        }
    }

    private fun syncTimezone(profile: TargetCountryProfile): String {
        return try {
            PrivilegedShell.run("settings put global auto_time_zone 0")
            PrivilegedShell.run("cmd alarm set-timezone ${profile.timezone}")
            "时区 → ${profile.timezone}（已关闭自动时区，避免网络时间再次改回）"
        } catch (e: Exception) {
            "时区同步失败：${e.message?.take(140)}；可在系统设置 → 日期和时间手动设为 ${profile.timezone}"
        }
    }

    private suspend fun syncSystemLocale(profile: TargetCountryProfile): String {
        val settings = withContext(Dispatchers.IO) { app.container.settingsStore.settings.first() }
        if (!settings.syncSystemLocale) {
            val current = withContext(Dispatchers.IO) { LocationConsistencyReader.read(app).systemLocale }
            return "系统语言/地区：未启用自动切换（当前 ${current.ifBlank { "未知" }}；可手动设置或打开“同时切换系统语言/地区”）"
        }
        return try {
            val result = SystemLocaleSync.apply(app, profile.locale)
            val changed = !result.before.equals(result.after, ignoreCase = true)
            if (changed && settings.previousSystemLocales.isBlank()) {
                app.container.settingsStore.setPreviousSystemLocales(result.before)
            }
            if (changed) {
                "系统语言/地区 → ${result.after}（原值 ${result.before}；可用“恢复原系统语言”还原）"
            } else {
                "系统语言/地区 → ${result.after}（已对齐）"
            }
        } catch (e: Exception) {
            "系统语言/地区切换失败：${e.message?.take(180)}；可在系统设置 → 系统 → 语言和输入法手动设为 ${profile.locale}"
        }
    }

    private fun syncTiktokApps(profile: TargetCountryProfile, apps: List<TiktokAppInfo>): String {
        if (apps.isEmpty()) {
            return "未检测到受支持的 TikTok 应用：安装并登录正版 TikTok 后再同步应用语言与定位权限（本应用不内置 TikTok）。"
        }
        val lines = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            for (appInfo in apps) {
                runCatching {
                    PrivilegedShell.run("cmd locale set-app-locales ${appInfo.packageName} --locales ${profile.locale}")
                }.onSuccess {
                    lines += "${appInfo.packageName} 应用语言 → ${profile.locale}"
                }.onFailure {
                    lines += "设置 ${appInfo.packageName} 应用语言失败：${it.message?.take(100)}；可在系统设置中手动切换语言"
                }
            }
        } else {
            lines += "Android 13 以下无法单独设置 TikTok 应用语言；请手动把系统语言设为 ${profile.locale} 附近的目标语言。"
        }
        for (appInfo in apps) {
            val granted = runCatching {
                PrivilegedShell.run("pm grant ${appInfo.packageName} android.permission.ACCESS_FINE_LOCATION")
                PrivilegedShell.run("pm grant ${appInfo.packageName} android.permission.ACCESS_COARSE_LOCATION")
            }.isSuccess
            PrivilegedShell.runBestEffort("appops set ${appInfo.packageName} android:fine_location allow")
            PrivilegedShell.runBestEffort("appops set ${appInfo.packageName} android:coarse_location allow")
            if (granted) {
                lines += "${appInfo.packageName} 定位权限 → 已授予（精确 + 大致位置）"
            } else {
                lines += "授予 ${appInfo.packageName} 定位权限失败；请到 系统设置 → 应用 → TikTok → 权限 → 位置 手动允许。"
            }
        }
        return lines.joinToString("\n")
    }

    private fun syncLocationAndGps(profile: TargetCountryProfile, snapshot: PrivilegedSnapshot): String {
        val lines = mutableListOf<String>()
        if (PrivilegedShell.runBestEffort("cmd location set-location-enabled true")) {
            lines += "系统定位总开关 → 开"
        } else {
            lines += "无法自动打开系统定位总开关；请在快捷设置/系统设置中手动打开“位置信息”。"
        }
        return try {
            val uid = snapshot.uid.coerceAtLeast(0)
            PrivilegedShell.runBestEffort("appops set $uid android:mock_location allow")
            PrivilegedShell.runBestEffort("cmd location providers remove-test-provider gps")
            PrivilegedShell.runBestEffort("cmd location providers remove-test-provider network")
            PrivilegedShell.run("cmd location providers add-test-provider gps --requiresSatellite --supportsAltitude --supportsSpeed --supportsBearing")
            PrivilegedShell.run("cmd location providers set-test-provider-enabled gps true")
            PrivilegedShell.run("cmd location providers set-test-provider-location gps --location ${profile.latitude},${profile.longitude} --accuracy 30")
            PrivilegedShell.run("cmd location providers add-test-provider network --requiresNetwork")
            PrivilegedShell.run("cmd location providers set-test-provider-enabled network true")
            PrivilegedShell.run("cmd location providers set-test-provider-location network --location ${profile.latitude},${profile.longitude} --accuracy 50")
            lines += "模拟 GPS → ${profile.latitude}, ${profile.longitude}（${profile.city}；gps + network 测试提供者；重启后在特权服务可用时打开解锁页会自动恢复）"
            lines.joinToString("\n")
        } catch (e: Exception) {
            lines += "模拟 GPS 失败：${e.message?.take(140)}；可在开发者选项选择模拟位置应用，或手动设为 ${profile.latitude},${profile.longitude}。"
            lines.joinToString("\n")
        }
    }

    fun removeMockGps() {
        viewModelScope.launch {
            if (_ui.value.snapshot?.running != true) {
                post("请先启动内嵌特权服务，再移除模拟 GPS")
                return@launch
            }
            val removed = withContext(Dispatchers.IO) {
                if (ensureBridge() != null) return@withContext false
                runCatching {
                    PrivilegedShell.runBestEffort("cmd location providers remove-test-provider gps")
                    PrivilegedShell.runBestEffort("cmd location providers remove-test-provider network")
                }.isSuccess
            }
            if (!removed) {
                post("移除模拟 GPS 失败；请确认特权服务仍在运行后重试")
                return@launch
            }
            withContext(Dispatchers.IO) { app.container.settingsStore.setMockGpsCountry("") }
            mockRestoreChecked = true
            _ui.update { it.copy(syncReport = "已移除模拟 GPS 测试提供者，系统恢复真实/网络定位。") }
            refreshConsistency()
        }
    }

    /**
     * The shell test providers disappear on reboot. Remember the country the
     * user intended and, once the privileged service is available again,
     * re-apply the full device-side target sync (SIM, timezone, TikTok app
     * locale/permissions and mock GPS).
     */
    private suspend fun maybeRestoreMockGps() {
        if (mockRestoreChecked || mockRestoreInFlight) return
        if (_ui.value.snapshot?.running != true) return
        mockRestoreInFlight = true
        try {
            val settings = withContext(Dispatchers.IO) {
                runCatching { app.container.settingsStore.settings.first() }.getOrNull()
            } ?: return
            val desired = settings.mockGpsCountry
            if (desired.isBlank()) {
                mockRestoreChecked = true
                return
            }
            val profile = if (desired == TargetCountryProfiles.CUSTOM_KEY) {
                TargetCountryProfiles.decodeCustom(settings.customTargetProfile)
            } else {
                TargetCountryProfiles.forCode(desired)
            }?.let {
                TargetCities.apply(
                    it,
                    settings.targetCityId,
                    allowPresets = true,
                    includeOwnCity = desired == TargetCountryProfiles.CUSTOM_KEY,
                )
            }
            if (profile == null) {
                mockRestoreChecked = true
                return
            }
            // Stay unchecked while the bridge is unavailable so applySnapshot
            // retries on a later poll once the Binder/authorization is ready.
            if (ensureBridge() != null) return
            mockRestoreChecked = true
            if (detectMockGps() == true) return
            try {
                // Re-apply all device-side target settings (SIM override, timezone,
                // TikTok app locale/permissions, mock GPS), not only GPS: the same
                // marker is used to detect that test providers disappeared after a
                // reboot, when the other overrides may need restoration too.
                // runTargetSync() owns OperationState.begin()/end() itself;
                // holding it here would make the sync reject itself as busy.
                val result = withContext(Dispatchers.IO) { runTargetSync(profile) }
                val restored = detectMockGps() == true
                if (!result.contains("另一个区域配置操作正在进行")) {
                    mockRestoreChecked = true
                } else {
                    mockRestoreChecked = false
                }
                _ui.update {
                    val prefix = if (restored) {
                        "已自动恢复目标国家系统同步（目标 ${profile.code} · ${profile.name}）\n"
                    } else {
                        "自动恢复目标国家系统同步失败\n"
                    }
                    it.copy(syncReport = ((it.syncReport?.takeIf { report -> report.isNotBlank() }?.plus("\n")) ?: "") + prefix + result)
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(syncReport = "自动恢复目标国家系统同步失败：${e.toRegionMessage()}")
                }
            } finally {
                refreshConsistency()
            }
        } finally {
            mockRestoreInFlight = false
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
