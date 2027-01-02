package io.github.moonlitpages.vergepocket.region

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OemCompatibilityTest {
    @Test
    fun detectsKnownOemFamiliesAndFallsBackToOther() {
        assertEquals(OemFamily.XIAOMI, OemCompatibility.familyOf("Xiaomi", "Xiaomi"))
        assertEquals(OemFamily.XIAOMI, OemCompatibility.familyOf("Redmi"))
        assertEquals(OemFamily.XIAOMI, OemCompatibility.familyOf("POCO"))
        assertEquals(OemFamily.BBK, OemCompatibility.familyOf("OPPO"))
        assertEquals(OemFamily.BBK, OemCompatibility.familyOf("OnePlus"))
        assertEquals(OemFamily.BBK, OemCompatibility.familyOf("realme"))
        assertEquals(OemFamily.SAMSUNG, OemCompatibility.familyOf("samsung"))
        assertEquals(OemFamily.GOOGLE, OemCompatibility.familyOf("Google", "google"))
        assertEquals(OemFamily.HUAWEI, OemCompatibility.familyOf("HONOR"))
        assertEquals(OemFamily.VIVO, OemCompatibility.familyOf("vivo", "iQOO"))
        assertEquals(OemFamily.OTHER, OemCompatibility.familyOf("Acme", "Acme"))
    }

    @Test
    fun xiaomiProfileProvidesVerifiedScopeAndCarrierAdvice() {
        val info = OemCompatibility.info("Xiaomi", "Xiaomi", 37)
        assertEquals("xiaomi", info.familyId)
        assertTrue(info.familyName.contains("HyperOS"))
        assertEquals(listOf("scope", "pairing", "carrier", "background"), info.advices.map { it.id })
        assertEquals(4, info.advices.size)
        val scope = info.advices.first { it.id == "scope" }
        assertTrue(scope.detail.contains("Xiaomi 13 Ultra"))
        val carrier = info.advices.first { it.id == "carrier" }
        assertTrue(carrier.detail.contains("HyperOS"))
        assertTrue(carrier.detail.contains("SIM1"))
    }

    @Test
    fun olderAndroidNeedsComputerAndUnknownFamilyGetsGenericGuidance() {
        val old = OemCompatibility.info("OPPO", "OnePlus", 29)
        assertEquals("bbk", old.familyId)
        assertTrue(old.advices.first { it.id == "pairing" }.detail.contains("Android 11 以下"))
        assertTrue(old.advices.first { it.id == "carrier" }.detail.contains("ColorOS"))
        assertTrue(old.advices.first { it.id == "background" }.detail.contains("省电"))

        val other = OemCompatibility.info("Acme", "Acme", 34)
        assertEquals("other", other.familyId)
        assertTrue(other.advices.first { it.id == "carrier" }.detail.contains("通用流程"))
        assertTrue(other.advices.first { it.id == "background" }.detail.contains("通知"))

        val samsung = OemCompatibility.info("samsung", "samsung", 36)
        assertEquals("samsung", samsung.familyId)
        assertTrue(samsung.advices.first { it.id == "background" }.detail.contains("休眠"))
    }
}
