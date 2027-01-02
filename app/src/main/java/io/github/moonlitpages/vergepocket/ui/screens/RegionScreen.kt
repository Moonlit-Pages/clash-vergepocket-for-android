package io.github.moonlitpages.vergepocket.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import io.github.moonlitpages.vergepocket.ui.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.moonlitpages.vergepocket.core.ClashConfig
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.region.PrivilegedSnapshot
import io.github.moonlitpages.vergepocket.region.RegionUiState
import io.github.moonlitpages.vergepocket.region.RegionViewModel
import io.github.moonlitpages.vergepocket.region.TikTokRules
import io.github.moonlitpages.vergepocket.region.adbAccessLabel
import io.github.moonlitpages.vergepocket.region.data.CountryNodeMatcher
import io.github.moonlitpages.vergepocket.region.data.CountryPresets
import io.github.moonlitpages.vergepocket.region.data.PresetCarriers
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfile
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import io.github.moonlitpages.vergepocket.region.model.SimCardInfo
import io.github.moonlitpages.vergepocket.region.operationLabel
import io.github.moonlitpages.vergepocket.region.privilegedErrorLabel
import io.github.moonlitpages.vergepocket.ui.LabeledDropdown
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.NoticeCard
import io.github.moonlitpages.vergepocket.ui.Pill
import io.github.moonlitpages.vergepocket.ui.ScreenHeader
import io.github.moonlitpages.vergepocket.ui.SectionLabel
import io.github.moonlitpages.vergepocket.ui.UiState
import io.github.moonlitpages.vergepocket.ui.VergeCard
import io.github.moonlitpages.vergepocket.ui.formatTimestamp
import io.github.moonlitpages.vergepocket.vpn.VpnPhase

private const val CUSTOM_COUNTRY_OPTION = "手动输入国家码"

@Composable
fun RegionScreen(
    mainVm: MainViewModel,
    state: UiState,
    onOpenHome: () -> Unit,
) {
    val vm: RegionViewModel = viewModel()
    val region by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.setScreenActive(true)
                Lifecycle.Event.ON_PAUSE -> vm.setScreenActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        vm.setScreenActive(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.setScreenActive(false)
        }
    }

    LaunchedEffect(region.message) {
        val message = region.message
        if (message != null) {
            mainVm.showMessage(message)
            vm.clearMessage()
        }
    }

    val snapshot = region.snapshot
    val running = snapshot?.running == true
    val vpnRunning = state.phase is VpnPhase.Running
    val activeConfig = remember(state.activeYaml) { ConfigValidator.validateText(state.activeYaml).config }
    val TikTokRulesPresent = activeConfig?.let { TikTokRules.alreadyRouted(it) } == true
    val hasOverride = region.sims.any { it.currentConfig.isNotEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader("区域解锁", "TikTok · 内嵌特权服务 · SIM 运营商覆盖")
        }
        item {
            NoticeCard(
                "本页把 Shizuku 的无线调试配对/特权后端与 Nrfr 风格的 SIM 运营商覆盖内嵌进 VergePocket，不需要再安装 Shizuku 或 Nrfr 应用。" +
                    "但 Android 仍要求你手动开启“开发者选项 → 无线调试”并完成配对；这不是应用能代劳或绕过的系统授权。TikTok 还会计入 IP、账号、语言、定位与风控，本功能不保证解锁成功。",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        item {
            StatusStepsCard(
                serviceRunning = running,
                simOverridden = hasOverride,
                vpnReady = vpnRunning && TikTokRulesPresent,
            )
        }
        item {
            TargetCountryCard(
                vm = vm,
                region = region,
                state = state,
                activeConfig = activeConfig,
                onApplyToVpn = { profile -> mainVm.applyTargetCountryExit(profile) },
                onProbeExit = { mainVm.probeExitCountry() },
                onRecheck = {
                    vm.refreshConsistency()
                    mainVm.refreshGroups()
                },
            )
        }
        item {
            PrivilegedServiceCard(
                vm = vm,
                region = region,
                context = context,
                mainVm = mainVm,
            )
        }
        item {
            SimOverrideCard(
                vm = vm,
                region = region,
                serviceRunning = running,
                targetCountry = region.targetCountry,
            )
        }
        item {
            TikTokVpnCard(
                mainVm = mainVm,
                vpnRunning = vpnRunning,
                rulesPresent = TikTokRulesPresent,
                activeConfig = activeConfig,
                onOpenHome = onOpenHome,
            )
        }
        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("边界与后续")
                Spacer(Modifier.height(8.dp))
                Text(
                    "• 覆盖只写入 Android CarrierConfig 的运行时/会话覆盖，不会改动物理 SIM 卡；重启、系统更新、换卡或系统重建 CarrierConfig 后可能需要重新应用。\n" +
                        "• 重新进入本页并启动特权服务后，内嵌实现会尝试按上次保存的 SIM1/SIM2 覆盖自动回写（Nrfr 的兼容逻辑）。\n" +
                        "• 联网/配对依赖 Android 11+ 的无线调试；Android 11 以下非 root 设备无法仅在本应用内完成配对，仍需要电脑 ADB。已 root 设备可用“Root 启动”。\n" +
                        "• 不同厂商（特别是 OPPO/OnePlus、部分 Android 16/17 ROM）可能限制 shell 身份修改 CarrierConfig；失败时应用会显示原因，不会把失败当作成功。\n" +
                        "• 需要紧急还原时，在下方 SIM 卡片点“还原”；停用 Root/ADB 权限后下一次重启通常会清除覆盖。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { openEmbeddedManager(context, mainVm) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("打开内嵌管理页（备用 / 高级设置）") }
                Spacer(Modifier.height(4.dp))
                Text(
                    "备用管理页来自内嵌的 Shizuku 组件，可在不安装外部应用的前提下配置开机恢复、Watchdog、TCP 端口或离线启动实验功能；这些高级功能会提高耗电和安全暴露面，默认不启用，本页不替用户默认打开。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TargetCountryCard(
    vm: RegionViewModel,
    region: RegionUiState,
    state: UiState,
    activeConfig: ClashConfig?,
    onApplyToVpn: (TargetCountryProfile) -> Unit,
    onProbeExit: () -> Unit,
    onRecheck: () -> Unit,
) {
    val context = LocalContext.current
    val profile = region.targetProfile
    val consistency = region.consistency
    val apps = consistency.tiktokApps
    val options = CountryPresets.countries.map { "${it.code} · ${it.name}" } +
        "${TargetCountryProfiles.CUSTOM_KEY} · 自定义目标国家"
    val customSelected = region.targetCountry == TargetCountryProfiles.CUSTOM_KEY
    val selectedText = if (customSelected && profile != null) {
        "自定义 · ${profile.name}（${profile.code}）"
    } else {
        profile?.let { "${it.code} · ${it.name}" }.orEmpty()
    }
    var showCustomDialog by remember { mutableStateOf(false) }
    val groupName = activeConfig?.let { TikTokRules.targetGroup(it, state.settings.tiktokExitGroup) }
    val exitNode = state.groups.firstOrNull { it.name == groupName }?.selected
    val exitMatches = profile != null && exitNode != null && CountryNodeMatcher.matches(exitNode, profile)

    VergeCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("目标国家")
            Spacer(Modifier.weight(1f))
            if (region.syncingTarget) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("TikTok 定位一致性", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "选定目标国家后点“应用目标国家”：应用会尽量把 SIM 运营商覆盖、系统时区、TikTok 应用语言、TikTok 定位权限、模拟 GPS 与该国的 VPN 出口节点对齐。打开下方“同时切换系统语言/地区”后，还会切换整机语言（默认关闭）。需要先启动特权服务；VPN 需处于已连接状态才能自动切换出口。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        LabeledDropdown(
            label = "目标国家（ISO 3166-1 alpha-2）",
            value = selectedText,
            options = options,
            enabled = !region.syncingTarget,
            onSelected = { selected ->
                val code = selected.substringBefore(" · ")
                if (code == TargetCountryProfiles.CUSTOM_KEY) showCustomDialog = true else vm.selectTargetCountry(code)
            },
        )
        if (showCustomDialog) {
            CustomTargetDialog(
                initialProfile = profile,
                onDismiss = { showCustomDialog = false },
                onSave = { custom ->
                    vm.saveCustomProfile(custom)
                    showCustomDialog = false
                },
            )
        }
        if (profile == null) {
            Spacer(Modifier.height(8.dp))
            NoticeCard("尚未选择目标国家。选择并“应用”后，本页会逐项显示当前值与目标值。")
        } else {
            Spacer(Modifier.height(8.dp))
            Text("目标：${profile.code} · ${profile.name}", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                "时区 ${profile.timezone} · TikTok 应用语言 ${profile.locale} · 参考坐标 ${profile.city}（${profile.latitude}, ${profile.longitude}） · SIM 运营商 ${profile.defaultCarrier ?: "仅覆盖国家码"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            SectionLabel("当前值 → 目标值")
            Spacer(Modifier.height(4.dp))

            val timezoneOk = consistency.systemTimezone == profile.timezone
            ConsistencyLine(
                label = "时区",
                current = "${consistency.systemTimezone.ifBlank { "未知" }}（自动时区${if (consistency.autoTimezone) "开" else "关"}）",
                target = profile.timezone,
                status = if (timezoneOk) "已对齐" else "待同步",
                ok = timezoneOk,
            )

            val systemLocaleOk = consistency.systemLocale.equals(profile.locale, ignoreCase = true)
            ConsistencyLine(
                label = "系统语言/地区",
                current = consistency.systemLocale.ifBlank { "未知" } +
                    if (region.syncSystemLocale) "" else "（自动切换未开启）",
                target = profile.locale,
                status = when {
                    systemLocaleOk -> "已对齐"
                    region.syncSystemLocale -> "待同步"
                    else -> "未启用自动切换"
                },
                ok = systemLocaleOk,
            )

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
            ConsistencyLine(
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
            ConsistencyLine(
                label = "定位权限",
                current = permissionText,
                target = "精确 + 大致位置均授予",
                status = if (permissionOk) "已授予" else if (apps.isEmpty()) "无 TikTok" else "待授予",
                ok = permissionOk,
            )

            val gpsOk = consistency.locationEnabled && consistency.mockGpsActive == true
            val mockText = when (consistency.mockGpsActive) {
                true -> "模拟 GPS 已启用"
                false -> "模拟 GPS 未启用"
                null -> "模拟 GPS 未启用或状态未知"
            }
            ConsistencyLine(
                label = "GPS 定位",
                current = "定位总开关${if (consistency.locationEnabled) "开" else "关"} · $mockText",
                target = "${profile.city} ${profile.latitude}, ${profile.longitude}（gps + network 测试提供者）",
                status = if (gpsOk) "模拟已启用" else "待同步",
                ok = gpsOk,
            )

            val simsOk = region.sims.isNotEmpty() && region.sims.all {
                it.currentConfig["国家码"]?.trim()?.equals(profile.code, ignoreCase = true) == true
            }
            val simsCurrent = if (region.sims.isEmpty()) {
                "未读取到活动 SIM"
            } else {
                region.sims.joinToString(" / ") { sim ->
                    val code = sim.currentConfig["国家码"]?.trim()?.uppercase().orEmpty()
                    val carrier = sim.currentConfig["运营商名称"]?.trim().orEmpty()
                    "SIM${sim.slot} ${if (code.isBlank() && carrier.isBlank()) "未覆盖" else "$code${if (carrier.isNotBlank()) " · $carrier" else ""}"}"
                }
            }
            ConsistencyLine(
                label = "SIM 卡",
                current = simsCurrent,
                target = "${profile.code}${profile.defaultCarrier?.let { " · $it" } ?: ""}",
                status = if (simsOk) "已覆盖" else "待覆盖",
                ok = simsOk,
            )

            ConsistencyLine(
                label = "VPN 出口",
                current = if (exitNode != null && groupName != null) "$groupName → $exitNode" else "未连接 / 未选择",
                target = "${profile.name} 节点（按名称/旗帜匹配，需确认实际出口）",
                status = when {
                    exitNode == null -> "VPN 未连接"
                    exitMatches -> "节点名匹配（仍需验证）"
                    else -> "名称不匹配，可重试或手动选"
                },
                ok = exitMatches,
            )

            val probe = state.exitProbe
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
            ConsistencyLine(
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
            )

            ConsistencyLine(
                label = "设备指纹",
                current = "${consistency.deviceModel} · Build ${consistency.deviceFingerprint.take(26)}…",
                target = "保持真机 Build 指纹；对齐语言 / 时区 / SIM / 出口",
                status = "硬件不可配置层修改",
                ok = false,
            )

            val alignmentChecks = listOf(
                timezoneOk, languageOk, permissionOk, gpsOk, simsOk, exitMatches, exitCountryOk,
            ) + if (region.syncSystemLocale) listOf(systemLocaleOk) else emptyList()
            val alignedCount = alignmentChecks.count { it }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "自检：$alignedCount / ${alignmentChecks.size} 项已对齐",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (alignedCount == 7) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRecheck, enabled = !region.syncingTarget) { Text("重新检查") }
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    vm.applyTargetCountry()
                    onApplyToVpn(profile)
                },
                enabled = !region.syncingTarget,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(if (region.syncingTarget) "正在同步设备…" else "应用目标国家（同步设备与 VPN 出口）")
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("同时切换系统语言/地区", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "实验：会改变整机语言与所有应用的界面语言；默认关闭。开启后“应用目标国家”和重启自动恢复都会重设系统语言。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = region.syncSystemLocale,
                    onCheckedChange = { vm.setSyncSystemLocale(it) },
                    enabled = !region.syncingTarget,
                )
            }
            if (region.previousSystemLocales.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { vm.restoreSystemLocale() },
                    enabled = !region.syncingTarget,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("恢复原系统语言/地区（${region.previousSystemLocales}）") }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onProbeExit,
                enabled = !probe.busy && state.phase is VpnPhase.Running,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (probe.busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("正在验证出口国家…")
                } else {
                    Text("验证出口国家（经当前 VPN 出口）")
                }
            }
            if (consistency.mockGpsActive == true) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { vm.removeMockGps() },
                    enabled = !region.syncingTarget,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("移除模拟 GPS（恢复真实 / 网络定位）") }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "模拟 GPS 使用系统测试提供者（gps + network）。重启后系统测试提供者会失效；在特权服务可用时打开本页，会自动重新应用上次的目标国家系统同步（SIM 覆盖、时区、系统语言/地区（若开启自动切换）、TikTok 应用语言、定位权限与模拟 GPS；需已点过应用且未点移除）。默认参考城市见上方；多时区国家可手动在系统设置改时区。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        region.syncReport?.let { report ->
            Spacer(Modifier.height(10.dp))
            SectionLabel("同步结果")
            Spacer(Modifier.height(4.dp))
            NoticeCard(
                report,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "手动项（配置层无法可靠代替）：未开启“同时切换系统语言/地区”时，系统语言/地区在“设置 → 系统 → 语言和输入法”；硬件设备指纹（型号、Build 指纹）保持真机原值，应用不伪造；TikTok 登录、账号地区与服务端风控无法由本应用改变。时区、系统语言切换、定位权限与模拟 GPS 依赖特权服务，失败时会在“同步结果”里给出原因与手动值。出口验证仅在点击按钮时访问 Cloudflare/ipinfo 的公开 IP 查询接口（经当前代理），不上传订阅信息。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { openLocaleSettings(context) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) { Text("系统语言设置") }
            if (apps.isNotEmpty()) {
                OutlinedButton(
                    onClick = { openAppDetails(context, apps.first().packageName) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("TikTok 应用信息") }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "手动设置提示：系统语言可在系统设置中修改，或开启“同时切换系统语言/地区”自动切换；TikTok 应用信息页可强停、授予定位权限或清除缓存（清除数据会丢失本地草稿/登录态，请谨慎）。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CustomTargetDialog(
    initialProfile: TargetCountryProfile?,
    onDismiss: () -> Unit,
    onSave: (TargetCountryProfile) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    val imm = remember(view) {
        view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    }
    LaunchedEffect(Unit) {
        // AlertDialog auto-focuses the first text field, which opens the IME
        // and hides the confirm/cancel row. Clear focus shortly after layout.
        kotlinx.coroutines.delay(300)
        focusManager.clearFocus(force = true)
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }
    var code by remember { mutableStateOf(initialProfile?.code ?: "US") }
    var name by remember { mutableStateOf(initialProfile?.name ?: "自定义目标") }
    var timezone by remember { mutableStateOf(initialProfile?.timezone ?: "Asia/Tokyo") }
    var city by remember { mutableStateOf(initialProfile?.city ?: "东京") }
    var locale by remember { mutableStateOf(initialProfile?.locale ?: "ja-JP") }
    var latitude by remember { mutableStateOf(initialProfile?.latitude?.toString() ?: "35.6762") }
    var longitude by remember { mutableStateOf(initialProfile?.longitude?.toString() ?: "139.6503") }
    var carrier by remember { mutableStateOf(initialProfile?.defaultCarrier ?: "") }
    var aliases by remember { mutableStateOf(initialProfile?.nodeAliases?.joinToString(", ") ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义目标国家档案") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(max = 230.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { value -> code = value.filter { it.isLetter() }.uppercase().take(2); error = null },
                    label = { Text("国家码（ISO 3166-1 alpha-2）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { value -> name = value.take(40); error = null },
                    label = { Text("显示名") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = timezone,
                    onValueChange = { value -> timezone = value.take(64); error = null },
                    label = { Text("时区（IANA，如 Asia/Tokyo）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { value -> city = value.take(40); error = null },
                    label = { Text("参考城市") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = locale,
                    onValueChange = { value -> locale = value.take(24); error = null },
                    label = { Text("TikTok 应用语言/地区（如 ja-JP）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { value -> latitude = value.take(20); error = null },
                    label = { Text("纬度（-90 .. 90）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { value -> longitude = value.take(20); error = null },
                    label = { Text("经度（-180 .. 180）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = carrier,
                    onValueChange = { value -> carrier = value.take(48); error = null },
                    label = { Text("默认运营商名（可空；仅写国家码）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = aliases,
                    onValueChange = { value -> aliases = value.take(300); error = null },
                    label = { Text("节点名别名（逗号分隔，可空）") },
                    singleLine = false,
                    shape = RoundedCornerShape(12.dp),
                )
                Text(
                    "国家码/名称/别名用于 SIM 覆盖与节点名匹配；不包含任何订阅凭据。保存后会切换为自定义目标，仍需点“应用目标国家”才会修改系统。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { message ->
                    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lat = latitude.trim().toDoubleOrNull()
                val lon = longitude.trim().toDoubleOrNull()
                if (lat == null || lon == null) {
                    error = "纬度/经度必须是数字"
                } else {
                    val candidate = TargetCountryProfile(
                        code = code.trim().uppercase(),
                        name = name.trim(),
                        timezone = timezone.trim(),
                        city = city.trim(),
                        locale = locale.trim(),
                        latitude = lat,
                        longitude = lon,
                        defaultCarrier = carrier.trim().takeIf { it.isNotEmpty() },
                        nodeAliases = aliases.split(',', '，').map { it.trim() }.filter { it.isNotBlank() },
                    )
                    val normalized = TargetCountryProfiles.validateCustom(candidate)
                    if (normalized == null) {
                        error = "请检查：国家码 2 个字母、有效 IANA 时区、语言标签（如 ja-JP）、纬度 -90..90、经度 -180..180"
                    } else {
                        onSave(normalized)
                    }
                }
            }) { Text("保存并设为目标") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ConsistencyLine(label: String, current: String, target: String, status: String, ok: Boolean) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(86.dp),
            )
            Text(
                status,
                style = MaterialTheme.typography.labelSmall,
                color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            )
        }
        Text(
            "当前：$current",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 86.dp),
        )
        Text(
            "目标：$target",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 86.dp),
        )
    }
}

@Composable
private fun StatusStepsCard(serviceRunning: Boolean, simOverridden: Boolean, vpnReady: Boolean) {
    VergeCard {
        SectionLabel("完成进度")
        Spacer(Modifier.height(10.dp))
        StepRow("1", "启动内嵌特权服务", "无线调试配对或以 Root 启动", serviceRunning)
        StepRow("2", "写入 SIM 运营商覆盖", "选择支持 TikTok 的国家码与运营商名", simOverridden)
        StepRow("3", "VPN 接管 TikTok 流量", "添加 TikTok 规则并启动 VPN（海外出口）", vpnReady)
    }
}

@Composable
private fun StepRow(number: String, title: String, subtitle: String, done: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier.size(26.dp),
            shape = CircleShape,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = if (done) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(if (done) "✓" else number, style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PrivilegedServiceCard(
    vm: RegionViewModel,
    region: RegionUiState,
    context: Context,
    mainVm: MainViewModel,
) {
    val snapshot = region.snapshot
    var manualExpanded by remember { mutableStateOf(false) }
    var port by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var confirmRoot by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.startNotificationPairing { openDeveloperSettings(context) }
        } else {
            mainVm.showMessage("未授予通知权限，无法使用通知配对；可改用下方手动端口/配对码，或打开系统通知设置")
        }
    }
    val startNotificationPairing: () -> Unit = {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        when {
            needsPermission -> notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            snapshot?.pairingNotificationsEnabled == true -> vm.startNotificationPairing { openDeveloperSettings(context) }
            else -> mainVm.showMessage("通知配对需要关闭勿扰并允许 Clash Vergepocket for Android 通知；请先在系统通知设置中允许，再回来重试")
        }
    }

    VergeCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("步骤 1")
            Spacer(Modifier.weight(1f))
            Pill(
                when {
                    snapshot == null -> "读取中"
                    snapshot.running -> "运行中"
                    snapshot.busy -> operationLabel(snapshot.operation)
                    else -> "未运行"
                },
                if (snapshot?.running == true) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                if (snapshot?.running == true) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("内嵌特权服务（无需安装 Shizuku）", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Clash Vergepocket for Android 内含无线调试配对与 shell 身份后端（Apache-2.0 的 shizuku-embed，基于 RikkaApps/Shizuku）。它只为本应用的 SIM 运营商覆盖等明确操作提供 ADB 级权限，不向其他应用开放。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))

        if (snapshot == null) {
            if (region.initialLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("正在读取内嵌特权服务状态…", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text("无法读取内嵌特权服务状态。", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            ServiceFacts(snapshot)
            val error = privilegedErrorLabel(snapshot.errorCode)
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                NoticeCard(
                    error,
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (snapshot.busy) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (snapshot.operation == "paired" && !snapshot.running) {
                Spacer(Modifier.height(8.dp))
                NoticeCard("配对已完成。回到本应用后点击“启动特权服务”；启动完成后才能修改 SIM 配置。")
            }
            Spacer(Modifier.height(12.dp))
            if (snapshot.running) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { vm.stopService() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("停止服务") }
                    OutlinedButton(
                        onClick = { vm.startService(root = snapshot.rootMode) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("重启服务") }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "当前 UID：${snapshot.uid}（${if (snapshot.shellMode) "ADB shell" else if (snapshot.rootMode) "root" else "未知"}）· 启动方式：${snapshot.launchMode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!snapshot.pairingSupported) {
                NoticeCard(
                    "当前系统低于 Android 11，无法在应用内用无线调试配对。未 root 设备需要先用电脑 ADB 启动内嵌后端；已 root 设备可在下方用 Root 启动。",
                )
                Spacer(Modifier.height(8.dp))
                ButtonsForNotRunning(
                    snapshot = snapshot,
                    manualExpanded = manualExpanded,
                    onToggleManual = { manualExpanded = !manualExpanded },
                    onStart = { vm.startService(root = false) },
                    onStartNotification = startNotificationPairing,
                    onCancelPairing = { vm.cancelNotificationPairing() },
                    onOpenSettings = { openDeveloperSettings(context) },
                    onRequestRoot = { confirmRoot = true },
                )
                if (manualExpanded) {
                    ManualPairingSection(
                        port = port,
                        code = pairingCode,
                        onPortChange = { port = it.filter { ch -> ch.isDigit() }.take(5) },
                        onCodeChange = { pairingCode = it.filter { ch -> ch.isDigit() }.take(6) },
                        onPair = { vm.pair(port, pairingCode) },
                    )
                }
            } else {
                Text(
                    "已配对时间：${if (snapshot.lastPairedAt > 0) formatTimestamp(snapshot.lastPairedAt) else "未配对"}。首次使用请按下面顺序操作：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "① 点“通知配对（推荐）”→ ② 系统会打开开发者选项，进入“无线调试”（保持 Wi-Fi 连接）→ ③ 点“使用配对码配对设备”，保持该弹窗打开 → ④ 下拉通知栏，在 Clash Vergepocket for Android 配对通知里输入六位码（不要输入端口）→ ⑤ 配对成功后返回本应用，点“启动特权服务”。",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = startNotificationPairing,
                    enabled = !snapshot.busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) { Text(if (region.pairingRequested) "重新发起通知配对" else "通知配对（推荐）") }
                if (region.pairingRequested || snapshot.notificationPairingState !in setOf("idle", "error")) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "通知配对状态：${notificationPairingLabel(snapshot.notificationPairingState)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { vm.cancelNotificationPairing() }, enabled = !snapshot.busy) { Text("取消") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { vm.startService(root = false) },
                    enabled = !snapshot.busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("启动特权服务（使用无线调试）") }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { openDeveloperSettings(context) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("打开开发者选项") }
                    OutlinedButton(
                        onClick = { mainVm.showMessage("当前 ADB 访问状态：${adbAccessLabel(snapshot.adbAccess)}") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text(adbAccessLabel(snapshot.adbAccess).take(8)) }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { manualExpanded = !manualExpanded }) {
                        Text(if (manualExpanded) "收起步进式手动配对" else "手动输入端口/配对码（备用）")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { confirmRoot = true }) { Text("Root 启动") }
                }
                if (manualExpanded) {
                    NoticeCard("部分 Android 设置页在切到后台时会立即关闭配对端口；若手动配对一直失败，请使用上面的通知配对。端口和六位码都来自“使用配对码配对设备”弹窗。")
                    Spacer(Modifier.height(6.dp))
                    ManualPairingSection(
                        port = port,
                        code = pairingCode,
                        onPortChange = { port = it.filter { ch -> ch.isDigit() }.take(5) },
                        onCodeChange = { pairingCode = it.filter { ch -> ch.isDigit() }.take(6) },
                        onPair = { vm.pair(port, pairingCode) },
                    )
                }
            }
        }
    }

    if (confirmRoot) {
        AlertDialog(
            onDismissRequest = { confirmRoot = false },
            title = { Text("使用 Root 启动？") },
            text = {
                Text("这会让系统 Root 管理器（如 Magisk/KernelSU）弹出授权请求，并以 UID 0 启动内嵌特权后端。Root 权限比 ADB shell 更大；仅在设备已 root 且你理解风险时使用。")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRoot = false
                    vm.startService(root = true)
                }) { Text("请求 Root 启动") }
            },
            dismissButton = { TextButton(onClick = { confirmRoot = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun ButtonsForNotRunning(
    snapshot: PrivilegedSnapshot,
    manualExpanded: Boolean,
    onToggleManual: () -> Unit,
    onStart: () -> Unit,
    onStartNotification: () -> Unit,
    onCancelPairing: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestRoot: () -> Unit,
) {
    OutlinedButton(
        onClick = onOpenSettings,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) { Text("打开开发者选项") }
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = onStart,
        enabled = !snapshot.busy,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) { Text("启动特权服务（使用 ADB）") }
    Spacer(Modifier.height(6.dp))
    Row {
        TextButton(onClick = onToggleManual) {
            Text(if (manualExpanded) "收起手动配对" else "手动输入端口/配对码")
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onRequestRoot) { Text("Root 启动") }
    }
}

@Composable
private fun ManualPairingSection(
    port: String,
    code: String,
    onPortChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onPair: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = port,
            onValueChange = onPortChange,
            label = { Text("配对端口") },
            placeholder = { Text("系统配对弹窗显示的端口，例如 37123") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        OutlinedTextField(
            value = code,
            onValueChange = onCodeChange,
            label = { Text("六位配对码") },
            placeholder = { Text("系统配对弹窗显示的 6 位数字") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        OutlinedButton(
            onClick = onPair,
            enabled = port.isNotBlank() && code.length == 6,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) { Text("用端口和配对码连接") }
    }
}

@Composable
private fun ServiceFacts(snapshot: PrivilegedSnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FactRow("后端状态", if (snapshot.running) "运行中" else "未运行 · ${operationLabel(snapshot.operation)}")
        FactRow("UI/配对操作", operationLabel(snapshot.operation) + if (snapshot.busy) "（进行中）" else "")
        FactRow("无线调试", if (snapshot.wirelessDebuggingEnabled == true) "已开启" else if (snapshot.wirelessDebuggingEnabled == false) "未开启" else "未知/不可读")
        FactRow("ADB 授权", adbAccessLabel(snapshot.adbAccess))
        FactRow(
            "配对能力",
            if (snapshot.pairingSupported) "支持应用内无线调试配对" else "不支持（低于 Android 11）",
        )
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(92.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

private fun notificationPairingLabel(state: String): String = when (state) {
    "idle" -> "空闲"
    "searching" -> "正在发现配对端口"
    "code_required" -> "等待在通知中输入配对码"
    "pairing" -> "正在配对"
    "paired" -> "配对完成"
    "error" -> "配对出错"
    else -> state
}

@Composable
private fun SimOverrideCard(
    vm: RegionViewModel,
    region: RegionUiState,
    serviceRunning: Boolean,
    targetCountry: String,
) {
    VergeCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("步骤 2")
            Spacer(Modifier.weight(1f))
            if (serviceRunning) {
                TextButton(onClick = { vm.refreshSims() }, enabled = !region.simsLoading && region.applyingSlot == null) {
                    Text(if (region.simsLoading) "读取中…" else "重新读取 SIM")
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("SIM 运营商区域覆盖", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "使用系统 CarrierConfigLoader 覆盖 SIM 国家码与运营商显示名（不会改写实体 SIM）。TikTok 的 CN 区域限制常用 SIM 国家码/运营商判定；如果两张卡都是中国运营商，通常需要分别覆盖。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        if (!serviceRunning) {
            NoticeCard("先完成上方“步骤 1”：启动内嵌特权服务，才能读取或修改 SIM 配置。")
            return@VergeCard
        }
        if (region.simsError != null) {
            NoticeCard(
                "读取 SIM 失败：${region.simsError}",
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (region.simsLoading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("正在通过特权服务读取 SIM 1/2 配置…（首次读取可能需要几秒）", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (region.sims.isEmpty() && !region.simsLoading) {
            NoticeCard("没有读取到活动的 SIM 卡（或设备没有 SIM）。本工具不会伪造物理 SIM；无 SIM 时的区域识别取决于设备/TikTok 版本，可改用具备海外 SIM 或已适配的设备。")
        }
        region.sims.forEach { sim ->
            SimEditor(
                sim = sim,
                applying = region.applyingSlot == sim.slot,
                anyApplying = region.applyingSlot != null,
                targetCountry = targetCountry,
                onApply = { country, carrier -> vm.applyOverride(sim.slot, country, carrier) },
                onRestore = { vm.restoreOverride(sim.slot) },
            )
        }
    }
}

@Composable
private fun SimEditor(
    sim: SimCardInfo,
    applying: Boolean,
    anyApplying: Boolean,
    targetCountry: String,
    onApply: (country: String, carrier: String) -> Unit,
    onRestore: () -> Unit,
) {
    val countryCodes = CountryPresets.countries.map { it.code }
    val currentCode = sim.currentConfig["国家码"]?.trim()?.uppercase().orEmpty()
    val currentCarrier = sim.currentConfig["运营商名称"]?.trim().orEmpty()
    val initialCode = currentCode.takeIf { it.length == 2 }
        ?: targetCountry.takeIf { it.length == 2 }
        ?: "US"
    val initialCustom = initialCode !in countryCodes
    var customMode by remember(sim.slot, sim.currentConfig, targetCountry) { mutableStateOf(initialCustom) }
    var countryCode by remember(sim.slot, sim.currentConfig, targetCountry) { mutableStateOf(initialCode) }
    var carrierName by remember(sim.slot, sim.currentConfig, targetCountry) {
        mutableStateOf(currentCarrier.ifBlank { presetCarriersFor(initialCode).firstOrNull()?.displayName.orEmpty() })
    }
    val overrideText = when {
        currentCode.isNotBlank() || currentCarrier.isNotBlank() ->
            "已覆盖：${currentCode.ifBlank { "—" }}${if (currentCarrier.isNotBlank()) " · $currentCarrier" else ""}"
        else -> "未覆盖"
    }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "SIM ${sim.slot}" + if (sim.carrierName.isNotBlank()) " · ${sim.carrierName}" else "",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Pill(
                    if (sim.currentConfig.isEmpty()) "未覆盖" else "已覆盖",
                    if (sim.currentConfig.isEmpty()) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
                    if (sim.currentConfig.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "subId ${sim.subId} · $overrideText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(10.dp))
            val options = CountryPresets.countries.map { "${it.code} · ${it.name}" } + CUSTOM_COUNTRY_OPTION
            LabeledDropdown(
                label = "目标国家码（ISO 3166-1 alpha-2）",
                value = if (customMode) CUSTOM_COUNTRY_OPTION else (CountryPresets.countries.firstOrNull { it.code == countryCode }?.let { "${it.code} · ${it.name}" } ?: CUSTOM_COUNTRY_OPTION),
                options = options,
                enabled = !anyApplying,
                onSelected = { selected ->
                    if (selected == CUSTOM_COUNTRY_OPTION) {
                        customMode = true
                    } else {
                        customMode = false
                        countryCode = selected.substringBefore(" · ")
                        carrierName = presetCarriersFor(countryCode).firstOrNull()?.displayName.orEmpty()
                    }
                },
            )
            if (customMode) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = countryCode,
                    onValueChange = { value ->
                        countryCode = value.filter { it.isLetter() }.uppercase().take(2)
                    },
                    label = { Text("两位国家码") },
                    placeholder = { Text("例如 US、JP、GB") },
                    singleLine = true,
                    enabled = !anyApplying,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = carrierName,
                onValueChange = { carrierName = it.take(48) },
                label = { Text("运营商名称（写入 CarrierConfig）") },
                placeholder = { Text(presetCarriersFor(countryCode).firstOrNull()?.displayName ?: "例如 T-Mobile USA") },
                supportingText = {
                    val names = presetCarriersFor(countryCode).joinToString(" / ") { it.displayName }
                    Text(if (names.isNotBlank()) "该国家码预设：$names" else "可填写任意运营商显示名；建议与目标国家匹配")
                },
                singleLine = true,
                enabled = !anyApplying,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        if (countryCode.length == 2) onApply(countryCode, carrierName.trim())
                    },
                    enabled = !anyApplying && countryCode.length == 2,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (applying) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text("保存生效")
                }
                OutlinedButton(
                    onClick = onRestore,
                    enabled = !anyApplying && sim.currentConfig.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("还原") }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "写入后系统可能延迟几百毫秒生效，并需要完全退出/重新打开 TikTok。双卡分别保存；只改一张卡常常不够。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun presetCarriersFor(countryCode: String): List<PresetCarriers.CarrierPreset> =
    PresetCarriers.presets.filter { it.region == countryCode.uppercase() && it.name != "自定义" }

@Composable
private fun TikTokVpnCard(
    mainVm: MainViewModel,
    vpnRunning: Boolean,
    rulesPresent: Boolean,
    activeConfig: io.github.moonlitpages.vergepocket.core.ClashConfig?,
    onOpenHome: () -> Unit,
) {
    VergeCard {
        SectionLabel("步骤 3")
        Spacer(Modifier.height(6.dp))
        Text("VPN 接管 TikTok 流量", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "区域覆盖只影响 SIM 运营商的系统识别。TikTok 的联网请求还需要经过你的海外代理出口。这里只需向当前配置补充 TikTok 相关域名规则，指向已有的策略组（优先 PROXY，否则第一个 select 组），然后启动 VPN。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(
                if (vpnRunning) "VPN 已连接" else "VPN 未连接",
                if (vpnRunning) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                if (vpnRunning) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Pill(
                if (rulesPresent) "TikTok 规则已存在" else "尚未添加 TikTok 规则",
                if (rulesPresent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                if (rulesPresent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Spacer(Modifier.height(10.dp))
        if (activeConfig == null) {
            NoticeCard("当前配置为空或无法解析，请先到“配置”创建/选择有效的 Clash 配置。")
        } else if (!rulesPresent) {
            FilledTonalButton(
                onClick = { mainVm.addTikTokRulesToActive()?.let(mainVm::showMessage) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            ) { Text("为当前配置添加 TikTok 代理规则") }
            Spacer(Modifier.height(4.dp))
            Text(
                "只会追加缺失的 DOMAIN-SUFFIX 规则并插入到第一条 MATCH 之前；不会删除或覆盖已有节点/策略组/规则。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "当前配置已包含 TikTok 规则。请确认对应策略组的节点位于 TikTok 可用的海外地区，且在首页选择了 rule 或 global 模式。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpenHome,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
        ) { Text(if (vpnRunning) "返回首页查看 VPN 状态" else "去首页启动 VPN") }
        Spacer(Modifier.height(8.dp))
        Text(
            "如果 TikTok 仍提示网络错误或区域不支持：先确认 VPN 全局/规则出口不在中国，且 TikTok 规则命中了海外出口；再检查双卡是否都已覆盖；仍失败通常是 TikTok 的账号/IP/设备指纹风控，本工具无法也不应绕过所有检测。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun openLocaleSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_LOCALE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun openAppDetails(context: Context, packageName: String) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun openDeveloperSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun openEmbeddedManager(context: Context, mainVm: MainViewModel) {
    runCatching {
        context.startActivity(
            Intent()
                .setClassName(context.packageName, "moe.shizuku.manager.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        mainVm.showMessage("无法打开内嵌管理页：${it.message?.take(120) ?: "未知错误"}")
    }
}
