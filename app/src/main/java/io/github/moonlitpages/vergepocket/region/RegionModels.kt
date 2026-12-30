package io.github.moonlitpages.vergepocket.region

/** Immutable view of the embedded Shizuku backend management snapshot. */
data class PrivilegedSnapshot(
    val protocolVersion: Int = 0,
    val running: Boolean = false,
    val uid: Int = -1,
    val launchMode: String = "unknown",
    val busy: Boolean = false,
    val operation: String = "idle",
    val errorCode: String? = null,
    val output: String = "",
    val pairingSupported: Boolean = false,
    val wirelessDebuggingEnabled: Boolean? = null,
    val pairingNotificationsEnabled: Boolean = false,
    val notificationPairingState: String = "idle",
    val adbAccess: String = "unknown",
    val applicationId: String = "",
    val lastPairedAt: Long = 0L,
    val writeSecureSettings: Boolean = false,
    val readAtElapsedMs: Long = 0L,
) {
    val shellMode: Boolean get() = running && uid == 2000
    val rootMode: Boolean get() = running && uid == 0
}

fun privilegedErrorLabel(code: String?): String? = when (code) {
    null, "" -> null
    "invalid_pairing_code" -> "配对码无效或已过期，请在系统无线调试页重新获取"
    "key_unavailable" -> "ADB 配对密钥不可用，请重试配对或重新打开本应用后重试"
    "permission_required" -> "缺少所需权限"
    "notifications_required" -> "需要通知权限才能使用通知配对"
    "foreground_start_denied" -> "系统不允许在后台启动前台服务，请回到应用内重试"
    "connection_timeout" -> "连接超时；请确认已连接 Wi-Fi 且无线调试处于开启状态"
    "pairing_failed" -> "无线调试配对失败；请确认端口与六位配对码来自同一个弹窗"
    "start_failed" -> "特权服务启动失败；请确认已配对、无线调试已开启"
    "invalid_pairing_code " -> "配对码无效"
    else -> "操作失败：$code"
}

fun adbAccessLabel(value: String): String = when (value) {
    "checking" -> "正在检查 ADB 授权"
    "authorized" -> "ADB 授权可用"
    "pairing_required" -> "需要无线调试配对"
    "unreachable" -> "无法连接无线调试"
    "locked" -> "设备尚未解锁"
    "key_unavailable" -> "本机 ADB 密钥不可用"
    "unknown" -> "ADB 状态未知"
    else -> value
}

fun operationLabel(operation: String): String = when (operation) {
    "idle" -> "空闲"
    "starting" -> "正在启动"
    "pairing" -> "正在配对"
    "cancelling" -> "正在取消"
    "cancelled" -> "已取消"
    "paired" -> "配对完成"
    "running" -> "运行中"
    "stopped" -> "已停止"
    "error" -> "出错"
    else -> operation
}
