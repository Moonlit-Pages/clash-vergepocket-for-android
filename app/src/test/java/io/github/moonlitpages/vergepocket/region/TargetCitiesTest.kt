package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.region.data.TargetCities
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetCitiesTest {
    private val us = TargetCountryProfiles.forCode("US")!!
    private val jp = TargetCountryProfiles.forCode("JP")!!

    @Test
    fun usCuratedCitiesIncludeNewYorkAndLosAngeles() {
        val cities = TargetCities.forProfile(us)
        assertTrue(cities.size >= 8)
        assertEquals("纽约", cities.first().name)
        assertEquals("America/New_York", cities.first().timezone)
        val la = cities.first { it.id == "US-LAX" }
        assertEquals("洛杉矶", la.name)
        assertEquals("America/Los_Angeles", la.timezone)
        assertEquals(34.0522, la.latitude, 0.0001)
        assertEquals(-118.2437, la.longitude, 0.0001)
    }

    @Test
    fun applyCityChangesOnlyReferenceTimezoneAndCoordinates() {
        val applied = TargetCities.apply(us, "US-LAX")
        assertEquals("洛杉矶", applied.city)
        assertEquals("America/Los_Angeles", applied.timezone)
        assertEquals(34.0522, applied.latitude, 0.0001)
        assertEquals(us.code, applied.code)
        assertEquals(us.name, applied.name)
        assertEquals(us.locale, applied.locale)
        assertEquals(us.defaultCarrier, applied.defaultCarrier)
        assertEquals(us.nodeAliases, applied.nodeAliases)

        val osaka = TargetCities.apply(jp, "JP-OSA")
        assertEquals("大阪", osaka.city)
        assertEquals("Asia/Tokyo", osaka.timezone)
        assertEquals(34.6937, osaka.latitude, 0.0001)
        assertEquals("JP", osaka.code)
    }

    @Test
    fun unknownCountryOrCityFallsBackToProfileCityAndCustomProfilesStayUntouched() {
        val unknown = us.copy(
            code = "ZZ",
            name = "测试国",
            city = "测试城",
            timezone = "UTC",
            latitude = 1.5,
            longitude = 2.5,
        )
        val single = TargetCities.forProfile(unknown)
        assertEquals(1, single.size)
        assertEquals("测试城", single.first().name)
        assertEquals("UTC", single.first().timezone)
        assertEquals("纽约", TargetCities.apply(us, "UNKNOWN").city)

        val customCity = us.copy(city = "自定义城", timezone = "Asia/Tokyo", latitude = 10.0, longitude = 20.0)
        val custom = TargetCities.apply(customCity, "US-LAX", allowPresets = false)
        assertEquals("自定义城", custom.city)
        assertEquals("Asia/Tokyo", custom.timezone)
        assertEquals(10.0, custom.latitude, 0.0001)
        assertTrue(TargetCities.hasCuratedCities("US"))
        assertFalse(TargetCities.hasCuratedCities("ZZ"))
    }

    @Test
    fun customUsProfileKeepsOwnCityAndCanStillPickCuratedCity() {
        val customUs = us.copy(code = "US", city = "自定义城", timezone = "Asia/Tokyo")
        val options = TargetCities.forProfile(customUs, allowPresets = true, includeOwnCity = true)
        assertEquals("OWN-US", options.first().id)
        assertEquals("自定义城", options.first().name)
        assertTrue(options.any { it.id == "US-LAX" })
        assertEquals("OWN-US", TargetCities.selected(customUs, "", includeOwnCity = true).id)
        val la = TargetCities.apply(customUs, "US-LAX", includeOwnCity = true)
        assertEquals("洛杉矶", la.city)
        assertEquals("America/Los_Angeles", la.timezone)
        assertEquals("自定义城", TargetCities.apply(customUs, "missing", includeOwnCity = true).city)
    }
}
