package io.github.moonlitpages.vergepocket.region

import android.app.LocaleManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import java.util.TimeZone

/** TikTok packages this app knows how to grant/query; no Douyin package. */
val TIKTOK_PACKAGES: List<String> = listOf(
    "com.zhiliaoapp.musically",
    "com.ss.android.ugc.trill",
    "com.zhiliaoapp.musically.go",
)

data class TiktokAppInfo(
    val packageName: String,
    val fineLocationGranted: Boolean = false,
    val coarseLocationGranted: Boolean = false,
    val appLocale: String = "",
    /** False when another app's per-app locale is unreadable (signature permission / API level). */
    val appLocaleKnown: Boolean = true,
)

/** Current device-side values relevant to TikTok's location signals. */
data class LocationConsistencySnapshot(
    val systemTimezone: String = "",
    val autoTimezone: Boolean = false,
    val systemLocale: String = "",
    val tiktokApps: List<TiktokAppInfo> = emptyList(),
    val locationEnabled: Boolean = false,
    val mockGpsActive: Boolean? = null,
    val deviceModel: String = "",
    val deviceFingerprint: String = "",
)

object LocationConsistencyReader {
    fun read(context: Context): LocationConsistencySnapshot {
        val systemLocale = runCatching {
            context.resources.configuration.locales[0].toLanguageTag()
        }.getOrNull().orEmpty()
        val locationOn = runCatching {
            val manager = context.getSystemService(LocationManager::class.java)
            when {
                manager == null -> false
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> manager.isLocationEnabled
                else -> Settings.Secure.getInt(context.contentResolver, Settings.Secure.LOCATION_MODE, 0) != 0
            }
        }.getOrDefault(false)
        val autoTz = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME_ZONE, 0) == 1
        }.getOrDefault(false)
        return LocationConsistencySnapshot(
            systemTimezone = TimeZone.getDefault().id,
            autoTimezone = autoTz,
            systemLocale = systemLocale,
            tiktokApps = readTiktokApps(context),
            locationEnabled = locationOn,
            mockGpsActive = null,
            deviceModel = listOf(Build.MANUFACTURER, Build.MODEL).filter { it.isNotBlank() }.joinToString(" "),
            deviceFingerprint = Build.FINGERPRINT,
        )
    }

    private fun readTiktokApps(context: Context): List<TiktokAppInfo> {
        val pm = context.packageManager
        return TIKTOK_PACKAGES.mapNotNull { pkg ->
            val installed = runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            if (!installed) return@mapNotNull null
            var locale = ""
            var localeKnown = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // getApplicationLocales(otherPackage) needs READ_APP_SPECIFIC_LOCALES,
                // a signature|installer permission normal third-party apps do not hold.
                val list = runCatching {
                    context.getSystemService(LocaleManager::class.java)?.getApplicationLocales(pkg)
                }.getOrNull()
                if (list != null) {
                    localeKnown = true
                    locale = if (list.isEmpty) "" else list[0].toLanguageTag()
                }
            }
            TiktokAppInfo(
                packageName = pkg,
                fineLocationGranted = pm.checkPermission(android.Manifest.permission.ACCESS_FINE_LOCATION, pkg) ==
                    PackageManager.PERMISSION_GRANTED,
                coarseLocationGranted = pm.checkPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION, pkg) ==
                    PackageManager.PERMISSION_GRANTED,
                appLocale = locale,
                appLocaleKnown = localeKnown,
            )
        }
    }
}

/**
 * Human-readable device fingerprint snapshot. Build/model values always come
 * from the running device; only the optional locale/timezone experiment is
 * reported separately so users can verify what was (and was not) aligned.
 */
object DeviceFingerprintReport {
    fun format(
        snapshot: LocationConsistencySnapshot,
        syncSystemLocale: Boolean,
        androidRelease: String,
        sdk: Int,
    ): String = buildString {
        appendLine("设备：${snapshot.deviceModel.ifBlank { "未知" }}")
        appendLine("Android $androidRelease（SDK $sdk）")
        appendLine("Build 指纹：${snapshot.deviceFingerprint.ifBlank { "未知" }}")
        appendLine(
            "系统语言/地区：${snapshot.systemLocale.ifBlank { "未知" }} · " +
                "时区：${snapshot.systemTimezone.ifBlank { "未知" }}" +
                "（自动时区${if (snapshot.autoTimezone) "开" else "关"}）",
        )
        if (snapshot.tiktokApps.isEmpty()) {
            appendLine("TikTok 应用语言：未检测到已安装的 TikTok 包")
        } else {
            appendLine("TikTok 应用语言：")
            snapshot.tiktokApps.forEach { app ->
                val locale = when {
                    !app.appLocaleKnown -> "未读取（受系统权限/版本限制）"
                    app.appLocale.isBlank() -> "未单独设置（跟随系统）"
                    else -> app.appLocale
                }
                appendLine("· ${app.packageName}：$locale")
            }
        }
        appendLine("整机系统语言/地区实验：${if (syncSystemLocale) "已开启" else "未开启（默认）"}")
        appendLine(
            "策略：Build 指纹、型号与设备代号保持真机原值，本应用不改写；" +
                "可选实验只对齐语言/地区/时区，可在“解锁”页一键恢复。",
        )
        appendLine("Android ID、广告 ID 等未改动；若以后模拟 Build，会在本卡标注“模拟”并可还原。")
    }
}
