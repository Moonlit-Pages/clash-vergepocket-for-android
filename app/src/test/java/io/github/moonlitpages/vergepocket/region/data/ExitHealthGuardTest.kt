package io.github.moonlitpages.vergepocket.region.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExitHealthGuardTest {
    private val jp = TargetCountryProfiles.forCode("JP")!!
    private val us = TargetCountryProfiles.forCode("US")!!

    private fun groups() = mapOf(
        "PROXY" to ExitGroup(
            name = "PROXY",
            type = "Selector",
            members = listOf("🇯🇵日本01", "🇯🇵日本02", "🇸🇬新加坡01", "Sub"),
            selected = "🇯🇵日本01",
        ),
        "Sub" to ExitGroup(
            name = "Sub",
            type = "Selector",
            members = listOf("🇯🇵大阪01"),
            selected = null,
        ),
    )

    @Test
    fun plannerListsAllMatchingLeavesIncludingNestedSelectGroups() {
        val plans = CountryExitPlanner.plans("PROXY", groups(), jp)
        assertEquals(listOf("🇯🇵日本01", "🇯🇵日本02", "🇯🇵大阪01"), plans.map { it.selectedNode })
        assertEquals(
            listOf(ExitSwitch("Sub", "🇯🇵大阪01"), ExitSwitch("PROXY", "Sub")),
            plans.last().switches,
        )
        assertEquals(3, ExitHealthGuard.candidateLeaves("PROXY", groups(), jp, "🇯🇵日本01").size)
    }

    @Test
    fun healthyMatchingCurrentNodeNeedsNoSwitchOrReject() {
        val decision = ExitHealthGuard.decide(
            "PROXY",
            groups(),
            jp,
            "🇯🇵日本01",
            mapOf("🇯🇵日本01" to 300, "🇯🇵日本02" to 500, "🇯🇵大阪01" to 200),
        )
        assertTrue(decision.currentMatchesCountry)
        assertTrue(decision.currentHealthy)
        assertNull(decision.chosenPlan)
        assertFalse(decision.rejectTikTok)
        assertEquals(300, decision.chosenDelayMs)
    }

    @Test
    fun unhealthyOrForeignNodeSwitchesToLowestLatencyHealthySameCountryNode() {
        val unhealthy = ExitHealthGuard.decide(
            "PROXY",
            groups(),
            jp,
            "🇯🇵日本01",
            mapOf("🇯🇵日本01" to 2_000, "🇯🇵日本02" to 700, "🇯🇵大阪01" to 350),
        )
        assertNotNull(unhealthy.chosenPlan)
        assertEquals("🇯🇵大阪01", unhealthy.chosenPlan?.selectedNode)
        assertFalse(unhealthy.rejectTikTok)

        val foreign = ExitHealthGuard.decide(
            "PROXY",
            groups(),
            jp,
            "🇸🇬新加坡01",
            mapOf("🇯🇵日本01" to 400, "🇯🇵大阪01" to 500),
        )
        assertFalse(foreign.currentMatchesCountry)
        assertEquals("🇯🇵日本01", foreign.chosenPlan?.selectedNode)
        assertFalse(foreign.rejectTikTok)
    }

    @Test
    fun noHealthySameCountryNodeMeansOnlyRejectTikTok() {
        val decision = ExitHealthGuard.decide(
            "PROXY",
            groups(),
            jp,
            "🇯🇵日本01",
            mapOf("🇯🇵日本01" to null, "🇯🇵日本02" to 1_700, "🇯🇵大阪01" to null),
        )
        assertNull(decision.chosenPlan)
        assertTrue(decision.rejectTikTok)
        val usDecision = ExitHealthGuard.decide(
            "PROXY",
            mapOf(
                "PROXY" to ExitGroup("PROXY", "Selector", listOf("🇺🇸美国01", "🇯🇵日本01"), "🇺🇸美国01"),
            ),
            us,
            "🇺🇸美国01",
            mapOf("🇺🇸美国01" to null),
        )
        assertTrue(usDecision.rejectTikTok)
        assertTrue(ExitHealthGuard.candidateLeaves("PROXY", groups(), jp, "🇯🇵日本01", limit = 2).size == 2)
    }

    @Test
    fun resolvesNestedSelectedLeafAndHandlesCycles() {
        val nested = mapOf(
            "PROXY" to ExitGroup("PROXY", "Selector", listOf("Sub"), "Sub"),
            "Sub" to ExitGroup("Sub", "Selector", listOf("🇯🇵日本02"), "🇯🇵日本02"),
        )
        assertEquals("🇯🇵日本02", ExitHealthGuard.resolveLeaf(nested, "PROXY"))
        val cycle = mapOf(
            "A" to ExitGroup("A", "Selector", listOf("B"), "B"),
            "B" to ExitGroup("B", "Selector", listOf("A"), "A"),
        )
        assertEquals("A", ExitHealthGuard.resolveLeaf(cycle, "A"))
    }
}
