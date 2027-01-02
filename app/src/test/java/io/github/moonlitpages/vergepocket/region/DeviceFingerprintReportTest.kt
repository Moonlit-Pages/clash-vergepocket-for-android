package io.github.moonlitpages.vergepocket.region

import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceFingerprintReportTest {
    private val snapshot = LocationConsistencySnapshot(
        systemTimezone = "Asia/Tokyo",
        autoTimezone = true,
        systemLocale = "ja-JP",
        tiktokApps = listOf(
            TiktokAppInfo(
                packageName = "com.ss.android.ugc.trill",
                fineLocationGranted = true,
                appLocale = "ja-JP",
            ),
            TiktokAppInfo(
                packageName = "com.zhiliaoapp.musically",
                appLocale = "",
                appLocaleKnown = true,
            ),
            TiktokAppInfo(
                packageName = "com.zhiliaoapp.musically.go",
                appLocale = "",
                appLocaleKnown = false,
            ),
        ),
        locationEnabled = true,
        mockGpsActive = true,
        deviceModel = "Xiaomi 13 Ultra",
        deviceFingerprint = "Xiaomi/ishtar/ishtar:17/UP1A.231005.007/OS4.0.2.0:user/release-keys",
    )

    @Test
    fun reportsRealBuildFingerprintAndSeparatesOptionalLocaleExperiment() {
        val off = DeviceFingerprintReport.format(snapshot, syncSystemLocale = false, androidRelease = "17", sdk = 37)
        assertTrue(off.contains("设备：Xiaomi 13 Ultra"))
        assertTrue(off.contains("Build 指纹：Xiaomi/ishtar/ishtar:17/"))
        assertTrue(off.contains("系统语言/地区：ja-JP"))
        assertTrue(off.contains("Asia/Tokyo"))
        assertTrue(off.contains("com.ss.android.ugc.trill：ja-JP"))
        assertTrue(off.contains("com.zhiliaoapp.musically：未单独设置（跟随系统）"))
        assertTrue(off.contains("com.zhiliaoapp.musically.go：未读取（受系统权限/版本限制）"))
        assertTrue(off.contains("整机系统语言/地区实验：未开启（默认）"))
        assertTrue(off.contains("本应用不改写"))

        val on = DeviceFingerprintReport.format(snapshot, syncSystemLocale = true, androidRelease = "17", sdk = 37)
        assertTrue(on.contains("整机系统语言/地区实验：已开启"))
        assertTrue(on.contains("Android 17（SDK 37）"))
        assertTrue(on.contains("Build 指纹：Xiaomi/ishtar/ishtar:17/"))
    }

    @Test
    fun handlesDeviceWithoutInstalledTikTokPackages() {
        val report = DeviceFingerprintReport.format(
            snapshot.copy(tiktokApps = emptyList()),
            syncSystemLocale = false,
            androidRelease = "14",
            sdk = 34,
        )
        assertTrue(report.contains("未检测到已安装的 TikTok 包"))
        assertTrue(report.contains("未开启（默认）"))
    }
}
