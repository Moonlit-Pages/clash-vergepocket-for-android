package io.github.moonlitpages.vergepocket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import io.github.moonlitpages.vergepocket.ui.Text
import io.github.moonlitpages.vergepocket.ui.i18n.LocalUiLanguage
import io.github.moonlitpages.vergepocket.ui.i18n.UiTranslator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.Pill
import io.github.moonlitpages.vergepocket.ui.SectionLabel
import io.github.moonlitpages.vergepocket.ui.UiState
import io.github.moonlitpages.vergepocket.ui.VergeCard
import io.github.moonlitpages.vergepocket.ui.formatRate
import io.github.moonlitpages.vergepocket.vpn.VpnPhase

@Composable
fun HomeScreen(
    vm: MainViewModel,
    state: UiState,
    onEditActive: (String) -> Unit,
    onChatActive: (String) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenRegion: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartVpn: () -> Unit,
) {
    val phase = state.phase
    val running = phase is VpnPhase.Running
    val starting = phase is VpnPhase.Starting
    val failed = phase is VpnPhase.Failed

    val title = when (phase) {
        is VpnPhase.Stopped -> "尚未连接"
        is VpnPhase.Starting -> "正在连接…"
        is VpnPhase.Running -> "代理已连接"
        is VpnPhase.Failed -> "启动没有成功"
    }
    val subtitle = when (phase) {
        is VpnPhase.Stopped -> "启动后通过系统 VPN 接管设备流量"
        is VpnPhase.Starting -> "正在加载配置并建立 TUN 接口"
        is VpnPhase.Running -> "当前配置：${phase.profileName}"
        is VpnPhase.Failed -> phase.message
    }
    val activeYaml = state.activeYaml
    val parsed = remember(activeYaml) { ConfigValidator.validateText(activeYaml) }
    val activeConfig = parsed.config
    val activeReport = state.activeReport ?: parsed.report
    val heroColor = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primary
    val heroContent = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimary

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel("VERGEPOCKET")
                    Spacer(Modifier.height(4.dp))
                    Text("口袋里的代理工作台", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "编辑配置、与模型对话，然后一键接管流量。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = UiTranslator.translate("设置", LocalUiLanguage.current))
                }
            }
        }

        if (!state.settings.onboardingDone) {
            item {
                VergeCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("首次设置向导")
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { vm.dismissOnboarding() }) { Text("不再显示") }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "按 4 步完成最小配置；完成后点“不再显示”可关闭本卡片。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "1. 导入订阅：配置页可扫码、从相册选二维码或粘贴订阅 URL；无 TikTok 规则时会自动补齐。\n" +
                            "2. 在下方状态卡点“启动代理”，首次会弹出系统 VPN 授权，请允许。\n" +
                            "3. 打开“解锁”：步骤 1 完成无线调试配对并启动特权服务 → 顶部“目标国家”选择国家 → 应用目标国家。\n" +
                            "4. 自行安装并登录正版 TikTok；系统语言/地区在系统设置手动调整，应用不伪造设备 Build 指纹。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenProfiles,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("导入订阅") }
                        OutlinedButton(
                            onClick = onOpenRegion,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("打开解锁") }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = heroColor,
                contentColor = heroContent,
            ) {
                Column(Modifier.padding(22.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .background(heroContent.copy(alpha = 0.85f), CircleShape),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "VPN 状态",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = heroContent.copy(alpha = 0.78f),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(title, style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(5.dp))
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = heroContent.copy(alpha = 0.82f),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(heroContent.copy(alpha = 0.13f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                when {
                                    running -> "ON"
                                    starting -> "…"
                                    else -> "VPN"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = heroContent,
                            )
                        }
                    }

                    if (running) {
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TrafficMetric("↑ 上传", formatRate(state.traffic.up), Modifier.weight(1f), heroContent)
                            TrafficMetric("↓ 下载", formatRate(state.traffic.down), Modifier.weight(1f), heroContent)
                        }
                    } else {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "本地混合端口 ${activeConfig?.int("mixed-port") ?: 7890} · 规则由当前配置决定",
                            style = MaterialTheme.typography.bodySmall,
                            color = heroContent.copy(alpha = 0.72f),
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = { if (running) vm.stopVpn() else onStartVpn() },
                        enabled = !starting,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = heroContent,
                            contentColor = heroColor,
                            disabledContainerColor = heroContent.copy(alpha = 0.35f),
                            disabledContentColor = heroColor.copy(alpha = 0.75f),
                        ),
                    ) {
                        if (starting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = heroColor,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("正在启动")
                        } else {
                            Icon(
                                imageVector = if (running) Icons.Default.Refresh else Icons.Default.PlayArrow,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    running -> "停止代理"
                                    failed -> "重试启动"
                                    else -> "启动代理"
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            VergeCard {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("代理模式", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "运行时以这里为准；切换后立即更新内核。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(modeLabel(state.settings.mode), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip("规则", "rule", state.settings.mode, vm)
                    ModeChip("全局", "global", state.settings.mode, vm)
                    ModeChip("直连", "direct", state.settings.mode, vm)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "规则：按分流规则选择策略；全局：全部走第一个策略组；直连：不经过代理节点。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("TIKTOK 区域解锁")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("不再单独安装 Shizuku / Nrfr", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "内嵌无线调试配对、特权后端与 SIM 运营商覆盖，并为 TikTok 补充代理规则。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenRegion,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("打开区域解锁配置") }
            }
        }

        item {
            VergeCard {
                SectionLabel("当前配置")
                Spacer(Modifier.height(10.dp))
                if (state.active == null) {
                    Text("还没有配置", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("前往“配置”新建或导入。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            state.active.name,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        Pill("使用中", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pill(state.active.source.label)
                        Text(
                            "更新于 ${io.github.moonlitpages.vergepocket.ui.formatTimestamp(state.active.updatedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile("节点", (activeConfig?.proxyEntries()?.size ?: 0).toString(), Modifier.weight(1f))
                        MetricTile("策略组", (activeConfig?.groupEntries()?.size ?: 0).toString(), Modifier.weight(1f))
                        MetricTile("规则", (activeConfig?.ruleEntries()?.size ?: 0).toString(), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!activeReport.ok) {
                        Text(
                            "配置存在 ${activeReport.errors.size} 项错误，启动前需要修复。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (activeReport.warnings.isNotEmpty()) {
                        Text(
                            "校验通过，有 ${activeReport.warnings.size} 条提示。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    } else {
                        Text("校验通过", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = { state.active?.let { onEditActive(it.id) } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("编辑配置") }
                        OutlinedButton(
                            onClick = { state.active?.let { onChatActive(it.id) } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("对话配置") }
                    }
                    TextButton(onClick = onOpenProfiles, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text("管理全部配置 →")
                    }
                }
            }
        }

        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("ANDROID 上的不同做法")
                Spacer(Modifier.height(8.dp))
                NoteLine("Android 不允许普通应用修改全局 HTTP 代理，因此这里使用 VpnService + Mihomo TUN 接管流量；系统设置里的“代理”不会被改动。")
                NoteLine("VPN 出口以 IPv4 为主（内核 ipv6:false）；Android TUN 同时接管 IPv6 并用运行时规则 REJECT，避免双栈旁路；运行时开启 DNS 与 fake-ip，并移除配置中的 tun 与 external-controller，避免与本应用管理的接口冲突。")
                NoteLine("开机自启、后台存活受系统厂商策略影响；前台通知可见时更容易保持连接。")
                Spacer(Modifier.height(4.dp))
                Text(
                    "以上变换只作用于交给内核的运行时副本，不会改动你保存的 YAML。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrafficMetric(label: String, value: String, modifier: Modifier = Modifier, color: Color) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.72f))
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ModeChip(label: String, value: String, current: String, vm: MainViewModel) {
    FilterChip(
        selected = current == value,
        onClick = { vm.setMode(value) },
        label = { Text(label) },
    )
}

@Composable
private fun NoteLine(text: String) {
    Row(Modifier.padding(bottom = 7.dp), verticalAlignment = Alignment.Top) {
        Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    }
}

private fun modeLabel(mode: String): String = when (mode) {
    "global" -> "全局"
    "direct" -> "直连"
    else -> "规则"
}
