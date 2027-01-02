package io.github.moonlitpages.vergepocket.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import io.github.moonlitpages.vergepocket.ui.Text
import io.github.moonlitpages.vergepocket.ui.i18n.LocalUiLanguage
import io.github.moonlitpages.vergepocket.ui.i18n.UiTranslator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.moonlitpages.vergepocket.ui.EmptyState
import io.github.moonlitpages.vergepocket.ui.GroupView
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.Pill
import io.github.moonlitpages.vergepocket.ui.ScreenHeader
import io.github.moonlitpages.vergepocket.ui.UiState
import io.github.moonlitpages.vergepocket.ui.VergeCard
import io.github.moonlitpages.vergepocket.vpn.VpnPhase

@Composable
fun StrategyScreen(
    vm: MainViewModel,
    state: UiState,
    onOpenProfiles: () -> Unit,
) {
    LaunchedEffect(state.activeYaml, state.phase) { vm.refreshGroups() }
    val running = state.phase is VpnPhase.Running
    val groupNames = state.groups.map { it.name }.toSet()

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = "策略组",
                subtitle = "来自当前配置。启动 VPN 后可直接切换 select 组的出口。",
                actions = {
                    IconButton(onClick = { vm.refreshGroups() }) {
                        Icon(Icons.Default.Refresh, contentDescription = UiTranslator.translate("刷新策略组", LocalUiLanguage.current))
                    }
                },
            )
        }
        if (state.groups.isEmpty()) {
            item {
                VergeCard {
                    EmptyState(
                        title = "当前配置没有策略组",
                        body = "在配置详情中添加 select、url-test、fallback 或 load-balance 策略组，规则才能把流量导向它。",
                    )
                    Button(
                        onClick = onOpenProfiles,
                        modifier = Modifier.fillMaxWidth(),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    ) { Text("去“配置”编辑") }
                }
            }
        } else {
            items(state.groups, key = { it.name }) { group ->
                StrategyGroupCard(group = group, groupNames = groupNames, running = running, onSelect = { member ->
                    vm.selectGroupProxy(group.name, member)
                })
            }
            item {
                Text(
                    "重启 VPN 或切换当前配置后，选择会回到内核默认值；修改配置触发的热重载会尽量保留当前选择。url-test / fallback / load-balance 由内核自动探测，不接受手动切换。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrategyGroupCard(
    group: GroupView,
    groupNames: Set<String>,
    running: Boolean,
    onSelect: (String) -> Unit,
) {
    var showAll by remember(group.name) { mutableStateOf(false) }
    val limit = 12
    val shown = if (showAll) group.members else group.members.take(limit)
    VergeCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(group.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Pill(group.type, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (group.selectable) "当前出口" else "自动选择",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (group.selected != null) {
                Pill(group.selected, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            } else {
                Text(
                    if (running) "尚未读取" else "启动后显示",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (group.selected != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                group.selectedDelayMs?.let { "最近延迟：$it ms（内核记录）" }
                    ?: if (running) "延迟：暂无内核测速记录（等待内核探测）" else "延迟：启动 VPN 后显示",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEach { member ->
                FilterChip(
                    selected = member == group.selected,
                    onClick = { onSelect(member) },
                    enabled = group.selectable && running,
                    label = {
                        Text(
                            if (member in groupNames) "$member（组）" else member,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
        if (group.members.size > limit) {
            TextButton(
                onClick = { showAll = !showAll },
                modifier = Modifier.padding(top = 2.dp),
            ) { Text(if (showAll) "收起成员" else "显示全部 ${group.members.size} 个成员") }
        }
        val nestedGroups = group.members.filter { it in groupNames }
        if (nestedGroups.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (group.selectable) {
                    "带“（组）”的是嵌套策略组：先在此处选中子组，再到下方该子组卡片手动选择节点；子组为 url-test/fallback 时由内核自动选。"
                } else {
                    "此组包含嵌套策略组（${nestedGroups.joinToString("、")}）。自动组由内核测试/故障转移；其中的 select 子组可在下方对应卡片单独手动选择。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!group.selectable) {
            Spacer(Modifier.height(4.dp))
            Text(
                "该类型由内核自动测试/故障转移，不能在这里手动指定。若需手动固定 TikTok 出口，可在“设置 → TikTok 出口策略组”选择一个 select 组。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (!running) {
            Spacer(Modifier.height(4.dp))
            Text(
                "启动 VPN 后点击成员即可切换当前出口。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
