package io.github.moonlitpages.vergepocket.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.moonlitpages.vergepocket.vpn.ExitGuardStatus

/** Shared city selector used by the unlock page (also exercised by Compose UI tests). */
@Composable
fun RegionCityPicker(
    cityOptions: List<String>,
    selectedCity: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LabeledDropdown(
        label = "参考城市（定位 / 时区）",
        value = selectedCity,
        options = cityOptions,
        enabled = enabled,
        onSelected = onSelect,
        modifier = modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(4.dp))
    Text(
        "城市只影响参考坐标与时区；国家码、TikTok 应用语言、SIM 运营商与 VPN 出口不变。已列主要城市，其他国家保留默认城市。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Shared exit-health-guard card (JP/US) used by Settings. */
@Composable
fun ExitGuardCard(
    enabled: Boolean,
    status: ExitGuardStatus,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    VergeCard(modifier = modifier) {
        SectionLabel("目标出口健康守护（日本 / 美国）")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("线路不佳时只暂停 TikTok", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    "仅在规则模式、VPN 已连接且目标国家为日本或美国时生效。约每 30 秒检测 TikTok 目标策略组：优先保留当前同国且延迟 ≤1500 ms 的节点；否则切换到延迟最低的健康同国节点。若没有健康同国节点，只在运行时规则中 REJECT TikTok 域名，其他流量继续走 VPN；健康节点恢复后自动解除。不改保存的 YAML；每次最多探测 5 个候选，单次 3 秒超时。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(6.dp))
        val guardText = when {
            !enabled -> "状态：已关闭"
            status.active && status.rejectingTikTok -> "状态：无健康同国出口，已暂停 TikTok（其他流量继续走 VPN）"
            status.active -> "状态：守护中 · 当前出口 ${status.currentLeaf ?: "未知"}" +
                status.currentDelayMs?.let { " · $it ms" }.orEmpty()
            else -> "状态：等待 VPN 连接（仅规则模式 / 日本或美国目标生效）"
        }
        Text(
            guardText,
            style = MaterialTheme.typography.bodySmall,
            color = if (status.active && status.rejectingTikTok) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
