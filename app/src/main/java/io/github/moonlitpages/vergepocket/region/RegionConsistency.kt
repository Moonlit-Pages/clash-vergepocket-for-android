package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.core.ExitProbeResult
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfile
import io.github.moonlitpages.vergepocket.region.model.SimCardInfo

/** Pure view of the optional exit-IP probe, decoupled from Compose UiState. */
data class ExitProbeView(
    val busy: Boolean = false,
    val result: ExitProbeResult? = null,
    val error: String? = null,
)

data class ConsistencyCheck(
    val label: String,
    val current: String,
    val target: String,
    val status: String,
    val ok: Boolean,
    val countsTowardAlignment: Boolean,
)

data class RegionConsistencyReport(
    val checks: List<ConsistencyCheck>,
    val alignedCount: Int,
    val alignmentTotal: Int,
)

/**
 * Pure consistency evaluator extracted from RegionScreen. It performs no I/O
 * and does not touch Android APIs, so the alignment rules can be unit tested
 * without a device or Compose runtime. The UI only maps the resulting rows to
 * ConsistencyLine and displays the summary.
 */
object RegionConsistencyEvaluator {
    fun evaluate(
        profile: TargetCountryProfile,
        consistency: LocationConsistencySnapshot,
        syncSystemLocale: Boolean,
        sims: List<SimCardInfo>,
        vpnGroupName: String?,
        vpnExitNode: String?,
        exitMatches: Boolean,
        exitProbe: ExitProbeView,
    ): RegionConsistencyReport {
        val checks = mutableListOf<ConsistencyCheck>()

        val timezoneOk = consistency.systemTimezone == profile.timezone
        checks += ConsistencyCheck(
            label = "时区",
            current = "${consistency.systemTimezone.ifBlank { "未知" }}（自动时区${if (consistency.autoTimezone) "开" else "关"}）",
            target = profile.timezone,
            status = if (timezoneOk) "已对齐" else "待同步",
            ok = timezoneOk,
            countsTowardAlignment = true,
        )

        val systemLocaleOk = consistency.systemLocale.equals(profile.locale, ignoreCase = true)
        checks += ConsistencyCheck(
            label = "系统语言/地区",
            current = consistency.systemLocale.ifBlank { "未知" } +
                if (syncSystemLocale) "" else "（自动切换未开启）",
            target = profile.locale,
            status = when {
                systemLocaleOk -> "已对齐"
                syncSystemLocale -> "待同步"
                else -> "未启用自动切换"
            },
            ok = systemLocaleOk,
            countsTowardAlignment = syncSystemLocale,
        )

        val apps = consistency.tiktokApps
        val appLocaleText = if (apps.isEmpty()) {
            "未检测到 TikTok"
        } else {
            apps.map {
                when {
                    !it.appLocaleKnown -> "未知（读取受限）"
                    it.appLocale.isBlank() -> "跟随系统"
                    else -> it.appLocale
                }
            }.distinct().joinToString(" / ")
        }
        val languageReadable = apps.isNotEmpty() && apps.all { it.appLocaleKnown }
        val languageOk = languageReadable && apps.all {
            it.appLocale.ifBlank { consistency.systemLocale }.equals(profile.locale, ignoreCase = true)
        }
        checks += ConsistencyCheck(
            label = "TikTok 语言",
            current = "$appLocaleText（系统语言 ${consistency.systemLocale.ifBlank { "未知" }}）",
            target = profile.locale,
            status = when {
                apps.isEmpty() -> "待同步（应用级）"
                !languageReadable -> "无法读取（系统限制）"
                languageOk -> "已对齐（应用级）"
                else -> "待同步（应用级）"
            },
            ok = languageOk,
            countsTowardAlignment = true,
        )

        val permissionOk = apps.isNotEmpty() && apps.all { it.fineLocationGranted && it.coarseLocationGranted }
        val permissionText = when {
            apps.isEmpty() -> "未检测到 TikTok"
            permissionOk -> "已授予精确 + 大致位置"
            else -> apps.joinToString(" / ") {
                val fine = if (it.fineLocationGranted) "精确" else "无精确"
                val coarse = if (it.coarseLocationGranted) "大致" else "无大致"
                "${it.packageName}（$fine、$coarse）"
            }
        }
        checks += ConsistencyCheck(
            label = "定位权限",
            current = permissionText,
            target = "精确 + 大致位置均授予",
            status = if (permissionOk) "已授予" else if (apps.isEmpty()) "无 TikTok" else "待授予",
            ok = permissionOk,
            countsTowardAlignment = true,
        )

        val gpsOk = consistency.locationEnabled && consistency.mockGpsActive == true
        val mockText = when (consistency.mockGpsActive) {
            true -> "模拟 GPS 已启用"
            false -> "模拟 GPS 未启用"
            null -> "模拟 GPS 未启用或状态未知"
        }
        checks += ConsistencyCheck(
            label = "GPS 定位",
            current = "定位总开关${if (consistency.locationEnabled) "开" else "关"} · $mockText",
            target = "${profile.city} ${profile.latitude}, ${profile.longitude}（gps + network 测试提供者）",
            status = if (gpsOk) "模拟已启用" else "待同步",
            ok = gpsOk,
            countsTowardAlignment = true,
        )

        val simsOk = sims.isNotEmpty() && sims.all {
            it.currentConfig["国家码"]?.trim()?.equals(profile.code, ignoreCase = true) == true
        }
        val simsCurrent = if (sims.isEmpty()) {
            "未读取到活动 SIM"
        } else {
            sims.joinToString(" / ") { sim ->
                val code = sim.currentConfig["国家码"]?.trim()?.uppercase().orEmpty()
                val carrier = sim.currentConfig["运营商名称"]?.trim().orEmpty()
                "SIM${sim.slot} ${if (code.isBlank() && carrier.isBlank()) "未覆盖" else "$code${if (carrier.isNotBlank()) " · $carrier" else ""}"}"
            }
        }
        checks += ConsistencyCheck(
            label = "SIM 卡",
            current = simsCurrent,
            target = "${profile.code}${profile.defaultCarrier?.let { " · $it" } ?: ""}",
            status = if (simsOk) "已覆盖" else "待覆盖",
            ok = simsOk,
            countsTowardAlignment = true,
        )

        checks += ConsistencyCheck(
            label = "VPN 出口",
            current = if (vpnExitNode != null && vpnGroupName != null) "$vpnGroupName → $vpnExitNode" else "未连接 / 未选择",
            target = "${profile.name} 节点（按名称/旗帜匹配，需确认实际出口）",
            status = when {
                vpnExitNode == null -> "VPN 未连接"
                exitMatches -> "节点名匹配（仍需验证）"
                else -> "名称不匹配，可重试或手动选"
            },
            ok = exitMatches,
            countsTowardAlignment = true,
        )

        val probe = exitProbe
        val exitCountryOk = probe.result?.country?.equals(profile.code, ignoreCase = true) == true
        val probeText = when {
            probe.busy -> "检测中…"
            probe.result != null -> {
                val name = probe.result.countryName?.let { "（$it）" }.orEmpty()
                "${probe.result.ip} · ${probe.result.country}$name · 来源 ${probe.result.source}"
            }
            probe.error != null -> "检测失败：${probe.error}"
            else -> "未检测（点击下方按钮，经当前 VPN 出口查询）"
        }
        checks += ConsistencyCheck(
            label = "出口 IP",
            current = probeText,
            target = "${profile.name}（${profile.code}）",
            status = when {
                probe.busy -> "检测中"
                exitCountryOk -> "与目标一致"
                probe.result != null -> "与目标不一致"
                else -> "未检测"
            },
            ok = exitCountryOk,
            countsTowardAlignment = true,
        )

        checks += ConsistencyCheck(
            label = "设备指纹",
            current = "${consistency.deviceModel} · Build ${consistency.deviceFingerprint.take(26)}…",
            target = "保持真机 Build 指纹；对齐语言 / 时区 / SIM / 出口",
            status = "硬件不可配置层修改",
            ok = false,
            countsTowardAlignment = false,
        )

        return RegionConsistencyReport(
            checks = checks,
            alignedCount = checks.count { it.countsTowardAlignment && it.ok },
            alignmentTotal = checks.count { it.countsTowardAlignment },
        )
    }
}
