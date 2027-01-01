package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.region.data.CountryNodeMatcher
import io.github.moonlitpages.vergepocket.region.data.CountryExitPlanner
import io.github.moonlitpages.vergepocket.region.data.CountryPresets
import io.github.moonlitpages.vergepocket.region.data.ExitGroup
import io.github.moonlitpages.vergepocket.region.data.ExitSwitch
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class TargetCountryProfilesTest {
    @Test
    fun everyCountryPresetHasAValidProfile() {
        for (country in CountryPresets.countries) {
            val profile = TargetCountryProfiles.forCode(country.code)
            assertNotNull("missing profile for ${country.code}", profile)
            profile!!
            assertEquals(country.code, profile.code)
            assertEquals(country.name, profile.name)
            ZoneId.of(profile.timezone) // throws for an invalid IANA id
            assertTrue(profile.city.isNotBlank())
            assertTrue(profile.locale.isNotBlank())
            assertTrue(Locale.forLanguageTag(profile.locale).language.isNotBlank())
            assertTrue(profile.latitude in -90.0..90.0)
            assertTrue(profile.longitude in -180.0..180.0)
        }
    }

    @Test
    fun commonTargetCountriesUseDeterministicTargets() {
        val us = TargetCountryProfiles.forCode("us")!!
        assertEquals("America/New_York", us.timezone)
        assertEquals("en-US", us.locale)
        assertEquals("AT&T", us.defaultCarrier)
        assertEquals(40.7128, us.latitude, 0.0001)

        val hk = TargetCountryProfiles.forCode("HK")!!
        assertEquals("Asia/Hong_Kong", hk.timezone)
        assertEquals("zh-HK", hk.locale)
        assertEquals("CMHK", hk.defaultCarrier)

        val jp = TargetCountryProfiles.forCode("JP")!!
        assertEquals("Asia/Tokyo", jp.timezone)
        assertEquals("ja-JP", jp.locale)
    }

    @Test
    fun countryWithoutCarrierPresetOnlyOverridesTheCountryCode() {
        assertNull(TargetCountryProfiles.forCode("NZ")!!.defaultCarrier)
    }

    @Test
    fun flagsAndNamesMatchTheirOwnCountry() {
        val hk = "🇭🇰香港01 官网:conyss.uk"
        assertTrue(CountryNodeMatcher.matches(hk, "HK"))
        assertTrue(CountryNodeMatcher.matches("Hong Kong 01", "HK"))
        assertTrue(CountryNodeMatcher.matches("🇺🇸 US-01", "US"))
        assertTrue(CountryNodeMatcher.matches("美国 · 洛杉矶", "US"))
        assertTrue(CountryNodeMatcher.matches("东京 IPLC", "JP"))
        assertTrue(CountryNodeMatcher.matches("JP01", "JP"))
        assertEquals("🇺🇸", TargetCountryProfiles.flagOf("us"))
    }

    @Test
    fun shortAsciiAliasesNeedWordBoundaries() {
        assertTrue(CountryNodeMatcher.matches("US01", "US"))
        assertTrue(CountryNodeMatcher.matches("US", "US"))
        assertFalse(CountryNodeMatcher.matches("Russia Moscow", "US"))
        assertFalse(CountryNodeMatcher.matches("Belarus", "US"))
        assertTrue(CountryNodeMatcher.matches("Russia Moscow", "RU"))
    }

    @Test
    fun candidatesReturnOnlyMatchingNodes() {
        val nodes = listOf("🇭🇰香港01", "🇺🇸 US-01", "🇯🇵 东京", "DIRECT")
        assertEquals(listOf("🇭🇰香港01"), CountryNodeMatcher.candidates(nodes, "HK"))
        assertEquals(listOf("🇺🇸 US-01"), CountryNodeMatcher.candidates(nodes, "US"))
    }

    @Test
    fun plannerSwitchesDirectLeafInSelectGroup() {
        val groups = mapOf(
            "PROXY" to ExitGroup("PROXY", "Selector", listOf("🇭🇰香港01", "🇺🇸 US-01", "DIRECT"), "🇭🇰香港01"),
            "🇭🇰香港01" to ExitGroup("🇭🇰香港01", "Shadowsocks", emptyList(), null),
            "🇺🇸 US-01" to ExitGroup("🇺🇸 US-01", "Vmess", emptyList(), null),
        )
        val plan = CountryExitPlanner.plan("PROXY", groups, "US")!!
        assertEquals("🇺🇸 US-01", plan.selectedNode)
        assertEquals(listOf(ExitSwitch("PROXY", "🇺🇸 US-01")), plan.switches)
    }

    @Test
    fun plannerUsesNestedSelectGroupWhenTheRootHasNoDirectLeaf() {
        val groups = mapOf(
            "PROXY" to ExitGroup("PROXY", "Selector", listOf("AUTO", "US-GROUP"), "AUTO"),
            "AUTO" to ExitGroup("AUTO", "URLTest", listOf("🇺🇸 US-01", "🇯🇵 东京"), "🇯🇵 东京"),
            "US-GROUP" to ExitGroup("US-GROUP", "Selector", listOf("🇺🇸 US-01", "🇺🇸 US-02"), "🇺🇸 US-02"),
        )
        val plan = CountryExitPlanner.plan("PROXY", groups, "US")!!
        assertEquals("🇺🇸 US-01", plan.selectedNode)
        assertEquals(
            listOf(ExitSwitch("US-GROUP", "🇺🇸 US-01"), ExitSwitch("PROXY", "US-GROUP")),
            plan.switches,
        )
    }

    @Test
    fun plannerPrefersTheCurrentlySelectedSubgroup() {
        val groups = mapOf(
            "PROXY" to ExitGroup("PROXY", "Selector", listOf("US-A", "US-B"), "US-B"),
            "US-A" to ExitGroup("US-A", "Selector", listOf("🇺🇸 US-01"), null),
            "US-B" to ExitGroup("US-B", "Selector", listOf("🇺🇸 US-02"), null),
        )
        val plan = CountryExitPlanner.plan("PROXY", groups, "US")!!
        assertEquals("🇺🇸 US-02", plan.selectedNode)
        assertEquals(ExitSwitch("PROXY", "US-B"), plan.switches.last())
    }

    @Test
    fun plannerRequiresASelectGroupAndAMatchingNode() {
        val auto = mapOf(
            "PROXY" to ExitGroup("PROXY", "URLTest", listOf("🇺🇸 US-01"), null),
            "🇺🇸 US-01" to ExitGroup("🇺🇸 US-01", "Vmess", emptyList(), null),
        )
        assertNull(CountryExitPlanner.plan("PROXY", auto, "US"))
        assertNull(CountryExitPlanner.plan("PROXY", auto, "JP"))
        assertNull(CountryExitPlanner.plan("MISSING", auto, "US"))
    }
}
