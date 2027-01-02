package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.core.ExitProbeResult
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import io.github.moonlitpages.vergepocket.region.model.SimCardInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionConsistencyTest {
    private val profile = TargetCountryProfiles.forCode("US")!!

    private fun app(
        known: Boolean = true,
        locale: String = profile.locale,
        fine: Boolean = true,
        coarse: Boolean = true,
    ) = TiktokAppInfo(
        packageName = "com.ss.android.ugc.trill",
        fineLocationGranted = fine,
        coarseLocationGranted = coarse,
        appLocale = locale,
        appLocaleKnown = known,
    )

    private fun snapshot(
        timezone: String = profile.timezone,
        autoTimezone: Boolean = false,
        systemLocale: String = profile.locale,
        apps: List<TiktokAppInfo> = listOf(app()),
        locationEnabled: Boolean = true,
        mockGpsActive: Boolean? = true,
    ) = LocationConsistencySnapshot(
        systemTimezone = timezone,
        autoTimezone = autoTimezone,
        systemLocale = systemLocale,
        tiktokApps = apps,
        locationEnabled = locationEnabled,
        mockGpsActive = mockGpsActive,
        deviceModel = "Xiaomi 2304FPN6DC",
        deviceFingerprint = "Xiaomi/ishtar/ishtar:17/CP2A/OS4.0.2.0:user/release-keys",
    )

    private fun sims() = listOf(
        SimCardInfo(1, 8, "AT&T", mapOf("国家码" to profile.code, "运营商名称" to "AT&T")),
    )

    @Test
    fun countsAllEightEligibleChecksWhenSystemLocaleSyncEnabled() {
        val report = RegionConsistencyEvaluator.evaluate(
            profile = profile,
            consistency = snapshot(),
            syncSystemLocale = true,
            sims = sims(),
            vpnGroupName = "PROXY",
            vpnExitNode = "🇺🇸美国01",
            exitMatches = true,
            exitProbe = ExitProbeView(
                result = ExitProbeResult("203.0.113.10", profile.code, "美国", "cloudflare"),
            ),
        )
        assertEquals(9, report.checks.size)
        assertEquals(8, report.alignmentTotal)
        assertEquals(8, report.alignedCount)
        val fingerprint = report.checks.first { it.label == "设备指纹" }
        assertFalse(fingerprint.countsTowardAlignment)
        assertFalse(fingerprint.ok)
    }

    @Test
    fun disabledSystemLocaleIsNotCountedAndUnreadableTikTokLocaleIsPending() {
        val report = RegionConsistencyEvaluator.evaluate(
            profile = profile,
            consistency = snapshot(
                timezone = "Asia/Shanghai",
                systemLocale = "zh-CN",
                apps = listOf(app(known = false, locale = "", fine = false, coarse = false)),
                locationEnabled = false,
                mockGpsActive = null,
            ),
            syncSystemLocale = false,
            sims = emptyList(),
            vpnGroupName = "PROXY",
            vpnExitNode = null,
            exitMatches = false,
            exitProbe = ExitProbeView(),
        )
        assertEquals(7, report.alignmentTotal)
        assertEquals(0, report.alignedCount)
        val systemLocale = report.checks.first { it.label == "系统语言/地区" }
        assertFalse(systemLocale.countsTowardAlignment)
        assertEquals("未启用自动切换", systemLocale.status)
        val language = report.checks.first { it.label == "TikTok 语言" }
        assertEquals("无法读取（系统限制）", language.status)
        assertFalse(language.ok)
        assertTrue(language.current.contains("未知（读取受限）"))
        val vpn = report.checks.first { it.label == "VPN 出口" }
        assertEquals("VPN 未连接", vpn.status)
        val exitIp = report.checks.first { it.label == "出口 IP" }
        assertEquals("未检测", exitIp.status)
    }

    @Test
    fun exitProbeBusyAndErrorStatesAreReportedWithoutThrowing() {
        val busy = RegionConsistencyEvaluator.evaluate(
            profile = profile,
            consistency = snapshot(),
            syncSystemLocale = false,
            sims = sims(),
            vpnGroupName = "PROXY",
            vpnExitNode = "🇺🇸美国01",
            exitMatches = true,
            exitProbe = ExitProbeView(busy = true, error = "timeout"),
        ).checks.first { it.label == "出口 IP" }
        assertEquals("检测中", busy.status)
        assertEquals("检测中…", busy.current)

        val failed = RegionConsistencyEvaluator.evaluate(
            profile = profile,
            consistency = snapshot(),
            syncSystemLocale = false,
            sims = sims(),
            vpnGroupName = "PROXY",
            vpnExitNode = "🇺🇸美国01",
            exitMatches = true,
            exitProbe = ExitProbeView(error = "timeout"),
        ).checks.first { it.label == "出口 IP" }
        assertEquals("未检测", failed.status)
        assertEquals("检测失败：timeout", failed.current)
    }
}
