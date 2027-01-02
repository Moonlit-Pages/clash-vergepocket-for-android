package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionSyncMessagesTest {
    private val us = TargetCountryProfiles.forCode("US")!!

    @Test
    fun targetHeaderIncludesCountryTimezoneAndLocale() {
        assertEquals("目标：US · 美国（America/New_York · en-US）", RegionSyncMessages.targetHeader(us))
    }

    @Test
    fun serviceAndRestoreErrorsAreExplicit() {
        assertTrue(RegionSyncMessages.targetServiceNotRunning().contains("特权服务未运行"))
        assertTrue(RegionSyncMessages.targetServiceNotRunning().contains("应用目标国家"))
        assertTrue(RegionSyncMessages.targetBridgeUnavailable("binder died").contains("binder died"))
        assertTrue(RegionSyncMessages.targetOperationBusy().contains("正在进行"))
        assertTrue(RegionSyncMessages.restoreNoSaved().contains("没有已保存"))
        assertTrue(RegionSyncMessages.restoreServiceNotRunning().contains("恢复原系统语言"))
        assertTrue(RegionSyncMessages.restoreBridgeUnavailable("binder died").contains("binder died"))
        assertEquals(
            "已恢复原系统语言/地区 → zh-Hans-CN（自动切换开关保持不变）",
            RegionSyncMessages.restoreSuccess("zh-Hans-CN"),
        )
        assertEquals(
            "恢复原系统语言/地区失败：denied",
            RegionSyncMessages.restoreFailure("denied"),
        )
    }

    @Test
    fun simsMessagesCarryTheSelectedSimsCountryAndCarrier() {
        assertTrue(RegionSyncMessages.simsEmpty().contains("未检测到活动 SIM"))
        assertEquals("SIM SIM0/SIM1 → US · AT&T", RegionSyncMessages.simsApplied("SIM0/SIM1", "US", RegionSyncMessages.simsCarrierNote(us)))
        assertEquals(" · AT&T", RegionSyncMessages.simsCarrierNote(us))
        assertEquals(
            "（该国家无预设运营商名，仅覆盖国家码）",
            RegionSyncMessages.simsCarrierNote(us.copy(defaultCarrier = null)),
        )
        assertEquals(
            "SIM 覆盖失败：denied；可在步骤 2 手动保存目标国家码与运营商名。",
            RegionSyncMessages.simsFailed("denied"),
        )
    }

    @Test
    fun fingerprintLineKeepsANativeBuildAndMentionsTheTargetLocale() {
        val text = RegionSyncMessages.fingerprintLine(us)
        assertTrue(text.contains("硬件/ROM Build 指纹保持真机原值"))
        assertTrue(text.contains("en-US"))
    }
}
