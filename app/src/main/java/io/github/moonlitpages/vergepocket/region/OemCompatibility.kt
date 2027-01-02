package io.github.moonlitpages.vergepocket.region

import android.os.Build

enum class OemFamily(val id: String, val displayName: String) {
    XIAOMI("xiaomi", "小米 / Redmi / POCO（MIUI / HyperOS）"),
    BBK("bbk", "OPPO / OnePlus / realme（ColorOS / OxygenOS / Realme UI）"),
    SAMSUNG("samsung", "Samsung（One UI）"),
    GOOGLE("google", "Google（Pixel / AOSP）"),
    HUAWEI("huawei", "HUAWEI / HONOR（EMUI / HarmonyOS / MagicOS）"),
    VIVO("vivo", "vivo / iQOO（OriginOS / Funtouch OS）"),
    OTHER("other", "其他厂商 / Unknown"),
}

data class OemAdvice(
    val id: String,
    val title: String,
    val detail: String,
)

data class OemCompatibilityInfo(
    val familyId: String,
    val familyName: String,
    val advices: List<OemAdvice>,
)

/**
 * Static, privacy-safe OEM guidance based only on Build manufacturer/brand and
 * Android API level. It does not probe hidden APIs or claim an untested OEM is
 * supported; real-device regression is currently Xiaomi 13 Ultra / Android 17.
 */
object OemCompatibility {
    fun familyOf(manufacturer: String, brand: String = manufacturer): OemFamily {
        val haystack = "$manufacturer $brand".lowercase()
        return when {
            listOf("xiaomi", "redmi", "poco").any { it in haystack } -> OemFamily.XIAOMI
            listOf("oppo", "oneplus", "realme").any { it in haystack } -> OemFamily.BBK
            "samsung" in haystack -> OemFamily.SAMSUNG
            "google" in haystack || "pixel" in haystack -> OemFamily.GOOGLE
            listOf("huawei", "honor").any { it in haystack } -> OemFamily.HUAWEI
            listOf("vivo", "iqoo").any { it in haystack } -> OemFamily.VIVO
            else -> OemFamily.OTHER
        }
    }

    fun info(
        manufacturer: String,
        brand: String = manufacturer,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ): OemCompatibilityInfo {
        val family = familyOf(manufacturer, brand)
        val advices = buildList {
            add(
                OemAdvice(
                    "scope",
                    "实测范围",
                    "真机回归目前仅覆盖 Xiaomi 13 Ultra / Android 17（HyperOS 4.0.2.0）；其他 OEM、机型与系统版本未实测，以下提示是通用步骤与已知限制，不代表保证可用。",
                ),
            )
            add(
                OemAdvice(
                    "pairing",
                    "无线调试配对",
                    if (sdkInt < 30) {
                        "Android 11 以下无法只在本机内完成无线调试配对，需要电脑 ADB；已 root 的设备可用“Root 启动”。"
                    } else {
                        "可在“解锁”页用通知配对或手动端口/配对码；建议保持 Wi-Fi 连接并停留前台。若系统限制配对，可用电脑 ADB 或已 root 的 Root 启动。"
                    },
                ),
            )
            add(
                OemAdvice(
                    "carrier",
                    "CarrierConfig 与运营商覆盖",
                    when (family) {
                        OemFamily.XIAOMI ->
                            "SIM 覆盖：HyperOS 本机已验证 SIM1 国家码/运营商写入（测试档案 US/AT&T）；保存后请在系统设置核对 SIM 显示，并完全退出/重开 TikTok。重启/换卡/系统更新后可能需要重新应用。"
                        OemFamily.BBK ->
                            "部分 ColorOS / OxygenOS / Realme UI 版本对 shell 身份、CarrierConfigLoader 隐藏 API 或 OEM SPN 同步有差异；若保存失败，先确认特权服务与卡槽，再还原/重试。写入的是运行时覆盖，不改实体 SIM。"
                        OemFamily.SAMSUNG ->
                            "One UI 的后台与自启动策略可能回收特权服务；CarrierConfig 隐藏 API 与 SPN 同步因版本而异，请核对界面“同步结果”，本项目尚未在三星真机回归。"
                        OemFamily.GOOGLE ->
                            "Pixel/AOSP 通常更接近标准路径；仍需 Android 11+ 无线调试或电脑 ADB。CarrierConfig shell 路径按标准实现，但本项目尚未在 Pixel 真机回归。"
                        OemFamily.HUAWEI ->
                            "EMUI/HarmonyOS/MagicOS 的无线调试、后台与 CarrierConfig 实现可能不同；没有 GMS 不影响本应用基础功能。本项目尚未在华为/荣耀真机回归。"
                        OemFamily.VIVO ->
                            "OriginOS/Funtouch OS 的后台与自启动限制较严格；CarrierConfig 与 SPN 同步行为因版本而异，本项目尚未在 vivo/iQOO 真机回归。"
                        OemFamily.OTHER ->
                            "未收录厂商按通用流程：Android 11+ 无线调试或电脑 ADB/Root 启动 → 读取 SIM → 应用目标国家 → 查看“同步结果”；失败时按提示还原，不改实体 SIM。"
                    },
                ),
            )
            add(
                OemAdvice(
                    "background",
                    "后台与通知",
                    when (family) {
                        OemFamily.XIAOMI ->
                            "MIUI/HyperOS 可能限制后台与自启动；请在系统设置允许自启动/后台运行、关闭电池优化，并确保 VPN 前台通知可见。"
                        OemFamily.BBK ->
                            "ColorOS/OxygenOS/Realme UI 会按省电策略限制后台；请允许自启动/后台运行，避免省电模式回收特权服务或 VPN 前台服务。"
                        OemFamily.SAMSUNG ->
                            "One UI 的“休眠应用/深度休眠”可能回收服务；请将本应用排除并关闭电池优化，保持前台通知可见。"
                        OemFamily.GOOGLE ->
                            "Pixel/AOSP 主要受 Doze 与 Android 后台限制影响；请允许通知，并将本应用设为不受电池优化限制。"
                        OemFamily.HUAWEI ->
                            "EMUI/HarmonyOS/MagicOS 的“应用启动管理”可能限制后台；请允许手动管理/自启动，并保持通知。"
                        OemFamily.VIVO ->
                            "OriginOS/Funtouch 的“后台高耗电/自启动”限制严格；请手动允许，并保持前台通知。"
                        OemFamily.OTHER ->
                            "如状态栏没有 VPN 通知，请在系统设置允许通知，并将本应用设为允许自启动/不限制电池；前台通知可见时更易保持连接。"
                    },
                ),
            )
        }
        return OemCompatibilityInfo(
            familyId = family.id,
            familyName = family.displayName,
            advices = advices,
        )
    }
}
