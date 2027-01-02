package io.github.moonlitpages.vergepocket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import io.github.moonlitpages.vergepocket.ui.Text
import io.github.moonlitpages.vergepocket.ui.i18n.LocalUiLanguage
import io.github.moonlitpages.vergepocket.ui.i18n.UiTranslator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.moonlitpages.vergepocket.core.ClashConfig
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.core.ProfileMeta
import io.github.moonlitpages.vergepocket.core.YamlCodec
import io.github.moonlitpages.vergepocket.ui.FormDialog
import io.github.moonlitpages.vergepocket.ui.IssueList
import io.github.moonlitpages.vergepocket.ui.LabeledDropdown
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.Pill
import io.github.moonlitpages.vergepocket.ui.ScreenHeader
import io.github.moonlitpages.vergepocket.ui.UiState
import io.github.moonlitpages.vergepocket.ui.VergeCard
import io.github.moonlitpages.vergepocket.ui.formatTimestamp

private val PROXY_TYPES = listOf(
    "ss", "ssr", "vmess", "vless", "trojan", "hysteria2", "hysteria", "tuic",
    "wireguard", "http", "socks5", "snell", "ssh", "anytls", "mieru",
)

private val LOG_LEVELS = listOf("debug", "info", "warning", "error", "silent")
private val GROUP_TYPES = listOf("select", "url-test", "fallback", "load-balance")

@Composable
fun ProfileDetailScreen(
    vm: MainViewModel,
    state: UiState,
    profileId: String,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenYaml: (String) -> Unit,
) {
    LaunchedEffect(profileId) { vm.openProfile(profileId) }
    val opened = state.opened?.takeIf { it.meta.id == profileId }
    if (opened == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
            ScreenHeader("配置详情", onBack = onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        return
    }

    val parsed = remember(opened.yaml) { ConfigValidator.validateText(opened.yaml) }
    val config = parsed.config
    val report = opened.report
    val meta = opened.meta
    val isActive = state.active?.id == meta.id

    var showProxyDialog by remember { mutableStateOf(false) }
    var editingProxy by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var ruleEditor by remember { mutableStateOf<Pair<Int?, String>?>(null) }
    var pendingDeleteProxy by remember { mutableStateOf<String?>(null) }
    var pendingDeleteGroup by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader("配置详情", meta.name, onBack = onBack)
        }
        item {
            VergeCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(meta.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), localize = false)
                    Pill(meta.source.label)
                    if (isActive) {
                        Pill("当前", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "更新于 ${formatTimestamp(meta.updatedAt)} · 校验：${if (report.ok) "通过" else "${report.errors.size} 项错误"}，${report.warnings.size} 条提示",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (report.issues.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    IssueList(report)
                }
                if (!meta.sourceUrl.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { vm.refreshSubscription(meta.id) },
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text(if (state.busy) "正在更新订阅…" else "更新订阅内容") }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onOpenChat(meta.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("对话配置") }
                    OutlinedButton(
                        onClick = { onOpenYaml(meta.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("YAML 源码") }
                }
                if (!isActive) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.activateProfile(meta.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("设为当前配置") }
                }
            }
        }

        if (config == null) {
            item {
                VergeCard {
                    Text("当前 YAML 无法解析，结构化编辑不可用。", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        parsed.report.errors.firstOrNull()?.display() ?: "YAML 语法错误",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { onOpenYaml(meta.id) }, shape = RoundedCornerShape(16.dp)) {
                        Text("打开 YAML 源码修复")
                    }
                }
            }
        } else {
            item {
                BaseSettingsCard(config = config, vm = vm, profileId = meta.id)
            }

            val proxies = config.proxyEntries()
            item {
                SectionHeading(
                    title = "代理节点",
                    subtitle = "${proxies.size} 个节点 · 保留任意 Mihomo 节点的附加 YAML 字段",
                ) {
                    editingProxy = null
                    showProxyDialog = true
                }
            }
            if (proxies.isEmpty()) {
                item {
                    HintCard("还没有代理节点。点击“添加”，按节点类型填写服务器、端口和凭据。")
                }
            } else {
                itemsIndexed(proxies, key = { index, item -> "proxy-$index-${item["name"]}" }) { _, proxy ->
                    val name = proxy["name"] as? String ?: "未命名"
                    val type = proxy["type"] as? String ?: "?"
                    val server = proxy["server"] as? String ?: "?"
                    val port = proxy["port"]?.toString() ?: "?"
                    ItemRow(
                        title = name,
                        subtitle = "$type · $server:$port",
                        onEdit = {
                            editingProxy = proxy
                            showProxyDialog = true
                        },
                        onDelete = { pendingDeleteProxy = name },
                    )
                }
            }

            val groups = config.groupEntries()
            item {
                SectionHeading(
                    title = "策略组",
                    subtitle = "${groups.size} 个策略组 · select 可在运行时手动切换",
                ) {
                    editingGroup = null
                    showGroupDialog = true
                }
            }
            if (groups.isEmpty()) {
                item { HintCard("还没有策略组。规则的目标可以是 DIRECT/REJECT，或在这里创建的策略组。") }
            } else {
                itemsIndexed(groups, key = { index, item -> "group-$index-${item["name"]}" }) { _, group ->
                    val name = group["name"] as? String ?: "未命名"
                    val type = group["type"] as? String ?: "?"
                    val members = (group["proxies"] as? List<*>)?.filterIsInstance<String>().orEmpty()
                    val memberText = when {
                        members.isNotEmpty() -> members.joinToString(" · ")
                        group["use"] != null -> "使用 provider: ${(group["use"] as? List<*>)?.joinToString("、").orEmpty()}"
                        group["include-all"] == true -> "包含全部代理"
                        else -> "未设置成员"
                    }
                    ItemRow(
                        title = name,
                        subtitle = "$type · $memberText",
                        onEdit = {
                            editingGroup = group
                            showGroupDialog = true
                        },
                        onDelete = { pendingDeleteGroup = name },
                    )
                }
            }

            val rules = config.ruleEntries()
            item {
                SectionHeading(
                    title = "规则",
                    subtitle = "${rules.size} 条规则 · 从上到下匹配",
                ) {
                    ruleEditor = null to ""
                }
            }
            if (rules.isEmpty()) {
                item { HintCard("还没有规则。添加例如 DOMAIN-SUFFIX,example.com,PROXY，最后放一条兜底规则。") }
            } else {
                itemsIndexed(rules, key = { index, item -> "rule-$index-$item" }) { index, rule ->
                    RuleRow(
                        index = index,
                        rule = rule,
                        isFirst = index == 0,
                        isLast = index == rules.lastIndex,
                        onMoveUp = { vm.moveRule(index, -1)?.let(vm::showMessage) },
                        onMoveDown = { vm.moveRule(index, 1)?.let(vm::showMessage) },
                        onEdit = { ruleEditor = index to rule },
                        onDelete = { vm.deleteRule(index)?.let(vm::showMessage) },
                    )
                }
            }
        }
    }

    if (showProxyDialog) {
        ProxyEditorDialog(
            existing = editingProxy,
            onDismiss = {
                showProxyDialog = false
                editingProxy = null
            },
            onSave = { map ->
                vm.upsertProxy(map, editingProxy?.get("name") as? String)
            },
        )
    }
    if (showGroupDialog && config != null) {
        GroupEditorDialog(
            existing = editingGroup,
            config = config,
            onDismiss = {
                showGroupDialog = false
                editingGroup = null
            },
            onSave = { map ->
                vm.upsertGroup(map, editingGroup?.get("name") as? String)
            },
        )
    }
    ruleEditor?.let { (index, initial) ->
        RuleEditorDialog(
            title = if (index == null) "添加规则" else "编辑规则",
            initial = initial,
            onDismiss = { ruleEditor = null },
            onSave = { text ->
                if (index == null) vm.addRule(text) else vm.updateRule(index, text)
            },
        )
    }
    pendingDeleteProxy?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProxy = null },
            title = { Text("删除代理节点？") },
            text = { Text("将删除节点「$name」。如果策略组或规则仍在引用它，校验会失败并阻止删除。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteProxy = null
                    vm.deleteProxy(name)?.let(vm::showMessage)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteProxy = null }) { Text("取消") } },
        )
    }
    pendingDeleteGroup?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { Text("删除策略组？") },
            text = { Text("将删除策略组「$name」。如果仍有规则或其他策略组引用它，校验会失败并阻止删除。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteGroup = null
                    vm.deleteGroup(name)?.let(vm::showMessage)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteGroup = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String, onAdd: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onAdd) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("添加")
        }
    }
}

@Composable
private fun HintCard(text: String) {
    VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, contentPadding = 14.dp) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ItemRow(
    title: String,
    subtitle: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                localize = false,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = UiTranslator.translate("编辑 $title", LocalUiLanguage.current)) }
        IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = UiTranslator.translate("删除 $title", LocalUiLanguage.current)) }
    }
}

@Composable
private fun RuleRow(
    index: Int,
    rule: String,
    isFirst: Boolean,
    isLast: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                "#${index + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(30.dp).padding(top = 2.dp),
            )
            Text(
                rule,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
                localize = false,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "上移",
                style = MaterialTheme.typography.labelSmall,
                color = if (isFirst) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary,
            )
            IconButton(onClick = onMoveUp, enabled = !isFirst, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = UiTranslator.translate("上移规则", LocalUiLanguage.current))
            }
            Text(
                "下移",
                style = MaterialTheme.typography.labelSmall,
                color = if (isLast) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary,
            )
            IconButton(onClick = onMoveDown, enabled = !isLast, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = UiTranslator.translate("下移规则", LocalUiLanguage.current))
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Edit, contentDescription = UiTranslator.translate("编辑规则", LocalUiLanguage.current))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Delete, contentDescription = UiTranslator.translate("删除规则", LocalUiLanguage.current))
            }
        }
    }
}

@Composable
private fun BaseSettingsCard(config: ClashConfig, vm: MainViewModel, profileId: String) {
    val initialPort = (config.int("mixed-port") ?: 7890).toString()
    val initialAllowLan = config.bool("allow-lan") ?: false
    val initialIpv6 = config.bool("ipv6") ?: false
    val initialLogLevel = config.string("log-level")?.takeIf { it in LOG_LEVELS } ?: "info"
    var port by remember(profileId, initialPort) { mutableStateOf(initialPort) }
    var allowLan by remember(profileId, initialAllowLan) { mutableStateOf(initialAllowLan) }
    var ipv6 by remember(profileId, initialIpv6) { mutableStateOf(initialIpv6) }
    var logLevel by remember(profileId, initialLogLevel) { mutableStateOf(initialLogLevel) }
    var error by remember { mutableStateOf<String?>(null) }

    VergeCard {
        Text("基础设置", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(3.dp))
        Text(
            "这些字段直接写入当前 YAML；保存后即时校验。DNS 与其他高级字段可在 YAML 源码中编辑。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = port,
            onValueChange = {
                port = it.filter { ch -> ch.isDigit() }.take(5)
                error = null
            },
            label = { Text("mixed-port（本地混合端口）") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(8.dp))
        SwitchRow(
            title = "允许局域网连接",
            subtitle = "让同一局域网设备访问本机混合端口；会扩大暴露面，保持关闭更安全。",
            checked = allowLan,
            onCheckedChange = { allowLan = it; error = null },
        )
        SwitchRow(
            title = "启用 IPv6",
            subtitle = "仅影响保存的配置；VPN 运行时为了保持 TUN 稳定会关闭 IPv6。",
            checked = ipv6,
            onCheckedChange = { ipv6 = it; error = null },
        )
        LabeledDropdown(
            label = "日志级别",
            value = logLevel,
            options = LOG_LEVELS,
            onSelected = { logLevel = it; error = null },
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { error = vm.updateBaseSettings(port, allowLan, ipv6, logLevel) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) { Text("保存基础设置") }
        Spacer(Modifier.height(8.dp))
        Text(
            "运行模式由首页切换并持久化；YAML 中的 mode 只在首次把此配置设为当前时作为初始模式。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ProxyEditorDialog(
    existing: Map<String, Any?>?,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any?>) -> String?,
) {
    val existingName = existing?.get("name") as? String
    val existingExtras = remember(existing) {
        existing?.let { proxy ->
            val extras = proxy.filterKeys { it !in setOf("name", "type", "server", "port") }
            if (extras.isEmpty()) "" else YamlCodec.dump(extras)
        } ?: defaultProxyExtras("ss")
    }
    var name by remember { mutableStateOf(existingName.orEmpty()) }
    var type by remember { mutableStateOf(existing?.get("type") as? String ?: "ss") }
    var server by remember { mutableStateOf(existing?.get("server") as? String ?: "") }
    var port by remember { mutableStateOf(existing?.get("port")?.toString() ?: "") }
    var extras by remember { mutableStateOf(existingExtras) }
    var error by remember { mutableStateOf<String?>(null) }
    val typeOptions = remember(type) { (PROXY_TYPES + type).filter { it.isNotBlank() }.distinct() }

    FormDialog(
        title = if (existing == null) "添加代理节点" else "编辑代理节点",
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(onClick = {
                val cleanName = name.trim()
                val cleanServer = server.trim()
                val portNumber = port.trim().toIntOrNull()
                when {
                    cleanName.isEmpty() -> { error = "名称不能为空"; return@Button }
                    type.isBlank() -> { error = "类型不能为空"; return@Button }
                    cleanServer.isEmpty() -> { error = "服务器不能为空"; return@Button }
                    portNumber == null || portNumber !in 1..65535 -> { error = "端口必须是 1 到 65535 的整数"; return@Button }
                }
                val extraMap = try {
                    if (extras.isBlank()) LinkedHashMap() else YamlCodec.parse(extras)
                } catch (e: Exception) {
                    error = "附加字段不是合法 YAML 映射：${e.message?.take(160)}"
                    return@Button
                }
                val map = LinkedHashMap<String, Any?>(extraMap)
                map["name"] = cleanName
                map["type"] = type.trim()
                map["server"] = cleanServer
                map["port"] = portNumber
                val result = onSave(map)
                if (result == null) onDismiss() else error = result
            }) { Text("保存") }
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; error = null },
            label = { Text("节点名称（唯一）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        LabeledDropdown(
            label = "类型",
            value = type,
            options = typeOptions,
            onSelected = { newType ->
                val oldDefault = defaultProxyExtras(type)
                type = newType
                if (existing == null && (extras.isBlank() || extras.trim() == oldDefault.trim())) {
                    extras = defaultProxyExtras(newType)
                }
                error = null
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = server,
                onValueChange = { server = it; error = null },
                label = { Text("服务器") },
                placeholder = { Text("example.com") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter { ch -> ch.isDigit() }.take(5); error = null },
                label = { Text("端口") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(92.dp),
                shape = RoundedCornerShape(14.dp),
            )
        }
        OutlinedTextField(
            value = extras,
            onValueChange = { extras = it; error = null },
            label = { Text("附加字段（YAML 映射）") },
            supportingText = { Text("按所选类型的 Mihomo 字段填写；无需重复 name/type/server/port。") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 10,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            shape = RoundedCornerShape(14.dp),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupEditorDialog(
    existing: Map<String, Any?>?,
    config: ClashConfig,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any?>) -> String?,
) {
    val originalName = existing?.get("name") as? String
    val existingMembers = remember(existing) {
        (existing?.get("proxies") as? List<*>)?.filterIsInstance<String>().orEmpty()
    }
    var name by remember { mutableStateOf(originalName.orEmpty()) }
    var type by remember { mutableStateOf(existing?.get("type") as? String ?: "select") }
    var url by remember {
        mutableStateOf(existing?.get("url") as? String ?: "https://www.gstatic.com/generate_204")
    }
    var interval by remember {
        mutableStateOf((existing?.get("interval") as? Number)?.toString() ?: "300")
    }
    val selected = remember { mutableStateListOf<String>().apply { addAll(existingMembers) } }
    val candidates = remember(config, originalName, existingMembers) {
        val base = config.proxyEntries().mapNotNull { it["name"] as? String } +
            config.groupEntries().mapNotNull { it["name"] as? String }.filter { it != originalName } +
            listOf("DIRECT", "REJECT")
        (base + existingMembers).filter { it.isNotBlank() }.distinct()
    }
    var error by remember { mutableStateOf<String?>(null) }

    FormDialog(
        title = if (existing == null) "添加策略组" else "编辑策略组",
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(onClick = {
                val cleanName = name.trim()
                if (cleanName.isEmpty()) { error = "名称不能为空"; return@Button }
                if (selected.isEmpty()) { error = "请至少选择一个成员"; return@Button }
                val intervalNumber = interval.trim().toIntOrNull()
                if (type != "select" && url.trim().isEmpty()) { error = "健康检查 URL 不能为空"; return@Button }
                if (type != "select" && interval.isNotBlank() && (intervalNumber == null || intervalNumber <= 0)) {
                    error = "测试间隔必须是正整数（秒）"
                    return@Button
                }
                val map = LinkedHashMap<String, Any?>()
                existing?.forEach { (key, value) -> map[key] = value }
                map["name"] = cleanName
                map["type"] = type
                map["proxies"] = selected.toList()
                if (type == "select") {
                    map.remove("url")
                    map.remove("interval")
                } else {
                    map["url"] = url.trim()
                    if (intervalNumber != null) map["interval"] = intervalNumber else map.remove("interval")
                }
                val result = onSave(map)
                if (result == null) onDismiss() else error = result
            }) { Text("保存") }
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; error = null },
            label = { Text("策略组名称（唯一）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        LabeledDropdown(
            label = "类型",
            value = type,
            options = GROUP_TYPES,
            onSelected = { type = it; error = null },
        )
        if (type != "select") {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it; error = null },
                label = { Text("健康检查 URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = interval,
                onValueChange = { interval = it.filter { ch -> ch.isDigit() }.take(6); error = null },
                label = { Text("测试间隔（秒）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
        }
        Text("成员（可多选，按选择顺序生效）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            candidates.forEach { member ->
                FilterChip(
                    selected = member in selected,
                    onClick = {
                        if (member in selected) selected.remove(member) else selected.add(member)
                        error = null
                    },
                    label = { Text(member, maxLines = 1, overflow = TextOverflow.Ellipsis, localize = false) },
                )
            }
        }
        Text(
            "select 组会在“策略”页提供手动选择；其他类型由内核自动探测。引用的节点或策略组必须存在。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun RuleEditorDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> String?,
) {
    var rule by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    FormDialog(
        title = title,
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(onClick = {
                val clean = rule.trim()
                if (clean.isEmpty()) {
                    error = "规则不能为空"
                } else {
                    val result = onSave(clean)
                    if (result == null) onDismiss() else error = result
                }
            }) { Text("保存") }
        },
    ) {
        OutlinedTextField(
            value = rule,
            onValueChange = { rule = it; error = null },
            label = { Text("规则文本") },
            placeholder = { Text("DOMAIN-SUFFIX,example.com,PROXY") },
            supportingText = { Text("格式：类型,内容,策略[,no-resolve]；逻辑规则由内核解析；MATCH,策略 放最后。") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 8,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            shape = RoundedCornerShape(14.dp),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

private fun defaultProxyExtras(type: String): String = when (type) {
    "ss" -> "cipher: aes-256-gcm\npassword: \"\""
    "ssr" -> "cipher: aes-256-cfb\npassword: \"\"\nprotocol: origin\nobfs: plain"
    "vmess" -> "uuid: \"\"\nalterId: 0\ncipher: auto"
    "vless" -> "uuid: \"\"\nudp: true\nnetwork: tcp"
    "trojan" -> "password: \"\"\nsni: example.com"
    "hysteria2" -> "password: \"\"\nsni: example.com"
    "hysteria" -> "auth-str: \"\"\nup: \"30 Mbps\"\ndown: \"100 Mbps\""
    "tuic" -> "uuid: \"\"\npassword: \"\"\nsni: example.com"
    "wireguard" -> "private-key: \"\"\npublic-key: \"\"\n# 可选：preshared-key、reserved、mtu、udp"
    "http" -> "# 可选的认证字段：\n# username: user\n# password: pass"
    "socks5" -> "# 可选的认证字段：\n# username: user\n# password: pass"
    "snell" -> "psk: \"\""
    "ssh" -> "username: \"\"\npassword: \"\""
    "anytls" -> "password: \"\"\nsni: example.com"
    "mieru" -> "username: \"\"\npassword: \"\"\ntransport: TCP"
    else -> ""
}
