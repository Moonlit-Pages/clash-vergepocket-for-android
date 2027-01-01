package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigMergerTest {
    private fun newProxy(name: String) = mapOf<String, Any?>(
        "name" to name,
        "type" to "trojan",
        "server" to "$name.example.com",
        "port" to 443,
        "password" to "unit-test-password-$name",
    )

    @Test
    fun mergeUpsertsByNamePreservesManualEntriesAndInsertsRuleBeforeMatch() {
        val current = TestFixtures.config()
        val proposal = TestFixtures.config()
        proposal.upsertProxy(
            mapOf(
                "name" to "B",
                "type" to "vmess",
                "server" to "b2.example.com",
                "port" to 8443,
                "uuid" to "22222222-2222-2222-2222-222222222222",
                "alterId" to 0,
                "cipher" to "auto",
            ),
        )
        proposal.upsertProxy(newProxy("C"))
        proposal.addRule("DOMAIN,new.example,PROXY")
        proposal.setValue("mixed-port", 7891)

        val plan = ConfigMerger.plan(current, proposal, ApplyMode.MERGE)
        val result = plan.config
        assertTrue(ConfigValidator.validate(result).errors.toString(), ConfigValidator.validate(result).ok)
        assertEquals(listOf("A", "B", "C"), result.proxyEntries().map { it["name"] })
        assertEquals("b2.example.com", result.proxyEntries().first { it["name"] == "B" }["server"])
        assertEquals("A", result.proxyEntries().first()["name"])
        assertEquals("unit-test-password-a", result.proxyEntries().first()["password"])
        val mergedRules = result.ruleEntries()
        assertEquals(
            listOf(
                "DOMAIN-SUFFIX,example.com,PROXY",
                "GEOIP,CN,DIRECT",
                "DOMAIN,new.example,PROXY",
                "MATCH,PROXY",
            ),
            mergedRules,
        )
        assertEquals("MATCH,PROXY", mergedRules.last())
        assertEquals(7891, result.int("mixed-port"))
        // The input documents are never mutated by planning.
        assertEquals("b.example.com", current.proxyEntries().first { it["name"] == "B" }["server"])
        assertFalse(current.root.containsKey("rule-providers"))

        assertEquals(listOf("C"), plan.summary.addedProxies)
        assertEquals(listOf("B"), plan.summary.updatedProxies)
        assertTrue(plan.summary.removedProxies.isEmpty())
        assertEquals(listOf("DOMAIN,new.example,PROXY"), plan.summary.addedRules)
        assertEquals(listOf("mixed-port"), plan.summary.changedTopLevel)
        assertFalse(plan.summary.isEmpty)
    }

    @Test
    fun mergeKeepsOmittedItemsAndDoesNotDuplicateExistingRules() {
        val current = TestFixtures.config()
        val proposal = TestFixtures.config()
        proposal.removeProxy("B")
        proposal.upsertGroup(
            proposal.groupEntries().first { it["name"] == "PROXY" }.toMutableMap().apply {
                this["proxies"] = listOf("A", "DIRECT")
            },
        )
        val plan = ConfigMerger.plan(current, proposal, ApplyMode.MERGE)
        assertTrue(plan.config.proxyEntries().any { it["name"] == "B" })
        assertEquals(TestFixtures.config().ruleEntries(), plan.config.ruleEntries())
        assertEquals(listOf("PROXY"), plan.summary.updatedGroups)
        assertTrue(plan.summary.removedProxies.isEmpty())
    }

    @Test
    fun replaceRemovesOmittedItemsAndIsValidatedByCaller() {
        val current = TestFixtures.config()
        val proposal = TestFixtures.config()
        proposal.removeProxy("A")
        val groupIndex = proposal.groupEntries().indexOfFirst { it["name"] == "PROXY" }
        proposal.groupEntries()[groupIndex].let { group ->
            (group as MutableMap<String, Any?>)["proxies"] = listOf("B", "DIRECT")
        }
        val autoIndex = proposal.groupEntries().indexOfFirst { it["name"] == "AUTO" }
        (proposal.groupEntries()[autoIndex] as MutableMap<String, Any?>)["proxies"] = listOf("B")

        val plan = ConfigMerger.plan(current, proposal, ApplyMode.REPLACE)
        assertEquals(listOf("A"), plan.summary.removedProxies)
        assertTrue(plan.config.proxyEntries().none { it["name"] == "A" })
        assertTrue(plan.summary.updatedGroups.containsAll(listOf("PROXY", "AUTO")))
        assertTrue(ConfigValidator.validate(plan.config).errors.toString(), ConfigValidator.validate(plan.config).ok)
        assertEquals(proposal.toYaml(), plan.config.toYaml())
    }

    @Test
    fun identicalMergeHasEmptySummary() {
        val current = TestFixtures.config()
        val plan = ConfigMerger.plan(current, current.copy(), ApplyMode.MERGE)
        assertTrue(plan.summary.toString(), plan.summary.isEmpty)
    }

    @Test
    fun mergingUnchangedProposalIntoManuallyEditedConfigPreservesManualChanges() {
        val proposal = TestFixtures.config()
        val current = TestFixtures.config()
        current.setValue("mixed-port", 8899)
        current.addRule("DOMAIN,manual.example,DIRECT")
        proposal.addRule("DOMAIN,ai.example,PROXY")
        val plan = ConfigMerger.plan(current, proposal, ApplyMode.MERGE)
        // The proposal was generated from the old config; merge still keeps the
        // manual rule and port because it only upserts named nodes/groups, adds
        // new rules, and applies top-level keys from the proposal.
        assertTrue(plan.config.ruleEntries().contains("DOMAIN,manual.example,DIRECT"))
        assertTrue(plan.config.ruleEntries().contains("DOMAIN,ai.example,PROXY"))
        // A stale draft is blocked before this point in the real UI flow; top-level
        // fields intentionally follow the draft in merge mode.
        assertEquals(7890, plan.config.int("mixed-port"))
    }

    @Test
    fun replaceSummaryCountsRuleChanges() {
        val current = TestFixtures.config()
        val proposal = TestFixtures.config()
        proposal.removeRule(0)
        proposal.addRule("IP-CIDR,10.0.0.0/8,DIRECT,no-resolve")
        val plan = ConfigMerger.plan(current, proposal, ApplyMode.REPLACE)
        assertEquals(listOf("IP-CIDR,10.0.0.0/8,DIRECT,no-resolve"), plan.summary.addedRules)
        assertEquals(listOf("DOMAIN-SUFFIX,example.com,PROXY"), plan.summary.removedRules)
        assertNotNull(plan.config)
    }
}
