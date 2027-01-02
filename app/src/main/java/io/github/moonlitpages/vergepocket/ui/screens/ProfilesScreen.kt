package io.github.moonlitpages.vergepocket.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import io.github.moonlitpages.vergepocket.ui.Text
import io.github.moonlitpages.vergepocket.ui.i18n.LocalUiLanguage
import io.github.moonlitpages.vergepocket.ui.i18n.UiTranslator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import io.github.moonlitpages.vergepocket.core.ProfileMeta
import io.github.moonlitpages.vergepocket.core.ProfileSource
import io.github.moonlitpages.vergepocket.core.QrImageDecoder
import io.github.moonlitpages.vergepocket.core.SubscriptionQr
import io.github.moonlitpages.vergepocket.core.SubscriptionQrResult
import io.github.moonlitpages.vergepocket.core.SubscriptionInfoFormat
import io.github.moonlitpages.vergepocket.ui.MainViewModel
import io.github.moonlitpages.vergepocket.ui.Pill
import io.github.moonlitpages.vergepocket.ui.ScreenHeader
import io.github.moonlitpages.vergepocket.ui.SectionLabel
import io.github.moonlitpages.vergepocket.ui.UiState
import io.github.moonlitpages.vergepocket.ui.VergeCard
import io.github.moonlitpages.vergepocket.ui.formatTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Composable
fun ProfilesScreen(
    vm: MainViewModel,
    state: UiState,
    onOpenProfile: (String) -> Unit,
    onOpenChat: (String) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    var showUrlImport by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProfileMeta?>(null) }
    var deleteTarget by remember { mutableStateOf<ProfileMeta?>(null) }
    var qrDraft by remember { mutableStateOf<SubscriptionQrResult?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val handleQrText: (String) -> Unit = { contents ->
        val parsed = SubscriptionQr.parse(contents)
        if (parsed == null) {
            vm.showMessage("二维码内容不是有效的订阅地址（需 http(s):// 或 clash://install-config?url=…）")
        } else {
            qrDraft = parsed
        }
    }
    val scanOptions = remember {
        ScanOptions()
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt("扫描订阅二维码")
            .setBeepEnabled(false)
            .setOrientationLocked(false)
            .setBarcodeImageEnabled(false)
    }
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim().orEmpty()
        if (contents.isNotEmpty()) handleQrText(contents)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scanLauncher.launch(scanOptions)
        } else {
            vm.showMessage("未授予相机权限，无法扫描二维码；可在系统设置 → 应用 → 本应用 → 权限中允许相机后重试")
        }
    }
    val startQrScan: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            scanLauncher.launch(scanOptions)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importFromUri(uri) { id -> onOpenProfile(id) }
        }
    }
    val pickQrImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { decodeQrImage(context, uri) }
                if (contents.isNullOrBlank()) {
                    vm.showMessage("未能从图片识别到二维码，请选择清晰的订阅二维码图片")
                } else {
                    handleQrText(contents)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader("配置", "全部保存在应用私有目录；选择一个配置进行编辑、对话或启用。")
        }
        item {
            VergeCard {
                SectionLabel("添加配置")
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showCreate = true },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("新建空白配置")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { openDocument.launch(arrayOf("*/*")) },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("导入 YAML 文件") }
                    OutlinedButton(
                        onClick = { showUrlImport = true },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("订阅 URL 导入") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = startQrScan,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("扫码导入订阅（二维码）") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { pickQrImageLauncher.launch("image/*") },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("从相册选择二维码图片") }
                Spacer(Modifier.height(4.dp))
                Text(
                    "可直接扫描订阅链接二维码，或 clash://install-config?url=… 链接；也可从相册选择二维码图片。识别后会先显示确认对话框（仅显示来源主机，可核对后再导入），下载校验通过才会保存；首次扫码需要授予相机权限。订阅地址不会写入日志或发布文件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.busy) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (state.profiles.isEmpty()) {
            item {
                VergeCard {
                    Text("还没有任何配置")
                }
            }
        }
        items(state.profiles, key = { it.id }) { meta ->
            ProfileCard(
                meta = meta,
                isActive = state.active?.id == meta.id,
                onOpen = { onOpenProfile(meta.id) },
                onChat = { onOpenChat(meta.id) },
                onActivate = { vm.activateProfile(meta.id) },
                onRename = { renameTarget = meta },
                onDelete = { deleteTarget = meta },
            )
        }
        item {
            Text(
                "订阅地址可能包含访问令牌，只保存在本机用于更新，不会写入日志、聊天记录或备份；对话功能只在你发送消息时把当前 YAML 与对话内容发送给模型服务。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showCreate) {
        NameDialog(
            title = "新建空白配置",
            initial = "新配置",
            confirmLabel = "创建",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                showCreate = false
                vm.createBlankProfile(name) { id -> onOpenProfile(id) }
            },
        )
    }
    if (showUrlImport) {
        UrlImportDialog(
            busy = state.busy,
            onDismiss = { showUrlImport = false },
            onConfirm = { name, url ->
                showUrlImport = false
                vm.importFromUrl(name, url) { id -> onOpenProfile(id) }
            },
        )
    }
    qrDraft?.let { draft ->
        val host = runCatching { draft.url.toHttpUrlOrNull()?.host }.getOrNull() ?: "订阅主机"
        AlertDialog(
            onDismissRequest = { qrDraft = null },
            title = { Text("从二维码导入订阅？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("将下载并校验订阅；来源主机：$host")
                    if (!draft.name.isNullOrBlank()) Text("配置名称：${draft.name}")
                    Text(
                        "地址可能包含访问令牌，只保存在本机，不写入日志或发布文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.busy,
                    onClick = {
                        val parsed = draft
                        qrDraft = null
                        vm.importFromUrl(parsed.name.orEmpty(), parsed.url) { id -> onOpenProfile(id) }
                    },
                ) { Text("下载并导入") }
            },
            dismissButton = { TextButton(onClick = { qrDraft = null }) { Text("取消") } },
        )
    }
    renameTarget?.let { target ->
        NameDialog(
            title = "重命名配置",
            initial = target.name,
            confirmLabel = "保存",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                vm.renameProfile(target.id, name)
            },
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除这个配置？") },
            text = {
                Text("「${target.name}」的 YAML、对话记录和历史备份会从本机删除，操作不可恢复。")
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    vm.deleteProfile(target.id)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } },
        )
    }
    state.importFailure?.let { failure ->
        AlertDialog(
            onDismissRequest = { vm.dismissImportFailure() },
            title = { Text("导入未完成") },
            text = {
                Text(
                    failure,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            },
            confirmButton = { TextButton(onClick = { vm.dismissImportFailure() }) { Text("知道了") } },
        )
    }
}

@Composable
private fun ProfileCard(
    meta: ProfileMeta,
    isActive: Boolean,
    onOpen: () -> Unit,
    onChat: () -> Unit,
    onActivate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpen),
    ) {
        VergeCard {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            meta.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f, fill = false),
                            localize = false,
                        )
                        if (isActive) {
                            Pill("当前", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pill(meta.source.label)
                        val host = if (meta.source == ProfileSource.SUBSCRIPTION) meta.sourceUrl?.toHttpUrlOrNull()?.host else null
                        if (host != null) {
                            Text(
                                "来自 $host",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "更新于 ${formatTimestamp(meta.updatedAt)} · 点击编辑节点、策略组与规则",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val subSummary = meta.subscription?.let { SubscriptionInfoFormat.summary(it) }.orEmpty()
                    if (subSummary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            subSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = UiTranslator.translate("更多操作", LocalUiLanguage.current))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("编辑配置") }, onClick = { menu = false; onOpen() })
                        DropdownMenuItem(text = { Text("对话配置") }, onClick = { menu = false; onChat() })
                        if (!isActive) {
                            DropdownMenuItem(text = { Text("设为当前") }, onClick = { menu = false; onActivate() })
                        }
                        DropdownMenuItem(text = { Text("重命名") }, onClick = { menu = false; onRename() })
                        DropdownMenuItem(
                            text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(60)
                        error = null
                    },
                    label = { Text("配置名称") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = name.trim()
                if (trimmed.isEmpty()) error = "名称不能为空" else onConfirm(trimmed)
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

/** Reads a gallery image (bounded to 1600 px) and tries to decode a QR code. */
private fun decodeQrImage(context: Context, uri: Uri): String? {
    return runCatching {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return@runCatching null
        val longest = maxOf(bitmap.width, bitmap.height)
        val scaled = if (longest > 1600) {
            val ratio = 1600f / longest
            val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
            val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
            android.graphics.Bitmap.createScaledBitmap(bitmap, width, height, true).also {
                if (it !== bitmap) bitmap.recycle()
            }
        } else {
            bitmap
        }
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        QrImageDecoder.decodePixels(pixels, scaled.width, scaled.height)
    }.getOrNull()
}

@Composable
private fun UrlImportDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, url: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("从订阅 URL 导入") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("名称（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                    },
                    label = { Text("订阅 URL") },
                    placeholder = { Text("https://example.com/subscription") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                    shape = RoundedCornerShape(14.dp),
                )
                Text(
                    "下载的 YAML 会先做语法与字段校验；有错误时不会保存。地址可能含令牌，因此公网地址必须使用 HTTPS，仅本机/局域网可用 HTTP。地址只保存在本机，不会显示在日志中。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val trimmed = url.trim()
                    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                        error = "请输入以 http:// 或 https:// 开头的地址"
                    } else {
                        onConfirm(name.trim(), trimmed)
                    }
                },
            ) { Text("下载并导入") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
