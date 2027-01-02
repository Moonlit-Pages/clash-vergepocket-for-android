package io.github.moonlitpages.vergepocket.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.ui.IssueList
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.ScreenHeader
import io.github.moonlitpages.vergepocket.ui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun YamlEditorScreen(
    vm: MainViewModel,
    state: UiState,
    profileId: String,
    onBack: () -> Unit,
) {
    LaunchedEffect(profileId) {
        if (state.opened?.meta?.id != profileId) vm.openProfile(profileId)
    }
    val opened = state.opened?.takeIf { it.meta.id == profileId }
    if (opened == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
            ScreenHeader("YAML 源码", onBack = onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        return
    }

    var text by remember(profileId) { mutableStateOf(opened.yaml) }
    var outcome by remember { mutableStateOf(ConfigValidator.validateText(text)) }
    var validating by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(text) {
        validating = true
        outcome = withContext(Dispatchers.Default) { ConfigValidator.validateText(text) }
        validating = false
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        ScreenHeader(
            title = "YAML 源码",
            subtitle = "直接编辑完整 Mihomo 配置；保存前自动检查语法与字段。",
            onBack = onBack,
            actions = {
                TextButton(
                    onClick = {
                        text = opened.yaml
                        saveError = null
                    },
                ) { Text("重置") }
            },
        )
        Spacer(Modifier.height(4.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = when {
                !outcome.report.ok -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                outcome.report.warnings.isNotEmpty() -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            },
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    when {
                        validating -> "正在校验…"
                        !outcome.report.ok -> "校验未通过：${outcome.report.errors.size} 项错误，${outcome.report.warnings.size} 条警告"
                        outcome.report.warnings.isNotEmpty() -> "校验通过，有 ${outcome.report.warnings.size} 条警告"
                        else -> "校验通过，可以保存"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!outcome.report.ok) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (outcome.report.issues.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .heightIn(max = 140.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        IssueList(outcome.report, maxPerKind = 8)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                saveError = null
            },
            modifier = Modifier.fillMaxWidth().weight(1f),
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                lineHeight = 18.sp,
                fontSize = 12.sp,
            ),
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text("在此输入 YAML…") },
        )
        if (saveError != null) {
            Spacer(Modifier.height(6.dp))
            Text(saveError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "${text.length} 字符",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (validating || !outcome.report.ok) return@Button
                    val error = vm.commitOpenedYaml(text)
                    if (error == null) onBack() else saveError = error
                },
                enabled = !validating && outcome.report.ok && text.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
            ) { Text("保存并应用") }
        }
    }
}
