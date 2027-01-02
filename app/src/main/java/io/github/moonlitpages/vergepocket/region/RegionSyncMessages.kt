package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfile

/** Pure report/label builders extracted from RegionViewModel. */
object RegionSyncMessages {
    fun targetHeader(profile: TargetCountryProfile): String =
        "目标：${profile.code} · ${profile.name}（${profile.timezone} · ${profile.locale}）"

    fun targetServiceNotRunning(): String =
        "特权服务未运行：请先完成步骤 1 启动服务，再点“应用目标国家”以同步 SIM / 时区 / TikTok 语言 / 定位权限 / 模拟 GPS。"

    fun targetBridgeUnavailable(error: String): String =
        "特权服务 Binder 不可用：$error；请启动/重启特权服务后重试。"

    fun targetOperationBusy(): String = "另一个区域配置操作正在进行，请稍候重试。"

    fun fingerprintLine(profile: TargetCountryProfile): String =
        "设备指纹：硬件/ROM Build 指纹保持真机原值（配置层不可改）；已尝试对齐 TikTok 应用语言、时区、SIM 与 VPN 出口；系统语言/地区在开启自动切换时已设为 ${profile.locale}，未开启时可在系统设置手动设为 ${profile.locale}。"

    fun restoreNoSaved(): String = "没有已保存的原系统语言可恢复。"

    fun restoreServiceNotRunning(): String =
        "特权服务未运行：请先启动特权服务后再恢复原系统语言/地区。"

    fun restoreBridgeUnavailable(error: String): String =
        "特权服务 Binder 不可用：$error；请重启特权服务后重试。"

    fun restoreSuccess(after: String): String =
        "已恢复原系统语言/地区 → $after（自动切换开关保持不变）"

    fun restoreFailure(message: String): String = "恢复原系统语言/地区失败：$message"

    fun simsEmpty(): String =
        "SIM：未检测到活动 SIM，未写入运营商覆盖（需先插入/启用 SIM）。"

    fun simsCarrierNote(profile: TargetCountryProfile): String =
        profile.defaultCarrier?.let { " · $it" } ?: "（该国家无预设运营商名，仅覆盖国家码）"

    fun simsApplied(simLabels: String, code: String, carrierNote: String): String =
        "SIM $simLabels → $code$carrierNote"

    fun simsFailed(message: String): String =
        "SIM 覆盖失败：$message；可在步骤 2 手动保存目标国家码与运营商名。"
}
