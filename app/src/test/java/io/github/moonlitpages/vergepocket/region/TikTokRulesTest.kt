package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.core.ClashConfig
import io.github.moonlitpages.vergepocket.core.ConfigValidator
import io.github.moonlitpages.vergepocket.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokRulesTest {
    @Test
    fun prefersProxyGroupThenSelectGroup() {
        assertEquals("PROXY", TikTokRules.targetGroup(TestFixtures.config()))

        val custom = ClashConfig.parse(
            """
                proxies: []
                proxy-groups:
                  - name: AUTO
                    type: url-test
                    proxies: [DIRECT]
                    url: https://www.gstatic.com/generate_204
                  - name: CHOOSE
                    type: select
                    proxies: [DIRECT]
                rules:
                  - MATCH,CHOOSE
            """.trimIndent(),
        )
        assertEquals("CHOOSE", TikTokRules.targetGroup(custom))
    }

    @Test
    fun insertsRulesBeforeFirstMatchAndKeepsExistingRules() {
        val config = TestFixtures.config()
        val originalRules = config.ruleEntries()
        val added = TikTokRules.addTo(config, "PROXY")
        assertEquals(TikTokRules.DOMAIN_SUFFIXES.size, added)
        val rules = config.ruleEntries()
        assertEquals(originalRules.size + added, rules.size)
        assertEquals(originalRules.last(), rules.last())
        assertEquals("MATCH,PROXY", rules.last())
        val firstMatchIndex = rules.indexOfFirst { it.startsWith("MATCH,") }
        val tiktokIndex = rules.indexOfFirst { it.contains("tiktok.com") }
        assertTrue(tiktokIndex in 0 until firstMatchIndex)
        assertTrue(rules.contains("DOMAIN-SUFFIX,tiktok.com,PROXY"))
        assertTrue(rules.contains("DOMAIN-SUFFIX,ttwstatic.com,PROXY"))
        assertTrue(ConfigValidator.validate(config).errors.toString(), ConfigValidator.validate(config).ok)
        assertEquals(originalRules.dropLast(1), rules.filter { it in originalRules && it != "MATCH,PROXY" })
        assertTrue(TikTokRules.alreadyRouted(config))
    }

    @Test
    fun secondInsertIsIdempotent() {
        val config = TestFixtures.config()
        TikTokRules.addTo(config, "PROXY")
        val snapshot = config.ruleEntries()
        assertEquals(0, TikTokRules.addTo(config, "PROXY"))
        assertEquals(snapshot, config.ruleEntries())
    }

    @Test
    fun appendsWhenThereIsNoMatchRule() {
        val config = TestFixtures.config()
        val rules = config.mutableSection("rules")
        rules.removeAll { it is String && it.startsWith("MATCH,") }
        val added = TikTokRules.addTo(config, "PROXY")
        assertTrue(added > 0)
        assertEquals("DOMAIN-SUFFIX,${TikTokRules.DOMAIN_SUFFIXES.last()},PROXY", config.ruleEntries().last())
        assertTrue(ConfigValidator.validate(config).ok)
    }

    @Test
    fun alreadyRoutedDetectsExistingThirdPartyTikTokRule() {
        val config = TestFixtures.config()
        assertFalse(TikTokRules.alreadyRouted(config))
        config.addRule("DOMAIN-SUFFIX,tiktok.com,DIRECT")
        assertTrue(TikTokRules.alreadyRouted(config))
    }

    @Test
    fun labelsCoverTheManagementStatesUsedByTheUi() {
        assertEquals("正在配对", operationLabel("pairing"))
        assertEquals("运行中", operationLabel("running"))
        assertTrue(privilegedErrorLabel("connection_timeout")!!.contains("超时"))
        assertTrue(adbAccessLabel("pairing_required").contains("配对"))
        assertEquals(null, privilegedErrorLabel(null))
    }
}
