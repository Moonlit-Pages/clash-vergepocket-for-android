package io.github.moonlitpages.vergepocket.core

import io.github.moonlitpages.vergepocket.region.TikTokRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeTikTokRejectTest {
    @Test
    fun rejectTikTokDomainsArePrependedOnlyInRuntimeCopy() {
        val original = TestFixtures.config()
        val originalRules = original.ruleEntries()
        val runtime = RuntimeConfigBuilder.forVpn(
            original,
            "rule",
            rejectTikTokDomains = TikTokRules.DOMAIN_SUFFIXES,
        )
        val rules = runtime.ruleEntries()
        val expected = TikTokRules.DOMAIN_SUFFIXES.map { "DOMAIN-SUFFIX,$it,REJECT" }
        assertEquals(expected, rules.take(expected.size))
        assertEquals("IP-CIDR6,::/0,REJECT,no-resolve", rules[expected.size])
        assertEquals(originalRules, original.ruleEntries())
        assertFalse(originalRules.any { it.startsWith("DOMAIN-SUFFIX,tiktok.com,REJECT") })
    }

    @Test
    fun noExtraRejectRulesWhenGuardIsInactive() {
        val original = TestFixtures.config()
        val runtime = RuntimeConfigBuilder.forVpn(original, "rule")
        val rules = runtime.ruleEntries()
        assertEquals("IP-CIDR6,::/0,REJECT,no-resolve", rules.first())
        assertTrue(rules.none { it.startsWith("DOMAIN-SUFFIX,tiktok.com,REJECT") })
    }
}
