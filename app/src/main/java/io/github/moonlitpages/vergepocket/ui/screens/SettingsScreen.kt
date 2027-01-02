package io.github.moonlitpages.vergepocket.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import io.github.moonlitpages.vergepocket.ui.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.moonlitpages.vergepocket.BuildConfig
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.core.SubscriptionInfoFormat
import io.github.moonlitpages.vergepocket.engine.MihomoEngine
import io.github.moonlitpages.vergepocket.region.DeviceFingerprintReport
import io.github.moonlitpages.vergepocket.region.LocationConsistencyReader
import io.github.moonlitpages.vergepocket.region.OemCompatibility
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.LabeledDropdown
import io.github.moonlitpages.vergepocket.ui.Pill
import io.github.moonlitpages.vergepocket.ui.ScreenHeader
import io.github.moonlitpages.vergepocket.ui.SectionLabel
import io.github.moonlitpages.vergepocket.ui.UiState
import io.github.moonlitpages.vergepocket.ui.VergeCard
import io.github.moonlitpages.vergepocket.ui.i18n.LocalUiLanguage
import io.github.moonlitpages.vergepocket.ui.i18n.UiTranslator
import io.github.moonlitpages.vergepocket.vpn.VpnPhase

@Composable
fun SettingsScreen(vm: MainViewModel, state: UiState) {
    val settings = state.settings
    val language = LocalUiLanguage.current
    val context = LocalContext.current
    val oem = OemCompatibility.info(Build.MANUFACTURER, Build.BRAND)
    val fingerprint = LocationConsistencyReader.read(context)
    val fingerprintReport = DeviceFingerprintReport.format(
        snapshot = fingerprint,
        syncSystemLocale = settings.syncSystemLocale,
        androidRelease = Build.VERSION.RELEASE,
        sdk = Build.VERSION.SDK_INT,
    )
    val running = state.phase is VpnPhase.Running
    LaunchedEffect(running) {
        if (running) {
            vm.refreshTiktokDiagnostics()
            vm.refreshProviderDiagnostics()
        }
    }
    val selectGroups = remember(state.activeYaml) {
        ConfigValidator.validateText(state.activeYaml).config
            ?.groupEntries()
            ?.filter { it["type"] == "select" }
            ?.mapNotNull { it["name"] as? String }
            ?.filter { it.isNotBlank() }
            .orEmpty()
    }
    val clipboard = LocalClipboardManager.current
    var baseUrl by remember(settings.apiBaseUrl) { mutableStateOf(settings.apiBaseUrl) }
    var model by remember(settings.apiModel) { mutableStateOf(settings.apiModel) }
    var apiKey by remember { mutableStateOf("") }
    var baseUrlError by remember { mutableStateOf<String?>(null) }
    var modelError by remember { mutableStateOf<String?>(null) }
    val keyStatus = when {
        state.apiKeyAvailable -> "已通过 Android Keystore 加密保存"
        state.apiKeyStored -> "检测到记录但无法解密，请重新输入"
        else -> "尚未保存 API Key"
    }
    val diagnostics = remember(settings, state.active) {
        buildString {
            appendLine("Clash Vergepocket for Android ${BuildConfig.VERSION_NAME}")
            appendLine("内核：${MihomoEngine.CORE_LABEL}")
            appendLine("Android ${Build.VERSION.RELEASE}（SDK ${Build.VERSION.SDK_INT}）· ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Build：${Build.FINGERPRINT}")
            appendLine(
                "目标国家：" + when {
                    settings.targetCountry.isBlank() -> "未设置"
                    settings.targetCountry == TargetCountryProfiles.CUSTOM_KEY -> "自定义"
                    else -> settings.targetCountry
                },
            )
            appendLine("模拟 GPS 期望：" + settings.mockGpsCountry.ifBlank { "无" })
            appendLine("首次设置向导已关闭：${settings.onboardingDone}")
            appendLine("当前配置：${state.active?.name.orEmpty()}（${state.active?.source?.label.orEmpty()}）")
            val sub = state.active?.subscription?.let { SubscriptionInfoFormat.summary(it) }.orEmpty()
            appendLine("订阅流量/到期：${sub.ifBlank { "未提供或未更新" }}")
            appendLine("DNS 防泄露：" + if (settings.dnsLeakGuard) "已开启（DoH 经目标策略组）" else "关闭")
            appendLine("VPN 路由：IPv4 + IPv6 接管（IPv6 流量 REJECT）")
            append("不含订阅 URL、API Key、节点地址与登录信息")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader("设置", "模型接入、密钥保护与后台运行偏好。")
        }
        item {
            val languageOptions = listOf(
                "system" to "跟随系统",
                "zh" to "简体中文",
                "en" to "English",
                "ja" to "日本語",
            )
            val currentLanguageLabel = languageOptions
                .firstOrNull { it.first == settings.uiLanguage }?.second ?: "跟随系统"
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                LabeledDropdown(
                    label = "界面语言",
                    value = currentLanguageLabel,
                    options = languageOptions.map { it.second },
                    onSelected = { label ->
                        val code = languageOptions.firstOrNull { it.second == label }?.first ?: "system"
                        vm.setUiLanguage(code)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "切换后立即生效；只改变本应用界面语言，不改系统语言或 TikTok 应用语言。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            VergeCard {
                SectionLabel("OpenAI 兼容对话接口")
                Spacer(Modifier.height(8.dp))
                Text(
                    "对话式配置调用 {Base URL}/chat/completions。只填到 /v1 或服务根路径即可；也可以粘贴完整 /chat/completions 地址，应用不会重复追加。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; baseUrlError = null },
                    label = { Text("Base URL") },
                    placeholder = { Text("https://api.openai.com/v1") },
                    singleLine = true,
                    isError = baseUrlError != null,
                    supportingText = baseUrlError?.let { message -> { Text(message) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it; modelError = null },
                    label = { Text("模型名") },
                    placeholder = { Text("例如 deepseek-chat / gpt-4o-mini / qwen-plus") },
                    singleLine = true,
                    isError = modelError != null,
                    supportingText = modelError?.let { message -> { Text(message) } },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    placeholder = {
                        Text(
                            when {
                                state.apiKeyAvailable -> "已保存，留空则保持不变"
                                state.apiKeyStored -> "无法解密，请重新输入"
                                else -> "sk-…（保存后不回显）"
                            },
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { Text(keyStatus) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("非英语输入先增强为英文", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "默认开启：中文、日文等非英语输入会先经模型增强并译为英文，填入输入框由你确认后再发送。可取消或重试；失败时可直接发送原文。关闭后非英语输入将直接发送。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.enhancePromptBeforeSend,
                        onCheckedChange = { vm.setEnhancePromptBeforeSend(it) },
                    )
                }
                Spacer(Modifier.height(4.dp))
                if (state.busy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            var valid = true
                            if (baseUrl.isBlank()) {
                                baseUrlError = "请填写 Base URL"
                                valid = false
                            }
                            if (model.isBlank()) {
                                modelError = "请填写模型名"
                                valid = false
                            }
                            if (!valid) return@Button
                            val error = vm.saveApiSettings(baseUrl, model, apiKey)
                            if (error == null) {
                                apiKey = ""
                                baseUrlError = null
                                modelError = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("保存设置") }
                    OutlinedButton(
                        onClick = { vm.testApiConnection() },
                        enabled = !state.busy && state.apiKeyAvailable,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("测试连接") }
                }
                if (state.apiKeyStored) {
                    TextButton(
                        onClick = { vm.clearApiKey() },
                        modifier = Modifier.padding(top = 2.dp),
                    ) { Text("清除已保存的 API Key", color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.height(6.dp))
                NoticeLines(
                    listOf(
                        "Base URL 示例：OpenAI https://api.openai.com/v1；DeepSeek https://api.deepseek.com/v1；Ollama http://10.0.2.2:11434/v1（模拟器访问宿主机）。",
                        "模型名必须与所填服务当前提供的模型一致；例如 deepseek-chat、gpt-4o-mini、qwen-plus 或本地 Ollama 模型 qwen2.5:7b。",
                        "公网地址必须使用 HTTPS；只有 localhost、局域网 IP、.local 或单段内网主机名可以使用 HTTP。Base URL 不能带查询参数或用户名密码。",
                        "“测试连接”请求 /models，不消耗对话 token；部分兼容服务没有 /models，测试失败不代表对话一定不可用。",
                    ),
                )
            }
        }
        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("密钥与隐私")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("密钥状态", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Pill(
                        when {
                            state.apiKeyAvailable -> "已加密保存"
                            state.apiKeyStored -> "需要重新保存"
                            else -> "未保存"
                        },
                        if (state.apiKeyAvailable) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        if (state.apiKeyAvailable) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                NoticeLines(
                    listOf(
                        "API Key 使用 Android Keystore 中不可导出的 AES-256-GCM 密钥加密；本地只保存随机 IV 与密文，界面不回显，日志不记录请求头、请求体或密钥。",
                        "应用关闭备份与设备迁移（allowBackup=false），并为界面启用 FLAG_SECURE，减少最近任务截图泄露配置与密钥的机会。",
                        "只有发送对话消息或点击“测试连接”才会连接你设置的模型服务。对话请求包含当前配置 YAML 和最近对话；节点地址、节点凭据与规则会发送给该服务商。仅编辑、导入、启动 VPN、切换策略组不会调用模型服务。",
                        "订阅地址可能带访问令牌，只保存在应用私有元数据中用于更新；不写入日志、不显示在路径中、不随仓库或导出内容传播。",
                    ),
                )
            }
        }
        item {
            VergeCard {
                SectionLabel("网络隐私")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DNS 防泄露（实验：DoH 走目标策略组）", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "开启后运行时使用 Cloudflare DoH（1.1.1.1/1.0.0.1）并强制 respect-rules，经 TikTok 目标策略组解析；会覆盖本配置的 nameserver/fallback/nameserver-policy/direct-nameserver，但不会修改保存的 YAML。代理节点域名仍由 default-nameserver 引导解析。需要 VPN 权限，切换时若已连接会自动热重载。IPv6 始终被 TUN 接管并 REJECT，避免双栈网络绕过 VPN。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.dnsLeakGuard,
                        onCheckedChange = { vm.setDnsLeakGuard(it) },
                    )
                }
            }
        }
        item {
            VergeCard {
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
                    Switch(
                        checked = settings.exitHealthGuardEnabled,
                        onCheckedChange = { vm.setExitHealthGuardEnabled(it) },
                    )
                }
                Spacer(Modifier.height(6.dp))
                val guard = state.exitGuard
                val guardText = when {
                    !settings.exitHealthGuardEnabled -> "状态：已关闭"
                    guard.active && guard.rejectingTikTok -> "状态：无健康同国出口，已暂停 TikTok（其他流量继续走 VPN）"
                    guard.active -> "状态：守护中 · 当前出口 ${guard.currentLeaf ?: "未知"}" +
                        guard.currentDelayMs?.let { " · $it ms" }.orEmpty()
                    else -> "状态：等待 VPN 连接（仅规则模式 / 日本或美国目标生效）"
                }
                Text(
                    guardText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (guard.active && guard.rejectingTikTok) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            VergeCard {
                SectionLabel("后台与启动")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("开机后自动启动 VPN", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "仅在已授予 VPN 权限时尝试启动；Android 各厂商的后台启动限制可能导致不生效，应用内启动仍是主要方式。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.startOnBoot,
                        onCheckedChange = { vm.setStartOnBoot(it) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "VPN 运行时会显示低优先级前台通知，以便系统保留连接并提供“停止”操作。若状态栏没有通知，请到系统设置允许本应用发送通知。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            VergeCard {
                SectionLabel("TikTok 出口策略组")
                Spacer(Modifier.height(6.dp))
                Text(
                    "默认自动：优先 PROXY，其次首个 select，再其次首个策略组。这里只列出当前配置的 select 组；url-test/fallback 等自动组由内核测试/故障转移，不能在策略页手动固定。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val autoLabel = "自动（PROXY / 首个 select）"
                LabeledDropdown(
                    label = "TikTok 用于出口的策略组",
                    value = if (settings.tiktokExitGroup in selectGroups) settings.tiktokExitGroup else autoLabel,
                    options = listOf(autoLabel) + selectGroups,
                    enabled = selectGroups.isNotEmpty(),
                    onSelected = { selected ->
                        vm.setTiktokExitGroup(if (selected == autoLabel) "" else selected)
                    },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "修改后需重新点“应用目标国家”或在“策略”页选择节点；只改本应用设置，不改保存的 YAML。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            val provider = state.providerDiagnostics
            VergeCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("远程 Provider（规则 / 代理）")
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = { vm.refreshProviderDiagnostics(refresh = true) },
                        enabled = running && !provider.loading,
                    ) { Text(if (provider.loading) "刷新中…" else "刷新远程") }
                }
                Spacer(Modifier.height(6.dp))
                when {
                    provider.error != null -> Text(
                        "说明：${provider.error}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    !running -> Text(
                        "启动 VPN 后可读取规则/代理 provider 状态。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    provider.providers.isEmpty() -> Text(
                        "当前配置没有外部 rule/proxy provider，或内核未报告。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        provider.providers.take(12).forEach { item ->
                            val empty = if (item.count <= 0) "（空 / 可能不可达）" else ""
                            Text(
                                "• ${item.name} · ${item.type}/${item.vehicleType} · ${item.count} 条$empty · 更新 ${item.updatedAt.take(19).replace('T', ' ').ifBlank { "未知" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.count > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                            )
                        }
                        if (provider.providers.size > 12) {
                            Text(
                                "显示前 12 个（共 ${provider.providers.size} 个）。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (provider.refreshErrors.isNotEmpty()) {
                            Text(
                                "刷新失败：${provider.refreshErrors.take(5).joinToString("；")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "读取核心 Provider 状态；“刷新远程”会逐项请求远程 provider URL（可能耗时/耗流量），不显示 URL/token；仅内存快照，不改 YAML。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            val diag = state.tiktokDiagnostics
            VergeCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("TikTok 连接诊断（只读）")
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = { vm.refreshTiktokDiagnostics() },
                        enabled = running && !diag.loading,
                    ) { Text(if (diag.loading) "正在读取…" else "刷新") }
                }
                Spacer(Modifier.height(6.dp))
                Text("目标策略组：${diag.targetGroup ?: "未找到"}", style = MaterialTheme.typography.bodySmall)
                Text("当前节点：${diag.selectedNode ?: "未选择 / 未连接"}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "当前节点延迟：" + (diag.delayMs?.let { "$it ms（刚刚探测）" } ?: "探测失败 / 暂无"),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(6.dp))
                when {
                    diag.error != null -> Text(
                        "说明：${diag.error}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    !running -> Text(
                        "启动 VPN 后可读取当前 TikTok 连接；只读本地内存快照，不保存历史。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    diag.connections.isEmpty() -> Text(
                        "当前连接共 ${diag.totalConnections} 条，其中没有 TikTok 连接。先打开 TikTok 产生流量后再点“刷新”。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        diag.connections.forEach { connection ->
                            Text(
                                "• ${connection.host} · ${connection.network} · ${connection.rule} · ${connection.chains.joinToString(" / ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            "显示前 ${diag.connections.size} 条（当前共 ${diag.totalConnections} 条连接）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "仅展示 TikTok 域名/规则/进程命中的当前连接；不保存历史、不显示订阅 URL/API Key、不读取其他应用连接详情。刷新时会经当前节点请求一次 https://www.gstatic.com/generate_204 测延迟（不携带配置或订阅信息）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("设备指纹（默认不伪造）")
                Spacer(Modifier.height(8.dp))
                Text(
                    fingerprintReport,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("OEM 兼容性提示（只读）")
                Spacer(Modifier.height(8.dp))
                Text(
                    "厂商：${Build.MANUFACTURER} ${Build.BRAND} · 归属：${oem.familyName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                oem.advices.forEach { advice ->
                    Text(
                        advice.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        advice.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    "完整兼容矩阵与验证状态见仓库 docs/OEM_COMPATIBILITY.md；本卡只读取本机厂商信息，不上传。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("诊断信息（只读）")
                Spacer(Modifier.height(8.dp))
                Text(
                    diagnostics,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(UiTranslator.translate(diagnostics, language)))
                        vm.showMessage("已复制诊断信息（不含订阅 URL、API Key 或节点地址）")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("复制诊断信息") }
                Spacer(Modifier.height(4.dp))
                Text(
                    "仅包含版本、内核、设备 Build、目标国家与订阅流量数字；可复制给维护者排查问题。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            VergeCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                SectionLabel("关于")
                Spacer(Modifier.height(8.dp))
                Text("Clash Vergepocket for Android ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("内核：${MihomoEngine.CORE_LABEL}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(
                    "独立实现的 Android 客户端，灵感与配置模型参考 clash-verge-rev；与 Clash Verge Rev、MetaCubeX 没有隶属或背书关系。代码以 GPL-3.0 发布，内核与 AAR 的来源及校验信息见仓库 THIRD_PARTY_NOTICES.md。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun NoticeLines(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { line ->
            Row(verticalAlignment = Alignment.Top) {
                Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(14.dp))
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            }
        }
    }
}
