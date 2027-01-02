package io.github.moonlitpages.vergepocket.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import io.github.moonlitpages.vergepocket.MainActivity
import io.github.moonlitpages.vergepocket.R
import io.github.moonlitpages.vergepocket.VergePocketApp
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.core.RuntimeConfigBuilder
import io.github.moonlitpages.vergepocket.engine.MihomoEngine
import io.github.moonlitpages.vergepocket.region.TikTokRules
import io.github.moonlitpages.vergepocket.region.data.CountryExitPlanner
import io.github.moonlitpages.vergepocket.region.data.CountryNodeMatcher
import io.github.moonlitpages.vergepocket.region.data.ExitGroup
import io.github.moonlitpages.vergepocket.region.data.ExitHealthGuard
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import io.github.moonlitpages.vergepocket.ui.i18n.UiTranslator
import io.github.oviron.libmihomo.TunInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.InetSocketAddress

class VpnStartException(message: String) : Exception(message)

/**
 * Owns the Android TUN interface and hosts the embedded core session.
 * The service is a foreground service with type specialUse (the same approach
 * used by ClashMetaForAndroid); no external executable or root is required.
 */
class VergeVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var startJob: Job? = null
    private var reloadJob: Job? = null
    private var guardJob: Job? = null
    private var pendingReload = false
    private var running = false
    private val tunCallback = object : TunInterface {
        override fun protect(fd: Int) {
            this@VergeVpnService.protect(fd)
        }

        override fun resolverProcess(protocol: Int, source: String, target: String, uid: Int): String =
            resolveProcess(protocol, source, target, uid)
    }

    private val container get() = (application as VergePocketApp).container

    /**
     * Lets the core attribute new TUN connections to Android UIDs/packages.
     * Without this, getConnections reports uid=0 and no process for every
     * connection, so a TUN connection with an empty host cannot be linked to
     * TikTok. The callback runs on a Go worker thread; keep it best-effort.
     */
    private fun resolveProcess(protocol: Int, source: String, target: String, uid: Int): String {
        val resolvedUid = if (uid >= 0) {
            uid
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val src = parseSocketAddress(source)
            val dst = parseSocketAddress(target)
            if (src != null && dst != null) {
                runCatching {
                    getSystemService(ConnectivityManager::class.java)
                        ?.getConnectionOwnerUid(protocol, src, dst)
                        ?: -1
                }.getOrDefault(-1)
            } else -1
        } else -1
        if (resolvedUid < 0) return ""
        val packages = runCatching { packageManager.getPackagesForUid(resolvedUid)?.toList().orEmpty() }
            .getOrDefault(emptyList())
        val known = packages.firstOrNull {
            it in TIKTOK_PACKAGES || it.contains("tiktok", ignoreCase = true) || it.contains("trill", ignoreCase = true)
        }
        val pkg = known ?: packages.firstOrNull().orEmpty()
        return "$resolvedUid\n$pkg"
    }

    private fun parseSocketAddress(value: String): InetSocketAddress? {
        val index = value.lastIndexOf(':')
        if (index <= 0) return null
        val host = value.substring(0, index).removePrefix("[").removeSuffix("]")
        val port = value.substring(index + 1).toIntOrNull() ?: return null
        if (host.isBlank()) return null
        return runCatching { InetSocketAddress(host, port) }.getOrNull()
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startProxy()
            ACTION_STOP -> stopProxy()
            ACTION_RELOAD -> reloadProxy()
            else -> if (!running) stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun startProxy() {
        if (running || startJob?.isActive == true) return
        VpnRuntime.exitGuardRejectTikTok = false
        VpnRuntime.phase.value = VpnPhase.Starting
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification("正在启动代理…", ongoing = true),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        startJob = scope.launch {
            try {
                val settings = container.settingsStore.settings.first()
                val profiles = container.configRepository.ensureInitialized()
                val active = profiles.firstOrNull { it.id == settings.activeProfileId } ?: profiles.first()
                val yaml = container.configRepository.readYaml(active.id)
                    ?: throw VpnStartException("读取配置失败")
                val outcome = ConfigValidator.validateText(yaml)
                val config = outcome.config
                if (config == null || !outcome.report.ok) {
                    val first = outcome.report.errors.firstOrNull()?.display() ?: "配置无效"
                    throw VpnStartException("配置校验失败：$first")
                }
                if (prepare(this@VergeVpnService) != null) {
                    throw VpnStartException("尚未授予 VPN 权限，请在应用内重新点击启动并同意系统弹窗")
                }
                val runtime = RuntimeConfigBuilder.forVpn(
                    config,
                    settings.mode,
                    settings.dnsLeakGuard,
                    rejectTikTokDomains = if (VpnRuntime.exitGuardRejectTikTok) TikTokRules.DOMAIN_SUFFIXES else emptyList(),
                )
                MihomoEngine.startSession(this@VergeVpnService, runtime.toYaml())?.let { throw VpnStartException(it) }

                val builder = Builder()
                    .setSession(getString(R.string.app_name))
                    .setMtu(1500)
                    .addAddress("172.19.0.1", 30)
                    .addAddress("fd00:1:2:3::1", 64)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0)
                    .addDnsServer("1.1.1.1")
                    .addDnsServer("1.0.0.1")
                    .setConfigureIntent(
                        PendingIntent.getActivity(
                            this@VergeVpnService,
                            0,
                            Intent(this@VergeVpnService, MainActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        ),
                    )
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (_: Exception) {
                    // If the package cannot be resolved, keeping ourselves in the
                    // tunnel is still safe because outbound sockets are protected.
                }
                val descriptor = builder.establish() ?: throw VpnStartException("系统未能建立 VPN 接口（可能权限已撤销）")
                val fd = descriptor.detachFd()
                val tunError = MihomoEngine.startTun(fd, tunCallback)
                if (tunError != null) throw VpnStartException(tunError)
                running = true
                VpnRuntime.phase.value = VpnPhase.Running(active.name)
                notificationManager().notify(
                    NOTIFICATION_ID,
                    buildNotification("已连接 · ${active.name}", ongoing = true),
                )
                startGuardLoop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (running) {
                    // A reload failure should never tear down a working tunnel; this
                    // branch is only for a failure while starting.
                    VpnRuntime.notice.value = e.message ?: "未知错误"
                } else {
                    MihomoEngine.stopTun()
                    VpnRuntime.phase.value = VpnPhase.Failed(e.message?.take(240) ?: "启动失败")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    private fun reloadProxy() {
        if (!running) return
        if (reloadJob?.isActive == true) {
            pendingReload = true
            return
        }
        val job = scope.launch {
            try {
                val settings = container.settingsStore.settings.first()
                val profiles = container.configRepository.ensureInitialized()
                val active = profiles.firstOrNull { it.id == settings.activeProfileId } ?: profiles.first()
                val yaml = container.configRepository.readYaml(active.id) ?: throw VpnStartException("读取配置失败")
                val outcome = ConfigValidator.validateText(yaml)
                val config = outcome.config
                if (config == null || !outcome.report.ok) {
                    throw VpnStartException("配置校验失败，继续使用上一份已生效配置")
                }
                val runtime = RuntimeConfigBuilder.forVpn(
                    config,
                    settings.mode,
                    settings.dnsLeakGuard,
                    rejectTikTokDomains = if (VpnRuntime.exitGuardRejectTikTok) TikTokRules.DOMAIN_SUFFIXES else emptyList(),
                )
                val selections = MihomoEngine.queryProxies().mapNotNull { (name, value) ->
                    val now = (value["now"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
                    if (!now.isNullOrBlank()) name to now else null
                }.toMap()
                MihomoEngine.reloadSession(this@VergeVpnService, runtime.toYaml(), selections)?.let { throw VpnStartException(it) }
                VpnRuntime.phase.value = VpnPhase.Running(active.name)
                notificationManager().notify(
                    NOTIFICATION_ID,
                    buildNotification("已连接 · ${active.name}", ongoing = true),
                )
            } catch (e: Exception) {
                VpnRuntime.notice.value = e.message?.take(240) ?: "配置未能热重载"
            }
        }
        reloadJob = job
        job.invokeOnCompletion {
            if (pendingReload && running) {
                pendingReload = false
                reloadProxy()
            }
        }
    }

    private fun startGuardLoop() {
        guardJob?.cancel()
        guardJob = scope.launch {
            while (isActive && running) {
                runCatching { runExitGuardOnce() }
                delay(EXIT_GUARD_INTERVAL_MS)
            }
        }
    }

    /**
     * JP/US TikTok target-group guard. It probes at most five same-country
     * leaves every 30s, switches to the lowest-latency healthy one, and when
     * none exists sets the runtime-only TikTok REJECT flag. Saved YAML and
     * non-TikTok traffic are untouched.
     */
    private suspend fun runExitGuardOnce() {
        val settings = container.settingsStore.settings.first()
        val custom = settings.targetCountry == TargetCountryProfiles.CUSTOM_KEY
        val code = if (custom) {
            TargetCountryProfiles.decodeCustom(settings.customTargetProfile)?.code.orEmpty()
        } else {
            settings.targetCountry
        }.trim().uppercase()
        val shouldGuard = settings.exitHealthGuardEnabled &&
            settings.mode == "rule" &&
            code in setOf("JP", "US")
        if (!shouldGuard) {
            applyGuardReject(false)
            VpnRuntime.exitGuardStatus.value = ExitGuardStatus(active = false, country = code)
            return
        }
        // Use the built-in country profile for node matching even when the
        // target is a custom profile whose display name differs ("USA").
        val profile = TargetCountryProfiles.forCode(code) ?: return
        val profiles = container.configRepository.ensureInitialized()
        val active = profiles.firstOrNull { it.id == settings.activeProfileId } ?: profiles.first()
        val yaml = container.configRepository.readYaml(active.id) ?: return
        val config = ConfigValidator.validateText(yaml).config ?: return
        val targetGroup = TikTokRules.targetGroup(config, settings.tiktokExitGroup) ?: return

        val core = MihomoEngine.queryProxies()
        val groups = core.mapValues { (name, value) ->
            val type = (value["type"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val members = (value["all"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
            val selected = (value["now"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ExitGroup(name, type, members, selected)
        }
        val current = ExitHealthGuard.resolveLeaf(groups, groups[targetGroup]?.selected)
        val candidates = ExitHealthGuard.candidateLeaves(targetGroup, groups, profile, current)
        if (candidates.isEmpty()) {
            applyGuardReject(true)
            VpnRuntime.exitGuardStatus.value = ExitGuardStatus(
                active = true,
                rejectingTikTok = VpnRuntime.exitGuardRejectTikTok,
                country = code,
                currentLeaf = current,
            )
            return
        }

        val delays = LinkedHashMap<String, Int?>()
        for (leaf in candidates) {
            delays[leaf] = MihomoEngine.testDelay(leaf, timeoutMs = 3_000)
        }
        val decision = ExitHealthGuard.decide(
            targetGroupName = targetGroup,
            groups = groups,
            profile = profile,
            currentLeaf = current,
            delaysMs = delays,
        )
        var switchFailed = false
        decision.chosenPlan?.let { plan ->
            for (switch in plan.switches) {
                val error = MihomoEngine.changeProxy(switch.group, switch.member)
                if (error != null) {
                    switchFailed = true
                    break
                }
            }
        }
        val reject = decision.rejectTikTok || (switchFailed && !(decision.currentMatchesCountry && decision.currentHealthy))
        applyGuardReject(reject)
        val chosen = decision.chosenPlan?.selectedNode
        VpnRuntime.exitGuardStatus.value = ExitGuardStatus(
            active = true,
            rejectingTikTok = VpnRuntime.exitGuardRejectTikTok,
            country = code,
            currentLeaf = if (switchFailed) current else (chosen ?: current),
            chosenLeaf = chosen,
            currentDelayMs = if (switchFailed) delays[current] else (decision.chosenDelayMs ?: delays[current]),
        )
    }

    private fun applyGuardReject(reject: Boolean) {
        if (VpnRuntime.exitGuardRejectTikTok == reject) return
        VpnRuntime.exitGuardRejectTikTok = reject
        reloadProxy()
    }

    fun stopProxy() {
        startJob?.cancel()
        reloadJob?.cancel()
        guardJob?.cancel()
        pendingReload = false
        VpnRuntime.exitGuardRejectTikTok = false
        VpnRuntime.exitGuardStatus.value = ExitGuardStatus()
        running = false
        MihomoEngine.stopTun()
        VpnRuntime.phase.value = VpnPhase.Stopped
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        stopProxy()
        super.onRevoke()
    }

    override fun onDestroy() {
        running = false
        MihomoEngine.stopTun()
        if (VpnRuntime.phase.value !is VpnPhase.Failed) VpnRuntime.phase.value = VpnPhase.Stopped
        scope.cancel()
        super.onDestroy()
    }

    private fun notificationManager(): NotificationManager =
        getSystemService(NotificationManager::class.java)

    private fun createChannel() {
        val language = uiLanguage()
        val channel = NotificationChannel(
            CHANNEL_ID,
            UiTranslator.translate("VPN 状态", language),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = UiTranslator.translate("显示代理连接状态与停止按钮", language)
            setShowBadge(false)
        }
        notificationManager().createNotificationChannel(channel)
    }

    private fun buildNotification(text: String, ongoing: Boolean): Notification {
        val language = uiLanguage()
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, VergeVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vpn)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(UiTranslator.translate(text, language))
            .setContentIntent(openIntent)
            .setOngoing(ongoing)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, UiTranslator.translate("停止", language), stopIntent)
            .build()
    }

    /** Foreground notification is Android UI, so use the stored app language preference. */
    private fun uiLanguage(): String {
        val preference = runCatching {
            kotlinx.coroutines.runBlocking { container.settingsStore.settings.first().uiLanguage }
        }.getOrDefault("system")
        val system = runCatching { resources.configuration.locales[0].language }.getOrDefault("zh")
        return UiTranslator.resolveLanguage(preference, system)
    }

    companion object {
        const val ACTION_START = "io.github.moonlitpages.vergepocket.action.START_VPN"
        const val ACTION_STOP = "io.github.moonlitpages.vergepocket.action.STOP_VPN"
        const val ACTION_RELOAD = "io.github.moonlitpages.vergepocket.action.RELOAD_VPN"
        private const val CHANNEL_ID = "vpn_status"
        private const val NOTIFICATION_ID = 1001
        private const val EXIT_GUARD_INTERVAL_MS = 30_000L
        private val TIKTOK_PACKAGES = setOf(
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically",
            "com.zhiliaoapp.musically.go",
        )
    }
}
