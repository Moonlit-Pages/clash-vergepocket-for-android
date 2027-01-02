package io.github.moonlitpages.vergepocket.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.moonlitpages.vergepocket.VergePocketApp
import io.github.moonlitpages.vergepocket.core.AiProtocolException
import io.github.moonlitpages.vergepocket.core.AiProtocol
import io.github.moonlitpages.vergepocket.core.ApplyMode
import io.github.moonlitpages.vergepocket.core.ChatMessage
import io.github.moonlitpages.vergepocket.core.ChatPromptEnhancer
import io.github.moonlitpages.vergepocket.core.ClashConfig
import io.github.moonlitpages.vergepocket.core.ConfigMerger
import io.github.moonlitpages.vergepocket.core.ConfigPatch
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.core.ExitCountryProbe
import io.github.moonlitpages.vergepocket.core.Issue
import io.github.moonlitpages.vergepocket.core.OpenAiClient
import io.github.moonlitpages.vergepocket.core.ProfileMeta
import io.github.moonlitpages.vergepocket.core.ProfileSource
import io.github.moonlitpages.vergepocket.core.SubscriptionInfoFormat
import io.github.moonlitpages.vergepocket.core.SubscriptionUserInfo
import io.github.moonlitpages.vergepocket.core.Severity
import io.github.moonlitpages.vergepocket.core.ValidationReport
import io.github.moonlitpages.vergepocket.core.sha256Hex
import io.github.moonlitpages.vergepocket.data.AppSettings
import io.github.moonlitpages.vergepocket.engine.MihomoEngine
import io.github.moonlitpages.vergepocket.engine.TrafficSample
import io.github.moonlitpages.vergepocket.region.TikTokRules
import io.github.moonlitpages.vergepocket.region.TikTokConnectionDiagnostics
import io.github.moonlitpages.vergepocket.region.data.CountryExitPlanner
import io.github.moonlitpages.vergepocket.region.data.ExitGroup
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfile
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import io.github.moonlitpages.vergepocket.vpn.VergeVpnService
import io.github.moonlitpages.vergepocket.vpn.VpnPhase
import io.github.moonlitpages.vergepocket.vpn.VpnRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private data class SubscriptionDownload(val yaml: String, val info: SubscriptionUserInfo?)

    private val app: VergePocketApp get() = getApplication()
    private val container = app.container
    private val repo = container.configRepository
    private val settingsStore = container.settingsStore
    private val secretStore = container.secretStore
    private val _ui = MutableStateFlow(UiState())
    val ui = _ui.asStateFlow()

    private var openToken = 0
    private val pendingChats = HashSet<String>()
    private var trafficJob: Job? = null
    private var enhanceJob: Job? = null

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    init {
        viewModelScope.launch {
            VpnRuntime.notice.filterNotNull().collect { notice ->
                _ui.update { it.copy(message = notice) }
                VpnRuntime.notice.value = null
            }
        }
        viewModelScope.launch {
            refreshSecretState()
            val profiles = withContext(Dispatchers.IO) { repo.ensureInitialized() }
            val settings = settingsStore.settings.first()
            val active = profiles.firstOrNull { it.id == settings.activeProfileId } ?: profiles.first()
            if (active.id != settings.activeProfileId) settingsStore.setActiveProfile(active.id)
            val yaml = withContext(Dispatchers.IO) { repo.readYaml(active.id) } ?: ClashConfig.TEMPLATE_YAML
            _ui.update {
                it.copy(
                    bootstrapped = true,
                    profiles = profiles,
                    active = active,
                    activeYaml = yaml,
                    activeReport = ConfigValidator.validateText(yaml).report,
                    settings = settings.copy(activeProfileId = active.id),
                    phase = VpnRuntime.phase.value,
                )
            }
            startRuntimeCollectors()
            refreshGroups()
        }
    }

    private fun startRuntimeCollectors() {
        // RegionViewModel and other writers update DataStore directly. Keep the
        // shared UI state current so returning to Settings never shows stale
        // locale/provider/fingerprint switches.
        viewModelScope.launch {
            settingsStore.settings.collect { stored ->
                _ui.update { it.copy(settings = stored) }
            }
        }
        viewModelScope.launch {
            VpnRuntime.exitGuardStatus.collect { status ->
                _ui.update { it.copy(exitGuard = status) }
            }
        }
        viewModelScope.launch {
            VpnRuntime.phase.collect { phase ->
                _ui.update {
                    it.copy(
                        phase = phase,
                        traffic = if (phase is VpnPhase.Running) it.traffic else TrafficSample(),
                        exitProbe = if (phase is VpnPhase.Running) it.exitProbe else ExitProbeState(),
                    )
                }
                refreshGroups()
            }
        }
        trafficJob?.cancel()
        trafficJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                if (VpnRuntime.phase.value is VpnPhase.Running) {
                    val sample = withContext(Dispatchers.IO) { MihomoEngine.traffic() }
                    _ui.update { it.copy(traffic = sample) }
                }
            }
        }
    }

    private suspend fun refreshSecretState() {
        val key = withContext(Dispatchers.IO) { secretStore.loadApiKey() }
        val stored = secretStore.hasStoredApiKey()
        _ui.update { it.copy(apiKeyStored = stored, apiKeyAvailable = key != null) }
    }

    private fun post(message: String) {
        _ui.update { it.copy(message = message) }
    }

    fun clearMessage() {
        _ui.update { it.copy(message = null) }
    }

    fun showMessage(text: String) {
        post(text)
    }

    fun dismissImportFailure() {
        _ui.update { it.copy(importFailure = null) }
    }

    fun dismissOnboarding() {
        _ui.update { it.copy(settings = it.settings.copy(onboardingDone = true)) }
        viewModelScope.launch { settingsStore.setOnboardingDone(true) }
    }

    // ---------------------------------------------------------------------
    // Profiles
    // ---------------------------------------------------------------------

    fun openProfile(id: String) {
        val token = ++openToken
        viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) { repo.loadProfiles().firstOrNull { it.id == id } }
            val yaml = withContext(Dispatchers.IO) { repo.readYaml(id) }
            val messages = withContext(Dispatchers.IO) { repo.loadChat(id) }
            if (token != openToken) return@launch
            if (meta == null || yaml == null) {
                post("配置不存在或已被删除")
                return@launch
            }
            _ui.update {
                it.copy(
                    opened = OpenedProfile(
                        meta = meta,
                        yaml = yaml,
                        report = ConfigValidator.validateText(yaml).report,
                        messages = messages,
                        chatBusy = id in pendingChats,
                    ),
                )
            }
        }
    }

    fun closeProfile() {
        openToken++
        _ui.update { it.copy(opened = null) }
    }

    fun createBlankProfile(name: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val meta = withContext(Dispatchers.IO) {
                    repo.create(name, ClashConfig.TEMPLATE_YAML, ProfileSource.MANUAL)
                }
                _ui.update { it.copy(profiles = it.profiles + meta, message = "已新建配置「${meta.name}」") }
                onCreated(meta.id)
            } catch (e: Exception) {
                post(e.message?.take(160) ?: "新建失败")
            }
        }
    }

    fun renameProfile(id: String, name: String) {
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) { repo.rename(id, name) }
                _ui.update { state ->
                    state.copy(
                        profiles = state.profiles.map { if (it.id == id) updated else it },
                        active = if (state.active?.id == id) updated else state.active,
                        opened = if (state.opened?.meta?.id == id) state.opened.copy(meta = updated) else state.opened,
                        message = "已重命名",
                    )
                }
            } catch (e: Exception) {
                post(e.message?.take(160) ?: "重命名失败")
            }
        }
    }

    fun deleteProfile(id: String) {
        viewModelScope.launch {
            try {
                var profiles = withContext(Dispatchers.IO) { repo.delete(id) }
                var active = _ui.value.active
                if (active?.id == id) {
                    if (profiles.isEmpty()) profiles = withContext(Dispatchers.IO) { repo.ensureInitialized() }
                    active = profiles.first()
                    settingsStore.setActiveProfile(active.id)
                    val yaml = withContext(Dispatchers.IO) { repo.readYaml(active.id) } ?: ClashConfig.TEMPLATE_YAML
                    _ui.update {
                        it.copy(active = active, activeYaml = yaml, activeReport = ConfigValidator.validateText(yaml).report)
                    }
                    reloadIfRunning()
                }
                _ui.update { state ->
                    state.copy(
                        profiles = profiles,
                        opened = if (state.opened?.meta?.id == id) null else state.opened,
                        message = "配置已删除",
                    )
                }
            } catch (e: Exception) {
                post(e.message?.take(160) ?: "删除失败")
            }
        }
    }

    fun activateProfile(id: String) {
        val meta = _ui.value.profiles.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val yaml = withContext(Dispatchers.IO) { repo.readYaml(id) } ?: return@launch
            val report = ConfigValidator.validateText(yaml).report
            if (!report.ok) {
                post("配置存在校验错误，无法设为当前：${report.errors.firstOrNull()?.display().orEmpty()}")
                return@launch
            }
            val config = ConfigValidator.validateText(yaml).config
            val mode = config?.string("mode")?.takeIf { it in MODES } ?: _ui.value.settings.mode
            withContext(Dispatchers.IO) {
                settingsStore.setActiveProfile(id)
                settingsStore.setMode(mode)
            }
            _ui.update { state ->
                state.copy(
                    active = meta,
                    activeYaml = yaml,
                    activeReport = report,
                    settings = state.settings.copy(activeProfileId = id, mode = mode),
                    message = "当前配置已切换为「${meta.name}」",
                )
            }
            reloadIfRunning()
        }
    }

    // ---------------------------------------------------------------------
    // Opened profile/YAML edits
    // ---------------------------------------------------------------------

    private fun applyValidatedYaml(
        profileId: String,
        yaml: String,
        report: ValidationReport,
        source: ProfileSource? = null,
        onSaved: (() -> Unit)? = null,
        modeOverride: String? = null,
    ) {
        val opened = _ui.value.opened
        if (opened == null || opened.meta.id != profileId) return
        _ui.update { state ->
            val current = state.opened
            if (current != null && current.meta.id == profileId) {
                val isActive = state.active?.id == profileId
                state.copy(
                    opened = current.copy(yaml = yaml, report = report),
                    activeYaml = if (isActive) yaml else state.activeYaml,
                    activeReport = if (isActive) report else state.activeReport,
                )
            } else {
                state
            }
        }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) { repo.writeYaml(profileId, yaml, source = source) }
                _ui.update { state ->
                    val active = if (state.active?.id == profileId) updated else state.active
                    val current = state.opened
                    state.copy(
                        profiles = state.profiles.map { if (it.id == profileId) updated else it },
                        active = active,
                        opened = if (current?.meta?.id == profileId) current.copy(meta = updated) else current,
                    )
                }
                if (modeOverride != null && _ui.value.active?.id == profileId && modeOverride != _ui.value.settings.mode) {
                    withContext(Dispatchers.IO) { settingsStore.setMode(modeOverride) }
                    _ui.update { state -> state.copy(settings = state.settings.copy(mode = modeOverride)) }
                }
                reloadIfRunning()
                onSaved?.invoke()
            } catch (e: Exception) {
                post("保存失败：${e.message?.take(160) ?: "未知错误"}")
            }
        }
    }

    /** Validates and commits YAML for the currently opened profile. Returns an error for the UI, or null. */
    fun commitOpenedYaml(newYaml: String, source: ProfileSource? = null, modeOverride: String? = null): String? {
        val opened = _ui.value.opened ?: return "未打开配置"
        val outcome = ConfigValidator.validateText(newYaml)
        if (outcome.config == null || !outcome.report.ok) {
            return outcome.report.errors.firstOrNull()?.display() ?: "配置未通过校验"
        }
        applyValidatedYaml(opened.meta.id, newYaml, outcome.report, source, modeOverride = modeOverride)
        return null
    }

    private fun mutateOpened(block: (ClashConfig) -> Unit): String? {
        val opened = _ui.value.opened ?: return "未打开配置"
        val config = ConfigValidator.validateText(opened.yaml).config ?: return "当前 YAML 无法解析"
        return try {
            block(config)
            commitOpenedYaml(config.toYaml())
        } catch (e: Exception) {
            e.message?.take(160) ?: "操作失败"
        }
    }

    fun upsertProxy(proxy: Map<String, Any?>, originalName: String?): String? =
        mutateOpened { it.upsertProxy(proxy, originalName) }

    fun deleteProxy(name: String): String? = mutateOpened { it.removeProxy(name) }

    fun upsertGroup(group: Map<String, Any?>, originalName: String?): String? =
        mutateOpened { it.upsertGroup(group, originalName) }

    fun deleteGroup(name: String): String? = mutateOpened { it.removeGroup(name) }

    fun addRule(rule: String): String? = mutateOpened { it.addRule(rule) }

    fun updateRule(index: Int, rule: String): String? = mutateOpened { it.updateRule(index, rule) }

    fun deleteRule(index: Int): String? = mutateOpened { it.removeRule(index) }

    fun moveRule(index: Int, delta: Int): String? = mutateOpened { it.moveRule(index, delta) }

    fun updateBaseSettings(portText: String, allowLan: Boolean, ipv6: Boolean, logLevel: String): String? {
        val port = portText.trim().toIntOrNull() ?: return "mixed-port 必须是整数"
        if (port !in 0..65535) return "mixed-port 必须在 0 到 65535 之间"
        if (logLevel !in setOf("debug", "info", "warning", "error", "silent")) return "日志级别无效"
        return mutateOpened { config ->
            config.setValue("mixed-port", port)
            config.setValue("allow-lan", allowLan)
            config.setValue("ipv6", ipv6)
            config.setValue("log-level", logLevel)
        }
    }

    /**
     * Adds curated TikTok domains to the active configuration, using the first
     * PROXY/select group and placing the rules before the first MATCH rule.
     * Existing rules and manual edits are preserved; VPN reload is requested
     * when a tunnel is already running.
     */
    fun addTikTokRulesToActive(): String? {
        val state = _ui.value
        val active = state.active ?: return "还没有当前配置，请先新建或导入配置"
        val outcome = ConfigValidator.validateText(state.activeYaml)
        val config = outcome.config ?: return "当前配置无法解析，无法加入 TikTok 规则"
        if (!outcome.report.ok) {
            return "当前配置存在校验错误，请先修复：${outcome.report.errors.firstOrNull()?.display().orEmpty()}"
        }
        val target = TikTokRules.targetGroup(config, _ui.value.settings.tiktokExitGroup)
            ?: return "当前配置没有策略组。请先创建一个 select 策略组（例如 PROXY），再添加 TikTok 规则"
        val added = TikTokRules.addTo(config, target)
        if (added == 0) {
            post("当前配置已经包含 TikTok 代理规则，无需重复添加")
            return null
        }
        val yaml = config.toYaml()
        val validation = ConfigValidator.validateText(yaml)
        if (validation.config == null || !validation.report.ok) {
            return "加入 TikTok 规则后校验失败：${validation.report.errors.firstOrNull()?.display().orEmpty()}"
        }
        _ui.update { current ->
            val isActive = current.active?.id == active.id
            val opened = current.opened
            current.copy(
                activeYaml = if (isActive) yaml else current.activeYaml,
                activeReport = if (isActive) validation.report else current.activeReport,
                opened = if (opened?.meta?.id == active.id) opened.copy(yaml = yaml, report = validation.report) else opened,
                message = "已向 $target 添加 $added 条 TikTok 直连代理规则",
            )
        }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) { repo.writeYaml(active.id, yaml) }
                _ui.update { current ->
                    val opened = current.opened
                    current.copy(
                        profiles = current.profiles.map { if (it.id == active.id) updated else it },
                        active = if (current.active?.id == active.id) updated else current.active,
                        opened = if (opened?.meta?.id == active.id) opened.copy(meta = updated) else opened,
                    )
                }
                reloadIfRunning()
            } catch (e: Exception) {
                post("保存 TikTok 规则失败：${e.message?.take(160) ?: "未知错误"}")
            }
        }
        return null
    }

    // ---------------------------------------------------------------------
    // Import and subscription
    // ---------------------------------------------------------------------

    fun importFromUri(uri: Uri, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                val (rawName, text) = withContext(Dispatchers.IO) { readDocument(uri) }
                importTextInternal(rawName, text, ProfileSource.IMPORT, null, onCreated)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false) }
                post(e.message?.take(200) ?: "读取文件失败")
            }
        }
    }

    fun importFromUrl(rawName: String, rawUrl: String, onCreated: (String) -> Unit) {
        val url = rawUrl.trim()
        val parsed = url.toHttpUrlOrNull()
        if (parsed == null || parsed.scheme !in setOf("http", "https") || parsed.host.isBlank()) {
            post("订阅地址格式无效，需要 http:// 或 https:// 开头")
            return
        }
        if (parsed.scheme == "http" && !OpenAiClient.isLocalOrPrivateHost(parsed.host)) {
            post("订阅地址可能包含访问令牌：公网地址必须使用 HTTPS，只有本机/局域网地址允许 HTTP")
            return
        }
        val fallbackName = parsed.host
        val name = cleanName(rawName).ifBlank { fallbackName }
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                val download = withContext(Dispatchers.IO) { downloadSubscription(url) }
                importTextInternal(name, download.yaml, ProfileSource.SUBSCRIPTION, url, onCreated, subscription = download.info)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false) }
                post(e.message?.take(200) ?: "订阅导入失败")
            }
        }
    }

    fun refreshSubscription(profileId: String) {
        val meta = _ui.value.profiles.firstOrNull { it.id == profileId } ?: return
        val url = meta.sourceUrl
        if (url.isNullOrBlank()) {
            post("该配置没有订阅地址")
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                val download = withContext(Dispatchers.IO) { downloadSubscription(url) }
                val downloaded = download.yaml
                val originalReport = ConfigValidator.validateText(downloaded).report
                if (!originalReport.ok) {
                    _ui.update { it.copy(busy = false) }
                    post("订阅已下载但校验失败，未覆盖当前配置：${originalReport.errors.firstOrNull()?.display().orEmpty()}")
                    return@launch
                }
                val auto = TikTokRules.prepareForSubscription(downloaded, _ui.value.settings.tiktokExitGroup)
                val text = auto.yaml
                val report = if (auto.added > 0) ConfigValidator.validateText(text).report else originalReport
                if (!report.ok) {
                    _ui.update { it.copy(busy = false) }
                    post("订阅自动补充 TikTok 规则后校验失败，未覆盖当前配置：${report.errors.firstOrNull()?.display().orEmpty()}")
                    return@launch
                }
                val updated = withContext(Dispatchers.IO) {
                    repo.writeYaml(
                        profileId,
                        text,
                        source = ProfileSource.SUBSCRIPTION,
                        sourceUrl = url,
                        subscription = download.info,
                    )
                }
                _ui.update { state ->
                    val active = if (state.active?.id == profileId) updated else state.active
                    val opened = state.opened
                    state.copy(
                        busy = false,
                        profiles = state.profiles.map { if (it.id == profileId) updated else it },
                        active = active,
                        activeYaml = if (active?.id == profileId) text else state.activeYaml,
                        activeReport = if (active?.id == profileId) report else state.activeReport,
                        opened = if (opened?.meta?.id == profileId) opened.copy(meta = updated, yaml = text, report = report) else opened,
                        message = "订阅已更新（${report.warnings.size} 条警告）" +
                            if (auto.added > 0) "，已自动补充 ${auto.added} 条 TikTok 代理规则（${auto.target}）" else "",
                    )
                }
                reloadIfRunning()
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false) }
                post(e.message?.take(200) ?: "订阅更新失败")
            }
        }
    }

    private fun importTextInternal(
        name: String,
        text: String,
        source: ProfileSource,
        sourceUrl: String?,
        onCreated: (String) -> Unit,
        subscription: SubscriptionUserInfo? = null,
    ) {
        val originalReport = ConfigValidator.validateText(text).report
        if (!originalReport.ok) {
            _ui.update { it.copy(busy = false, importFailure = formatImportFailure(originalReport)) }
            return
        }
        val auto = if (source == ProfileSource.SUBSCRIPTION) {
            TikTokRules.prepareForSubscription(text, _ui.value.settings.tiktokExitGroup)
        } else null
        val prepared = auto?.yaml ?: text
        val added = auto?.added ?: 0
        val report = if (added > 0) ConfigValidator.validateText(prepared).report else originalReport
        if (!report.ok) {
            _ui.update { it.copy(busy = false, importFailure = formatImportFailure(report)) }
            return
        }
        viewModelScope.launch {
            try {
                val meta = withContext(Dispatchers.IO) { repo.create(name, prepared, source, sourceUrl, subscription) }
                _ui.update {
                    it.copy(
                        busy = false,
                        profiles = it.profiles + meta,
                        message = "已导入「${meta.name}」" +
                            if (report.warnings.isEmpty()) "" else "（${report.warnings.size} 条警告）" +
                            if (added > 0) "，已自动补充 $added 条 TikTok 代理规则（${auto?.target}）" else "",
                    )
                }
                onCreated(meta.id)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false) }
                post(e.message?.take(200) ?: "保存导入配置失败")
            }
        }
    }

    private fun formatImportFailure(report: ValidationReport): String = buildString {
        append("YAML 未通过校验，没有保存或覆盖任何配置。\n")
        if (report.warnings.isNotEmpty()) append("\n另有 ${report.warnings.size} 条警告。\n")
        append("\n")
        report.errors.take(12).forEach { append("• ").append(it.display()).append('\n') }
        if (report.errors.size > 12) append("… 另有 ${report.errors.size - 12} 项错误\n")
    }

    private fun readDocument(uri: Uri): Pair<String, String> {
        var name = "导入的配置"
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index)?.let { name = it }
            }
        }
        val stream = app.contentResolver.openInputStream(uri) ?: throw IllegalStateException("无法打开所选文件")
        stream.use {
            return cleanName(name.substringBeforeLast('.')) to stripBom(readTextLimited(it))
        }
    }

    private fun downloadSubscription(url: String): SubscriptionDownload {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "clash-verge/2.6.1")
            .header("Accept", "application/yaml, text/yaml, text/plain, */*")
            .get()
            .build()
        var lastRetryable: String? = null
        for (attempt in 0..1) {
            try {
                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val retryable = response.code == 429 || response.code in 500..599
                        if (retryable && attempt == 0) {
                            lastRetryable = "HTTP ${response.code}"
                            return@use
                        }
                        val suffix = when (response.code) {
                            429 -> "，请求过多，请稍后再试"
                            in 500..599 -> "，服务暂时不可用，请稍后重试"
                            else -> ""
                        }
                        throw IllegalStateException("订阅下载失败（HTTP ${response.code}$suffix）")
                    }
                    val length = response.body?.contentLength() ?: -1
                    if (length > MAX_DOWNLOAD_BYTES) throw IllegalStateException("订阅内容超过大小上限（约 1 MB）")
                    val stream = response.body?.byteStream() ?: throw IllegalStateException("订阅响应为空")
                    val info = SubscriptionInfoFormat.parse(response.header("subscription-userinfo"))
                    return SubscriptionDownload(stripBom(readTextLimited(stream)), info)
                }
            } catch (e: IllegalStateException) {
                throw e
            } catch (e: Exception) {
                // Do not include the request URL (subscription tokens live there) in user-visible errors.
                lastRetryable = "网络错误"
                if (attempt == 1) {
                    throw IllegalStateException("订阅下载失败，请检查网络、地址，或稍后重试")
                }
            }
        }
        throw IllegalStateException("订阅下载失败（${lastRetryable ?: "未知原因"}），请稍后重试")
    }

    private fun readTextLimited(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_DOWNLOAD_BYTES) throw IllegalStateException("内容超过大小上限（约 1 MB）")
            out.write(buffer, 0, count)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun stripBom(text: String): String = if (text.startsWith("\uFEFF")) text.substring(1) else text

    private fun cleanName(raw: String): String =
        raw.filterNot { it.isISOControl() }.trim().take(60).ifBlank { "导入的配置" }

    // ---------------------------------------------------------------------
    // AI chat
    // ---------------------------------------------------------------------

    fun sendChat(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val state = _ui.value
        val opened = state.opened ?: return
        if (opened.chatBusy || opened.chatEnhancing) return
        if (!state.apiKeyAvailable) {
            post("请先在“设置”中保存 API Key")
            return
        }
        if (state.settings.apiBaseUrl.isBlank() || state.settings.apiModel.isBlank()) {
            post("请先在“设置”中填写 Base URL 与模型名")
            return
        }
        val profileId = opened.meta.id
        val currentYaml = opened.yaml
        val compact = AiProtocol.usesCompactMode(currentYaml)
        val userMessage = ChatMessage(role = "user", content = text, at = System.currentTimeMillis())
        val withUser = opened.messages + userMessage
        pendingChats += profileId
        _ui.update { s ->
            if (s.opened?.meta?.id == profileId) s.copy(opened = s.opened.copy(messages = withUser, chatBusy = true)) else s
        }
        persistChat(profileId, withUser)
        viewModelScope.launch {
            var messages = withUser
            try {
                val apiKey = withContext(Dispatchers.IO) { secretStore.loadApiKey() }
                if (apiKey == null) {
                    messages = messages + errorMessage("无法读取已保存的 API Key，请在设置中重新保存")
                } else {
                    val apiMessages = withContext(Dispatchers.IO) {
                        if (compact) AiProtocol.buildCompactMessages(withUser, currentYaml)
                        else AiProtocol.buildMessages(withUser, currentYaml)
                    }
                    val settings = _ui.value.settings
                    val result = container.openAiClient.chat(settings.apiBaseUrl, settings.apiModel, apiKey, apiMessages)
                    result.fold(
                        onSuccess = { content ->
                            messages = try {
                                val reply = AiProtocol.parseReply(content)
                                val proposal = if (compact) {
                                    if (reply.yaml != null) {
                                        throw AiProtocolException("大型配置只接受局部补丁，但模型返回了完整 YAML，请重试")
                                    }
                                    reply.patch?.let { patch ->
                                        val base = ConfigValidator.validateText(currentYaml).config
                                            ?: throw AiProtocolException("当前配置无法解析，无法应用补丁")
                                        ConfigPatch.apply(base, patch).toYaml()
                                    }
                                } else {
                                    reply.yaml
                                }
                                val issues = if (proposal != null) {
                                    ConfigValidator.validateText(proposal).report.errors.map { it.display() }
                                } else {
                                    emptyList()
                                }
                                messages + ChatMessage(
                                    role = "assistant",
                                    content = reply.reply,
                                    proposalYaml = proposal,
                                    baseHash = if (proposal != null) sha256Hex(currentYaml) else null,
                                    proposalIssues = issues,
                                    proposalExact = compact && proposal != null,
                                    at = System.currentTimeMillis(),
                                )
                            } catch (e: Exception) {
                                val prefix = if (compact) "模型响应处理失败" else "模型响应解析失败"
                                messages + errorMessage("$prefix：${e.message?.take(200) ?: "格式错误"}")
                            }
                        },
                        onFailure = { error ->
                            messages = messages + errorMessage("请求失败：${error.message?.take(240) ?: "未知错误"}")
                        },
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                messages = messages + errorMessage("请求失败：${e.message?.take(240) ?: "未知错误"}")
            } finally {
                pendingChats -= profileId
                _ui.update { s ->
                    if (s.opened?.meta?.id == profileId) {
                        s.copy(opened = s.opened.copy(messages = messages, chatBusy = false))
                    } else {
                        s
                    }
                }
                persistChat(profileId, messages)
            }
        }
    }

    fun fixProposal(index: Int) {
        val opened = _ui.value.opened ?: return
        val message = opened.messages.getOrNull(index) ?: return
        if (message.proposalIssues.isEmpty()) return
        val errors = message.proposalIssues.joinToString("\n") { "- $it" }
        val format = if (AiProtocol.usesCompactMode(opened.yaml)) "reply 与 patch" else "reply 与 yaml"
        sendChat("上一次的配置草稿未通过校验，错误如下：\n$errors\n请修复这些错误，保留仍然有效的内容，并重新返回完整 JSON（$format）。")
    }

    /**
     * Enhances a non-English draft into an English prompt and puts it in the
     * composer. It deliberately does not send the chat: the user reviews (and
     * may edit) the result, then taps Send again.
     */
    fun enhanceChatPrompt(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val state = _ui.value
        val opened = state.opened ?: return
        if (opened.chatBusy || opened.chatEnhancing) return
        if (!state.apiKeyAvailable) {
            post("请先在“设置”中保存 API Key")
            return
        }
        if (state.settings.apiBaseUrl.isBlank() || state.settings.apiModel.isBlank()) {
            post("请先在“设置”中填写 Base URL 与模型名")
            return
        }
        val profileId = opened.meta.id
        _ui.update { s ->
            if (s.opened?.meta?.id == profileId) {
                s.copy(opened = s.opened.copy(chatEnhancing = true, enhancedPrompt = null, enhanceError = null))
            } else {
                s
            }
        }
        enhanceJob?.cancel()
        enhanceJob = viewModelScope.launch {
            var prompt: String? = null
            var error: String? = null
            try {
                val apiKey = withContext(Dispatchers.IO) { secretStore.loadApiKey() }
                if (apiKey == null) {
                    error = "无法读取已保存的 API Key，请在设置中重新保存"
                } else {
                    val settings = _ui.value.settings
                    val result = container.openAiClient.completeText(
                        settings.apiBaseUrl,
                        settings.apiModel,
                        apiKey,
                        ChatPromptEnhancer.buildMessages(text),
                    )
                    result.fold(
                        onSuccess = { content ->
                            val normalized = ChatPromptEnhancer.normalize(content)
                            if (normalized.isBlank()) {
                                error = "提示词增强结果为空，请重试或直接发送原文"
                            } else {
                                prompt = normalized
                            }
                        },
                        onFailure = { error = "提示词增强失败：${it.message?.take(220) ?: "未知错误"}" },
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "提示词增强失败：${e.message?.take(220) ?: "未知错误"}"
            } finally {
                _ui.update { s ->
                    if (s.opened?.meta?.id == profileId) {
                        s.copy(
                            opened = s.opened.copy(
                                chatEnhancing = false,
                                enhancedPrompt = prompt,
                                enhanceError = error,
                            ),
                        )
                    } else {
                        s
                    }
                }
            }
        }
    }

    fun cancelChatEnhance() {
        val opened = _ui.value.opened ?: return
        if (!opened.chatEnhancing) return
        enhanceJob?.cancel()
        enhanceJob = null
        _ui.update { s ->
            if (s.opened?.meta?.id == opened.meta.id) {
                s.copy(opened = s.opened.copy(chatEnhancing = false, enhancedPrompt = null, enhanceError = null))
            } else {
                s
            }
        }
        post("已取消提示词增强，输入内容已保留。")
    }

    fun clearEnhanceError() {
        _ui.update { s ->
            val current = s.opened ?: return@update s
            if (current.enhanceError == null) s else s.copy(opened = current.copy(enhanceError = null))
        }
    }

    fun setEnhancePromptBeforeSend(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setEnhancePromptBeforeSend(enabled)
            _ui.update { it.copy(settings = it.settings.copy(enhancePromptBeforeSend = enabled)) }
            post(if (enabled) "非英语输入会先增强并转为英文。" else "已关闭提示词增强：非英语输入将直接发送。")
        }
    }

    fun consumeEnhancedPrompt() {
        _ui.update { s ->
            if (s.opened?.enhancedPrompt == null) s else s.copy(opened = s.opened.copy(enhancedPrompt = null))
        }
    }

    fun applyProposal(index: Int, mode: ApplyMode) {
        val state = _ui.value
        val opened = state.opened ?: return
        if (opened.chatBusy) return
        val message = opened.messages.getOrNull(index) ?: return
        if (message.applied) return
        val proposalYaml = message.proposalYaml ?: return
        if (message.baseHash == null || message.baseHash != sha256Hex(opened.yaml)) {
            post("配置在这次生成之后已被修改，请重新生成草稿，避免覆盖手动更改")
            return
        }
        val current = ConfigValidator.validateText(opened.yaml)
        val proposal = ConfigValidator.validateText(proposalYaml)
        if (current.config == null || !current.report.ok) {
            post("当前配置无效，无法应用草稿")
            return
        }
        if (proposal.config == null || !proposal.report.ok) {
            post("草稿仍有校验错误，不能应用")
            return
        }
        val effectiveMode = if (message.proposalExact) ApplyMode.REPLACE else mode
        val plan = ConfigMerger.plan(current.config, proposal.config, effectiveMode)
        val finalConfig = if (message.proposalExact) proposal.config else plan.config
        val mergedYaml = finalConfig.toYaml()
        val validation = ConfigValidator.validateText(mergedYaml)
        if (validation.config == null || !validation.report.ok) {
            post("草稿应用结果未通过校验：${validation.report.errors.firstOrNull()?.display().orEmpty()}")
            return
        }
        val modeOverride = if (state.active?.id == opened.meta.id) {
            finalConfig.string("mode")?.takeIf { it in MODES }
        } else {
            null
        }
        commitOpenedYaml(mergedYaml, ProfileSource.CHAT, modeOverride)?.let {
            post("草稿无法应用：$it")
            return
        }
        val messages = opened.messages.mapIndexed { i, item -> if (i == index) item.copy(applied = true) else item }
        _ui.update { s ->
            if (s.opened?.meta?.id == opened.meta.id) s.copy(opened = s.opened.copy(messages = messages)) else s
        }
        persistChat(opened.meta.id, messages)
        post(
            when {
                message.proposalExact -> "已应用对话补丁并保存"
                mode == ApplyMode.MERGE -> "已按名称合并并保存"
                else -> "已整份替换并保存"
            }
        )
    }

    fun discardProposal(index: Int) {
        val opened = _ui.value.opened ?: return
        if (opened.chatBusy) return
        val message = opened.messages.getOrNull(index) ?: return
        if (message.proposalYaml == null || message.applied || message.discarded) return
        val messages = opened.messages.mapIndexed { i, item ->
            if (i == index) item.copy(discarded = true) else item
        }
        _ui.update { s ->
            if (s.opened?.meta?.id == opened.meta.id) s.copy(opened = s.opened.copy(messages = messages)) else s
        }
        persistChat(opened.meta.id, messages)
        post("已放弃该草稿，配置没有改动")
    }

    fun clearChat() {
        val opened = _ui.value.opened ?: return
        if (opened.chatBusy || opened.chatEnhancing) {
            post("请等待当前回复或提示词增强完成后再清空")
            return
        }
        _ui.update { s ->
            if (s.opened?.meta?.id == opened.meta.id) s.copy(opened = s.opened.copy(messages = emptyList())) else s
        }
        viewModelScope.launch(Dispatchers.IO) { runCatching { repo.clearChat(opened.meta.id) } }
    }

    private fun errorMessage(text: String): ChatMessage =
        ChatMessage(role = "assistant", content = text, error = true, at = System.currentTimeMillis())

    private fun persistChat(profileId: String, messages: List<ChatMessage>) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { repo.saveChat(profileId, messages) } }
    }

    // ---------------------------------------------------------------------
    // API settings and secrets
    // ---------------------------------------------------------------------

    fun saveApiSettings(baseUrl: String, model: String, newKey: String): String? {
        val normalized = try {
            OpenAiClient.normalizeBaseUrl(baseUrl)
        } catch (e: Exception) {
            val message = e.message?.take(200) ?: "Base URL 无效"
            post(message)
            return message
        }
        val trimmedModel = model.trim()
        if (trimmedModel.isEmpty()) {
            post("请填写模型名，例如 gpt-4o-mini 或 deepseek-chat")
            return "模型名不能为空"
        }
        if (newKey.isBlank() && !_ui.value.apiKeyAvailable) {
            post(if (_ui.value.apiKeyStored) "已保存的 API Key 无法解密，请重新输入" else "请输入 API Key")
            return "缺少 API Key"
        }
        viewModelScope.launch {
            try {
                if (newKey.isNotBlank()) {
                    withContext(Dispatchers.IO) { secretStore.saveApiKey(newKey.trim()) }
                }
                settingsStore.setApiConfig(normalized, trimmedModel)
                _ui.update {
                    it.copy(
                        settings = it.settings.copy(apiBaseUrl = normalized, apiModel = trimmedModel),
                        message = if (newKey.isNotBlank()) "API 设置已保存，API Key 已加密存入 Keystore" else "API 设置已保存",
                    )
                }
                refreshSecretState()
            } catch (e: Exception) {
                post("保存 API 设置失败：${e.message?.take(160) ?: "Keystore 不可用"}")
            }
        }
        return null
    }

    fun clearApiKey() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                secretStore.clearApiKey()
            }
            refreshSecretState()
            post("API Key 已清除")
        }
    }

    fun testApiConnection() {
        if (!_ui.value.apiKeyAvailable) {
            post("请先保存 API Key")
            return
        }
        if (_ui.value.settings.apiModel.isBlank()) {
            post("请先填写并保存模型名")
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            val key = withContext(Dispatchers.IO) { secretStore.loadApiKey() }
            if (key == null) {
                _ui.update { it.copy(busy = false) }
                post("无法读取 API Key，请重新保存")
                return@launch
            }
            val result = container.openAiClient.listModels(_ui.value.settings.apiBaseUrl, key)
            _ui.update { it.copy(busy = false) }
            result.fold(
                onSuccess = { models ->
                    val current = _ui.value.settings.apiModel
                    val suffix = if (models.isNotEmpty() && current !in models) "；注意列表未包含当前模型「$current」" else ""
                    post("连接成功，/models 返回 ${models.size} 个模型$suffix")
                },
                onFailure = { post("连接测试失败：${it.message?.take(220) ?: "未知错误"}") },
            )
        }
    }

    fun setStartOnBoot(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setStartOnBoot(enabled)
            _ui.update { it.copy(settings = it.settings.copy(startOnBoot = enabled)) }
        }
    }

    fun setDnsLeakGuard(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setDnsLeakGuard(enabled)
            _ui.update { it.copy(settings = it.settings.copy(dnsLeakGuard = enabled)) }
            reloadIfRunning()
            post(if (enabled) "DNS 防泄露已开启；如 VPN 已连接，正在热重载运行时 DNS（保存的 YAML 不变）。" else "DNS 防泄露已关闭；运行时 DNS 恢复为配置值。")
        }
    }

    fun setExitHealthGuardEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setExitHealthGuard(enabled)
            _ui.update { it.copy(settings = it.settings.copy(exitHealthGuardEnabled = enabled)) }
            if (!enabled) {
                VpnRuntime.exitGuardRejectTikTok = false
                reloadIfRunning()
            }
            post(
                if (enabled) "出口健康守护已开启（仅日本/美国目标、规则模式生效；约每 30 秒检测）。"
                else "出口健康守护已关闭；如 VPN 已连接，正在恢复 TikTok 路由。"
            )
        }
    }

    fun setTiktokExitGroup(group: String) {
        val value = group.trim()
        viewModelScope.launch {
            settingsStore.setTiktokExitGroup(value)
            _ui.update { it.copy(settings = it.settings.copy(tiktokExitGroup = value)) }
            refreshGroups()
            refreshTiktokDiagnostics()
            post(
                if (value.isBlank()) "TikTok 出口策略组已恢复自动（PROXY / 首个 select）。"
                else "TikTok 出口策略组已设为 $value；重新应用目标国家或在策略页选择后生效。"
            )
        }
    }

    fun setUiLanguage(language: String) {
        val value = language.lowercase().takeIf { it in setOf("system", "zh", "en", "ja") } ?: "system"
        viewModelScope.launch {
            settingsStore.setUiLanguage(value)
            _ui.update { it.copy(settings = it.settings.copy(uiLanguage = value)) }
            post("界面语言已更新。")
        }
    }

    // ---------------------------------------------------------------------
    // VPN and runtime mode/groups
    // ---------------------------------------------------------------------

    fun startVpn() {
        val state = _ui.value
        if (state.active == null || state.activeReport?.ok != true) {
            post("当前配置无效，无法启动")
            return
        }
        val phase = VpnRuntime.phase.value
        if (phase is VpnPhase.Running || phase is VpnPhase.Starting) return
        VpnRuntime.phase.value = VpnPhase.Starting
        try {
            ContextCompat.startForegroundService(
                app,
                Intent(app, VergeVpnService::class.java).setAction(VergeVpnService.ACTION_START),
            )
        } catch (e: Exception) {
            VpnRuntime.phase.value = VpnPhase.Failed(e.message?.take(200) ?: "无法启动 VPN 服务")
        }
    }

    fun stopVpn() {
        try {
            app.startService(Intent(app, VergeVpnService::class.java).setAction(VergeVpnService.ACTION_STOP))
        } catch (e: Exception) {
            MihomoEngine.stopTun()
            VpnRuntime.phase.value = VpnPhase.Stopped
        }
    }

    private fun reloadIfRunning() {
        if (VpnRuntime.phase.value !is VpnPhase.Running) return
        runCatching {
            app.startService(Intent(app, VergeVpnService::class.java).setAction(VergeVpnService.ACTION_RELOAD))
        }
        viewModelScope.launch {
            delay(1500)
            refreshGroups()
        }
    }

    fun setMode(mode: String) {
        if (mode !in MODES) return
        val previous = _ui.value.settings.mode
        if (previous == mode) return
        _ui.update { it.copy(settings = it.settings.copy(mode = mode)) }
        viewModelScope.launch {
            settingsStore.setMode(mode)
            if (VpnRuntime.phase.value is VpnPhase.Running) {
                val error = withContext(Dispatchers.IO) { MihomoEngine.updateMode(mode) }
                if (error != null) {
                    settingsStore.setMode(previous)
                    _ui.update {
                        it.copy(
                            settings = it.settings.copy(mode = previous),
                            message = "模式切换失败，已保留原模式：$error",
                        )
                    }
                }
            }
        }
    }

    fun refreshGroups() {
        viewModelScope.launch {
            val config = ConfigValidator.validateText(_ui.value.activeYaml).config
            if (config == null) {
                _ui.update { it.copy(groups = emptyList()) }
                return@launch
            }
            val core = if (VpnRuntime.phase.value is VpnPhase.Running) {
                withContext(Dispatchers.IO) { MihomoEngine.queryProxies() }
            } else {
                emptyMap()
            }
            val views = config.groupEntries().map { group ->
                val name = group["name"] as? String ?: ""
                val type = group["type"] as? String ?: ""
                val yamlMembers = (group["proxies"] as? List<*>)?.filterIsInstance<String>().orEmpty()
                val coreGroup = core[name]
                val coreMembers = (coreGroup?.get("all") as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
                val selected = (coreGroup?.get("now") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                val selectedLeaf = resolveSelectedLeaf(core, selected)
                GroupView(
                    name = name,
                    type = type,
                    members = coreMembers.ifEmpty { yamlMembers },
                    selected = selected,
                    selectable = type == "select",
                    selectedDelayMs = proxyDelayMs(core, selectedLeaf),
                )
            }.filter { it.name.isNotBlank() }
            _ui.update { it.copy(groups = views) }
        }
    }

    private fun resolveSelectedLeaf(core: Map<String, JsonObject>, selected: String?): String? {
        var current = selected?.takeIf { it.isNotBlank() } ?: return null
        val seen = mutableSetOf<String>()
        while (seen.add(current)) {
            val node = core[current] ?: break
            val next = (node["now"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: break
            current = next
        }
        return current
    }

    private fun proxyDelayMs(core: Map<String, JsonObject>, name: String?): Int? {
        if (name.isNullOrBlank()) return null
        val history = core[name]?.get("history") as? JsonArray ?: return null
        val last = history.lastOrNull() as? JsonObject ?: return null
        return (last["delay"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.takeIf { it > 0 }
    }

    /** Read-only, on-demand snapshot of current TikTok connections and the selected node's last known delay. */
    fun refreshTiktokDiagnostics() {
        if (_ui.value.tiktokDiagnostics.loading) return
        _ui.update { it.copy(tiktokDiagnostics = it.tiktokDiagnostics.copy(loading = true, error = null)) }
        viewModelScope.launch {
            val config = ConfigValidator.validateText(_ui.value.activeYaml).config
            val targetGroup = config?.let { TikTokRules.targetGroup(it, _ui.value.settings.tiktokExitGroup) }
            if (VpnRuntime.phase.value !is VpnPhase.Running) {
                _ui.update {
                    it.copy(
                        tiktokDiagnostics = TikTokDiagnosticsState(
                            targetGroup = targetGroup,
                            error = "VPN 未连接",
                            refreshedAt = System.currentTimeMillis(),
                        ),
                    )
                }
                return@launch
            }
            val core = withContext(Dispatchers.IO) { MihomoEngine.queryProxies() }
            val raw = withContext(Dispatchers.IO) { MihomoEngine.queryConnections() }
            val selected = resolveSelectedLeaf(core, targetGroup)
            val delay = withContext(Dispatchers.IO) { if (selected != null) MihomoEngine.testDelay(selected) else null }
                ?: proxyDelayMs(core, selected)
            val tiktok = raw.mapNotNull { TikTokConnectionDiagnostics.parse(it) }
                .filter { it.isTikTok }
                .take(8)
                .map { TikTokConnectionView(it.host, it.network, it.rule, it.chains) }
            _ui.update {
                it.copy(
                    tiktokDiagnostics = TikTokDiagnosticsState(
                        targetGroup = targetGroup,
                        selectedNode = selected,
                        delayMs = delay,
                        connections = tiktok,
                        totalConnections = raw.size,
                        error = if (targetGroup == null) "当前配置没有 TikTok 目标策略组" else null,
                        refreshedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    /** Read-only provider snapshot; when refresh=true also asks the core to re-fetch each remote provider. */
    fun refreshProviderDiagnostics(refresh: Boolean = false) {
        if (_ui.value.providerDiagnostics.loading) return
        _ui.update {
            it.copy(
                providerDiagnostics = it.providerDiagnostics.copy(
                    loading = true,
                    error = null,
                    refreshErrors = emptyList(),
                ),
            )
        }
        viewModelScope.launch {
            if (VpnRuntime.phase.value !is VpnPhase.Running) {
                _ui.update {
                    it.copy(
                        providerDiagnostics = ProviderDiagnosticsState(
                            error = "VPN 未连接",
                            refreshedAt = System.currentTimeMillis(),
                        ),
                    )
                }
                return@launch
            }
            val refreshErrors = mutableListOf<String>()
            if (refresh) {
                val current = withContext(Dispatchers.IO) { MihomoEngine.queryProviders() }
                for (provider in current) {
                    val name = (provider["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val type = (provider["type"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (name.isBlank() || type.isBlank()) continue
                    val error = withContext(Dispatchers.IO) { MihomoEngine.updateExternalProvider(type, name) }
                    if (error != null) refreshErrors += "$name：刷新失败"
                }
            }
            val raw = withContext(Dispatchers.IO) { MihomoEngine.queryProviders() }
            val providers = raw.mapNotNull { provider ->
                val name = (provider["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                if (name.isBlank()) return@mapNotNull null
                ProviderInfoView(
                    name = name,
                    type = (provider["type"] as? JsonPrimitive)?.contentOrNull.orEmpty().ifBlank { "?" },
                    vehicleType = (provider["vehicle-type"] as? JsonPrimitive)?.contentOrNull.orEmpty().ifBlank { "?" },
                    count = (provider["count"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0,
                    updatedAt = (provider["update-at"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                )
            }
            _ui.update {
                it.copy(
                    providerDiagnostics = ProviderDiagnosticsState(
                        providers = providers,
                        refreshErrors = refreshErrors,
                        refreshedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun selectGroupProxy(group: String, proxy: String) {
        if (VpnRuntime.phase.value !is VpnPhase.Running) {
            post("请先启动 VPN，再切换策略组")
            return
        }
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) { MihomoEngine.changeProxy(group, proxy) }
            if (error != null) {
                post("切换失败：$error")
            } else {
                delay(150)
                refreshGroups()
            }
        }
    }

    /**
     * Best-effort switch of the TikTok egress group to a node whose name/flag
     * matches the target country. A matching name never proves the real exit;
     * the user can still pick another node on the Strategy screen.
     */
    fun applyTargetCountryExit(profile: TargetCountryProfile) {
        viewModelScope.launch {
            if (VpnRuntime.phase.value !is VpnPhase.Running) {
                post("已保存目标国家 ${profile.code} · ${profile.name}；启动 VPN 后再点“应用目标国家”即可自动切换匹配节点。")
                return@launch
            }
            val config = ConfigValidator.validateText(_ui.value.activeYaml).config
            if (config == null) {
                post("当前配置无法解析，无法切换出口；请到“策略”页手动选择 ${profile.name} 节点")
                return@launch
            }
            val targetGroup = TikTokRules.targetGroup(config, _ui.value.settings.tiktokExitGroup)
            if (targetGroup == null) {
                post("当前配置没有 TikTok 可用的策略组；请先补充 TikTok 规则并在“策略”页手动选择出口。")
                return@launch
            }
            val core = withContext(Dispatchers.IO) { MihomoEngine.queryProxies() }
            val groups = buildMap {
                for ((name, value) in core) {
                    val type = (value["type"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val members = (value["all"] as? JsonArray)
                        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
                    val selected = (value["now"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                    put(name, ExitGroup(name, type, members, selected))
                }
            }
            val plan = CountryExitPlanner.plan(targetGroup, groups, profile)
            if (plan == null) {
                val current = groups[targetGroup]?.selected ?: "未知"
                post(
                    "未在策略组 $targetGroup 找到名称匹配 ${profile.code}（${profile.name}）的可切换节点；" +
                        "请到“策略”页手动选择实际位于 ${profile.name} 的节点。当前出口：$current"
                )
                return@launch
            }
            var failure: String? = null
            for (switch in plan.switches) {
                val error = withContext(Dispatchers.IO) { MihomoEngine.changeProxy(switch.group, switch.member) }
                if (error != null) {
                    failure = error
                    break
                }
            }
            if (failure != null) {
                post("切换目标出口失败：$failure；请到“策略”页手动选择")
                return@launch
            }
            delay(150)
            refreshGroups()
            post("已将 TikTok 策略组 $targetGroup 切换到「${plan.selectedNode}」（按名称匹配 ${profile.name}；请确认其实际出口位于目标国家）")
        }
    }

    /**
     * User-initiated real exit check through the local mixed port. Sends only
     * the chosen public IP-echo request (Cloudflare trace, then ipinfo JSON);
     * no subscription/profile data is included or logged.
     */
    fun probeExitCountry() {
        if (VpnRuntime.phase.value !is VpnPhase.Running) {
            post("请先启动 VPN，再验证出口国家")
            return
        }
        if (_ui.value.exitProbe.busy) return
        val port = ConfigValidator.validateText(_ui.value.activeYaml).config?.int("mixed-port") ?: 7890
        if (port !in 1..65535) {
            post("当前配置的 mixed-port 无效，无法验证出口")
            return
        }
        _ui.update { it.copy(exitProbe = ExitProbeState(busy = true)) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { ExitCountryProbe.fetch(port) }
            }
            outcome.fold(
                onSuccess = { result ->
                    _ui.update { it.copy(exitProbe = ExitProbeState(result = result)) }
                    val name = result.countryName?.let { name -> "（$name）" }.orEmpty()
                    post("出口 IP：${result.ip} · 国家：${result.country}$name")
                },
                onFailure = { error ->
                    val message = error.message?.take(140) ?: "未知错误"
                    _ui.update { it.copy(exitProbe = ExitProbeState(error = error.message?.take(120))) }
                    post("出口验证失败：$message")
                },
            )
        }
    }

    private companion object {
        const val MAX_DOWNLOAD_BYTES = 1_200_000
        val MODES = setOf("rule", "global", "direct")
    }
}
