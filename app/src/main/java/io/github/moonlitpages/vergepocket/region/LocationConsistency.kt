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
            val locale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    val lm = context.getSystemService(LocaleManager::class.java)
                    val list = lm?.getApplicationLocales(pkg)
                    if (list == null || list.isEmpty) "" else list[0].toLanguageTag()
                }.getOrNull().orEmpty()
            } else {
                ""
            }
            TiktokAppInfo(
                packageName = pkg,
                fineLocationGranted = pm.checkPermission(android.Manifest.permission.ACCESS_FINE_LOCATION, pkg) ==
                    PackageManager.PERMISSION_GRANTED,
                coarseLocationGranted = pm.checkPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION, pkg) ==
                    PackageManager.PERMISSION_GRANTED,
                appLocale = locale,
            )
        }
    }
}
