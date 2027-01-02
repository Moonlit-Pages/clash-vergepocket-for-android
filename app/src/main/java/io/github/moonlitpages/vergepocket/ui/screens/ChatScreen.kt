package io.github.moonlitpages.vergepocket.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.moonlitpages.vergepocket.core.ApplyMode
import io.github.moonlitpages.vergepocket.core.ChatMessage
import io.github.moonlitpages.vergepocket.core.ChatPromptEnhancer
import io.github.moonlitpages.vergepocket.core.ConfigMerger
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.core.MergeSummary
import io.github.moonlitpages.vergepocket.core.sha256Hex
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.Pill
import io.github.moonlitpages.vergepocket.ui.ScreenHeader
import io.github.moonlitpages.vergepocket.ui.UiState
import io.github.moonlitpages.vergepocket.ui.VergeCard

@Composable
fun ChatScreen(
    vm: MainViewModel,
    state: UiState,
    profileId: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    LaunchedEffect(profileId) {
        if (state.opened?.meta?.id != profileId) vm.openProfile(profileId)
    }
    val opened = state.opened?.takeIf { it.meta.id == profileId }
    if (opened == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
            ScreenHeader("对话配置", onBack = onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        return
    }

    var draft by remember(profileId) { mutableStateOf("") }
    var lastEnhanced by remember(profileId) { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val itemCount = opened.messages.size + if (opened.chatBusy) 1 else 0
    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }
    LaunchedEffect(opened.enhancedPrompt) {
        val prompt = opened.enhancedPrompt ?: return@LaunchedEffect
        draft = prompt
        lastEnhanced = prompt
        vm.consumeEnhancedPrompt()
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            ScreenHeader(
                title = "对话配置",
                subtitle = opened.meta.name,
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { confirmClear = true },
                        enabled = opened.messages.isNotEmpty() && !opened.chatBusy && !opened.chatEnhancing,
                    ) { Icon(Icons.Default.Delete, contentDescription = UiTranslator.translate("清空对话", LocalUiLanguage.current)) }
                },
            )
            Text(
                "发送消息时，当前配置与最近对话会发送到“设置”中的模型服务；大配置只发送摘要和必要规则。生成结果先作为草稿展示，只有点击应用才会写入文件。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (opened.messages.isEmpty() && !opened.chatBusy) {
                item {
                    EmptyChat(
                        onUseSuggestion = { draft = it },
                    )
                }
            }
            itemsIndexed(opened.messages, key = { index, _ -> "msg-$index" }) { index, message ->
                MessageBubble(
                    vm = vm,
                    index = index,
                    message = message,
                    currentYaml = opened.yaml,
                    actionsEnabled = !opened.chatBusy && !state.busy,
                )
            }
            if (opened.chatBusy) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("模型正在生成…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (!state.apiKeyAvailable) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("先配置模型服务", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "在设置中填写 Base URL、模型名与 API Key 后即可开始对话。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = onOpenSettings, shape = RoundedCornerShape(14.dp)) { Text("去设置") }
                }
            }
        } else {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    val trimmedDraft = draft.trim()
                    val enhanceEnabled = state.settings.enhancePromptBeforeSend
                    val enhanceError = opened.enhanceError
                    val needsEnhance = enhanceEnabled &&
                        ChatPromptEnhancer.needsEnglish(trimmedDraft) &&
                        lastEnhanced != trimmedDraft
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = {
                                draft = it
                                lastEnhanced = null
                                if (opened.enhanceError != null) vm.clearEnhanceError()
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !opened.chatBusy && !opened.chatEnhancing,
                            placeholder = { Text("描述要生成或修改的配置…") },
                            maxLines = 4,
                            shape = RoundedCornerShape(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                val text = draft.trim()
                                if (text.isNotEmpty() && !opened.chatBusy && !opened.chatEnhancing) {
                                    if (enhanceEnabled && ChatPromptEnhancer.needsEnglish(text) && lastEnhanced != text) {
                                        vm.enhanceChatPrompt(text)
                                    } else {
                                        draft = ""
                                        lastEnhanced = null
                                        vm.sendChat(text)
                                    }
                                }
                            },
                            enabled = draft.isNotBlank() && !opened.chatBusy && !opened.chatEnhancing,
                        ) {
                            if (opened.chatBusy || opened.chatEnhancing) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Default.Send,
                                    contentDescription = if (needsEnhance) "增强并翻译为英文" else "发送",
                                )
                            }
                        }
                    }
                    when {
                        opened.chatEnhancing -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "正在增强并翻译为英文…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f).padding(top = 4.dp),
                            )
                            TextButton(onClick = { vm.cancelChatEnhance() }) { Text("取消") }
                        }
                        enhanceEnabled && needsEnhance && enhanceError != null -> Column(
                            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                            Text(
                                enhanceError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        val text = draft.trim()
                                        if (text.isNotEmpty() && !opened.chatBusy && !opened.chatEnhancing) {
                                            vm.enhanceChatPrompt(text)
                                        }
                                    },
                                ) { Text("重试增强") }
                                TextButton(
                                    onClick = {
                                        val text = draft.trim()
                                        if (text.isNotEmpty() && !opened.chatBusy && !opened.chatEnhancing) {
                                            draft = ""
                                            lastEnhanced = null
                                            vm.sendChat(text)
                                        }
                                    },
                                ) { Text("直接发送原文") }
                            }
                        }
                        needsEnhance && !opened.chatBusy -> Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "发送前会先增强并转为英文，填入输入框；确认后再次点发送。会调用设置中的模型服务。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(top = 4.dp),
                            )
                            TextButton(
                                onClick = {
                                    val text = draft.trim()
                                    if (text.isNotEmpty() && !opened.chatBusy && !opened.chatEnhancing) {
                                        draft = ""
                                        lastEnhanced = null
                                        vm.sendChat(text)
                                    }
                                },
                                enabled = draft.isNotBlank() && !opened.chatBusy && !opened.chatEnhancing,
                            ) { Text("直接发送原文") }
                        }
                        !enhanceEnabled -> Text(
                            "提示词增强已关闭：非英语输入将直接发送（可在设置中开启）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        else -> Text(
                            "非英语输入会先在模型服务中增强并转为英文；结果只填入输入框，确认后再次点发送才会进入对话。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空对话记录？") },
            text = { Text("只会删除这个配置在本机保存的对话消息，不会修改 YAML 配置，也不会影响已应用的修改。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearChat()
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun EmptyChat(onUseSuggestion: (String) -> Unit) {
    val suggestions = listOf(
        "给当前配置新增一个名为 Tokyo 的 select 策略组，成员为 DIRECT 和 REJECT",
        "为 example.com 添加一条走 PROXY 的 DOMAIN-SUFFIX 规则，并保留现有规则",
        "为 TikTok 域名补全代理规则，指向当前配置中的 Proxy 策略组，保留现有规则顺序",
        "解释当前配置中规则顺序与策略组的关系",
    )
    VergeCard {
        Text("把想法说成配置", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "用自然语言描述要新增、修改或解释的内容。模型会返回完整 YAML 草稿，或在大配置时返回局部补丁；应用前必须通过语法、字段与引用校验，并由你确认。SIM 运营商覆盖、内嵌特权服务与 TikTok 登录不由 YAML 控制，需在“解锁”页或 TikTok 内操作。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Text("试试这些说法", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { suggestion ->
                OutlinedButton(
                    onClick = { onUseSuggestion(suggestion) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        suggestion,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    vm: MainViewModel,
    index: Int,
    message: ChatMessage,
    currentYaml: String,
    actionsEnabled: Boolean,
) {
    if (message.role == "user") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                modifier = Modifier.widthIn(max = 330.dp),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Text(
                    message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    localize = false,
                )
            }
        }
        return
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            modifier = Modifier.widthIn(max = 348.dp),
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            color = if (message.error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
            contentColor = if (message.error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            border = if (message.error) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                Text(
                    message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    localize = message.error,
                )
                if (message.proposalYaml != null) {
                    Spacer(Modifier.height(10.dp))
                    when {
                        message.applied -> StatusNote("已应用此草稿")
                        message.discarded -> StatusNote("已放弃此草稿，配置未改动")
                        else -> ProposalPanel(
                            vm = vm,
                            index = index,
                            message = message,
                            currentYaml = currentYaml,
                            actionsEnabled = actionsEnabled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun ProposalPanel(
    vm: MainViewModel,
    index: Int,
    message: ChatMessage,
    currentYaml: String,
    actionsEnabled: Boolean,
) {
    val proposalText = message.proposalYaml ?: return
    val exact = message.proposalExact
    var mode by remember(index) { mutableStateOf(ApplyMode.MERGE) }
    var showYaml by remember(index) { mutableStateOf(false) }
    var confirmReplace by remember(index) { mutableStateOf(false) }
    val invalid = message.proposalIssues.isNotEmpty()
    val current = remember(currentYaml) { ConfigValidator.validateText(currentYaml).config }
    val proposal = remember(proposalText) { ConfigValidator.validateText(proposalText).config }
    val effectiveMode = if (exact) ApplyMode.REPLACE else mode
    val plan = remember(current, proposal, effectiveMode) {
        if (current != null && proposal != null) ConfigMerger.plan(current, proposal, effectiveMode) else null
    }
    val stale = !invalid && message.baseHash != sha256Hex(currentYaml)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("配置草稿", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Pill(
                    text = if (invalid) "校验失败" else "校验通过",
                    containerColor = if (invalid) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (invalid) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (invalid) {
                message.proposalIssues.take(8).forEach { issue ->
                    Text(
                        "• $issue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (message.proposalIssues.size > 8) {
                    Text(
                        "… 另有 ${message.proposalIssues.size - 8} 项错误",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { vm.fixProposal(index) },
                    enabled = actionsEnabled,
                    shape = RoundedCornerShape(14.dp),
                ) { Text("让模型修复") }
            } else if (plan != null) {
                Text(
                    when {
                        exact -> "大型配置局部修改：补丁已在本地应用到当前配置并生成完整结果，应用时会再次校验；无关配置保持不变。"
                        mode == ApplyMode.MERGE -> "合并：以当前配置为底，按名称更新/新增节点与策略组，保留未提及的手动项；新规则插入到第一条 MATCH 之前；其余顶层字段采用草稿值。"
                        else -> "整份替换：草稿中没有的节点、策略组和规则会被删除，只保留草稿中的内容。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (!exact) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mode == ApplyMode.MERGE,
                            onClick = { mode = ApplyMode.MERGE },
                            label = { Text("合并") },
                        )
                        FilterChip(
                            selected = mode == ApplyMode.REPLACE,
                            onClick = { mode = ApplyMode.REPLACE },
                            label = { Text("整份替换") },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                summaryLines(plan.summary).forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall, localize = false)
                }
                if (stale) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "配置在这份草稿生成后已被修改，草稿已过期。请重新发送请求生成，避免覆盖手动更改。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { vm.discardProposal(index) }, enabled = actionsEnabled) { Text("放弃") }
                    Spacer(Modifier.weight(1f))
                    if (exact) {
                        Button(
                            onClick = { vm.applyProposal(index, ApplyMode.REPLACE) },
                            enabled = actionsEnabled && !stale && !plan.summary.isEmpty,
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("应用修改") }
                    } else if (mode == ApplyMode.MERGE) {
                        FilledTonalButton(
                            onClick = { vm.applyProposal(index, ApplyMode.MERGE) },
                            enabled = actionsEnabled && !stale && !plan.summary.isEmpty,
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("应用合并") }
                    } else {
                        Button(
                            onClick = { confirmReplace = true },
                            enabled = actionsEnabled && !stale && !plan.summary.isEmpty,
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("整份替换") }
                    }
                }
                TextButton(onClick = { showYaml = !showYaml }) {
                    Text(if (showYaml) "收起草稿 YAML" else "查看草稿 YAML")
                }
                if (showYaml) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SelectionContainer {
                            Text(
                                proposalText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 210.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp),
                            )
                        }
                    }
                }
            } else {
                Text(
                    "草稿无法解析，请让模型重新生成。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("确认整份替换？") },
            text = {
                Text("草稿中没有的代理节点、策略组和规则会被删除，当前配置将被替换。此操作会保存到本机配置；应用会先创建一份历史备份。")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReplace = false
                    vm.applyProposal(index, ApplyMode.REPLACE)
                }) { Text("确认替换", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("取消") } },
        )
    }
}

private fun summaryLines(summary: MergeSummary): List<String> {
    val lines = ArrayList<String>()
    lines += "节点：新增 ${summary.addedProxies.size} · 更新 ${summary.updatedProxies.size} · 删除 ${summary.removedProxies.size}"
    lines += "策略组：新增 ${summary.addedGroups.size} · 更新 ${summary.updatedGroups.size} · 删除 ${summary.removedGroups.size}"
    lines += buildString {
        append("规则：新增 ${summary.addedRules.size} · 删除 ${summary.removedRules.size}")
        if (summary.reorderedRules) append(" · 顺序变化")
    }
    if (summary.changedTopLevel.isNotEmpty()) {
        lines += "顶层字段变化：${summary.changedTopLevel.joinToString("、")}"
    }
    if (summary.isEmpty) lines += "合并结果与当前配置相同。"
    return lines
}
