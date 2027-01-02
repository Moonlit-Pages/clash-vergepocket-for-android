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
    fun preferredSelectGroupOverridesAutoAndFallsBackForUnknownOrAutoGroup() {
        val config = TestFixtures.config()
        config.upsertGroup(
            mapOf(
                "name" to "CHOOSE",
                "type" to "select",
                "proxies" to listOf("A", "B"),
            ),
        )
        assertEquals("CHOOSE", TikTokRules.targetGroup(config, "CHOOSE"))
        assertEquals("PROXY", TikTokRules.targetGroup(config, "AUTO"))
        assertEquals("PROXY", TikTokRules.targetGroup(config, "MISSING"))
        assertEquals("PROXY", TikTokRules.targetGroup(config, ""))

        val prepared = TikTokRules.prepareForSubscription(config.toYaml(), "CHOOSE")
        assertEquals("CHOOSE", prepared.target)
        assertTrue(prepared.yaml.contains("DOMAIN-SUFFIX,tiktok.com,CHOOSE"))
        assertTrue(ConfigValidator.validateText(prepared.yaml).report.ok)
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
    fun subscriptionAutoSetupAddsRulesBeforeMatchAndIsIdempotent() {
        val prepared = TikTokRules.prepareForSubscription(TestFixtures.SAMPLE_YAML)
        assertEquals(TikTokRules.DOMAIN_SUFFIXES.size, prepared.added)
        assertEquals("PROXY", prepared.target)
        assertTrue(prepared.yaml.contains("DOMAIN-SUFFIX,tiktok.com,PROXY"))
        assertTrue(ConfigValidator.validateText(prepared.yaml).report.ok)
        val rules = ConfigValidator.validateText(prepared.yaml).config!!.ruleEntries()
        assertTrue(rules.indexOf("DOMAIN-SUFFIX,tiktok.com,PROXY") < rules.indexOfFirst { it.startsWith("MATCH,") })
        val again = TikTokRules.prepareForSubscription(prepared.yaml)
        assertEquals(0, again.added)
        assertEquals(prepared.yaml, again.yaml)
    }

    @Test
    fun subscriptionAutoSetupLeavesExistingProviderTikTokRulesUntouched() {
        val yaml = TestFixtures.SAMPLE_YAML.replace(
            "- MATCH,PROXY",
            "- DOMAIN-SUFFIX,tiktok.com,DIRECT\n  - MATCH,PROXY",
        )
        val prepared = TikTokRules.prepareForSubscription(yaml)
        assertEquals(0, prepared.added)
        assertEquals(yaml, prepared.yaml)
    }

    @Test
    fun subscriptionAutoSetupSkipsConfigsWithoutASelectGroup() {
        val yaml = """
            mixed-port: 7890
            mode: rule
            proxies: []
            proxy-groups:
              - name: AUTO
                type: url-test
                proxies: [DIRECT]
                url: https://www.gstatic.com/generate_204
            rules:
              - MATCH,DIRECT
        """.trimIndent()
        val prepared = TikTokRules.prepareForSubscription(yaml)
        assertEquals(0, prepared.added)
        assertEquals(yaml, prepared.yaml)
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
