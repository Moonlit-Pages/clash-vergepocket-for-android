package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionTargetResolverTest {
    @Test
    fun builtInCountryAndCityResolveToTheSelectedReferenceCity() {
        val la = RegionTargetResolver.resolve("US", "", "US-LAX")!!
        assertEquals("US", la.code)
        assertEquals("洛杉矶", la.city)
        assertEquals("America/Los_Angeles", la.timezone)
        assertEquals(34.0522, la.latitude, 0.0001)
        assertEquals(-118.2437, la.longitude, 0.0001)

        val osaka = RegionTargetResolver.resolve("jp", "", "JP-OSA")!!
        assertEquals("JP", osaka.code)
        assertEquals("大阪", osaka.city)
        assertEquals("Asia/Tokyo", osaka.timezone)
    }

    @Test
    fun builtInCountryWithoutCityKeepsItsDefaultCity() {
        val defaultUs = RegionTargetResolver.resolve("US", "", "")!!
        assertEquals("纽约", defaultUs.city)
        assertEquals("America/New_York", defaultUs.timezone)

        val unknownCity = RegionTargetResolver.resolve("US", "", "NOT-A-CITY")!!
        assertEquals(defaultUs.city, unknownCity.city)
        assertEquals(defaultUs.timezone, unknownCity.timezone)
    }

    @Test
    fun customProfileKeepsItsIdentityAndCanUsePresetCities() {
        val base = TargetCountryProfiles.forCode("US")!!.copy(
            name = "自定义美国",
            city = "自定义城",
            timezone = "America/Chicago",
            latitude = 41.0,
            longitude = -87.0,
        )
        val custom = TargetCountryProfiles.encode(base)

        val own = RegionTargetResolver.resolve(TargetCountryProfiles.CUSTOM_KEY, custom, "")!!
        assertEquals("自定义美国", own.name)
        assertEquals("自定义城", own.city)
        assertEquals("America/Chicago", own.timezone)

        val la = RegionTargetResolver.resolve(TargetCountryProfiles.CUSTOM_KEY, custom, "US-LAX")!!
        assertEquals(base.code, la.code)
        assertEquals("自定义美国", la.name)
        assertEquals("洛杉矶", la.city)
        assertEquals("America/Los_Angeles", la.timezone)
        assertEquals(base.locale, la.locale)
    }

    @Test
    fun unknownCountryOrInvalidCustomProfileSelectsNothing() {
        assertNull(RegionTargetResolver.resolve("ZZ", "", ""))
        assertNull(RegionTargetResolver.resolve(TargetCountryProfiles.CUSTOM_KEY, "", ""))
        assertNull(RegionTargetResolver.resolve(TargetCountryProfiles.CUSTOM_KEY, "{bad", ""))
    }

    @Test
    fun countryCodeUsesTheBuiltInCodeOrTheCustomProfilesOwnCode() {
        assertEquals("US", RegionTargetResolver.countryCode("us", ""))
        val custom = TargetCountryProfiles.encode(
            TargetCountryProfiles.forCode("JP")!!.copy(name = "自定义日本"),
        )
        assertEquals("JP", RegionTargetResolver.countryCode(TargetCountryProfiles.CUSTOM_KEY, custom))
        assertTrue(RegionTargetResolver.countryCode(TargetCountryProfiles.CUSTOM_KEY, "").isEmpty())
    }
}
