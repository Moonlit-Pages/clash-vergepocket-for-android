package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigEditingTest {
    private fun ss(name: String) = mapOf<String, Any?>(
        "name" to name,
        "type" to "ss",
        "server" to "$name.example.com",
        "port" to 443,
        "cipher" to "aes-256-gcm",
        "password" to "unit-test-password-$name",
    )

    @Test
    fun addEditAndDeleteProxyThroughStructuredOperations() {
        val config = TestFixtures.config()
        config.upsertProxy(ss("C"))
        assertTrue(ConfigValidator.validate(config).errors.toString(), ConfigValidator.validate(config).ok)
        assertEquals(listOf("A", "B", "C"), config.proxyEntries().map { it["name"] })

        config.upsertProxy(ss("C").toMutableMap().apply { this["server"] = "c2.example.com" }, originalName = "C")
        assertEquals("c2.example.com", config.proxyEntries().first { it["name"] == "C" }["server"])

        config.upsertProxy(ss("C2"), originalName = "C")
        val names = config.proxyEntries().map { it["name"] }
        assertFalse("C" in names)
        assertEquals("C2", names.last())

        // Still referenced by no group, so deletion is allowed after the rename.
        config.removeProxy("C2")
        assertFalse(config.proxyEntries().any { it["name"] == "C2" })
    }

    @Test
    fun deletingAReferencedProxyIsCaughtByValidation() {
        val config = TestFixtures.config()
        config.removeProxy("A")
        val report = ConfigValidator.validate(config)
        assertFalse(report.ok)
        assertTrue(report.errors.any { it.message.contains("成员不存在") || it.message.contains("A") })
    }

    @Test
    fun groupAndRuleCrudKeepsReferencesValid() {
        val config = TestFixtures.config()
        config.upsertProxy(ss("C"))
        config.upsertGroup(mapOf("name" to "EDGE", "type" to "select", "proxies" to listOf("C", "DIRECT")))
        assertTrue(ConfigValidator.validate(config).errors.toString(), ConfigValidator.validate(config).ok)

        config.addRule("DOMAIN,new.example,EDGE")
        assertEquals("DOMAIN,new.example,EDGE", config.ruleEntries().last())
        val index = config.ruleEntries().lastIndex
        config.updateRule(index, "DOMAIN,changed.example,EDGE")
        assertEquals("DOMAIN,changed.example,EDGE", config.ruleEntries()[index])

        config.addRule("DOMAIN,move.example,PROXY")
        val moveIndex = config.ruleEntries().lastIndex
        config.moveRule(moveIndex, -1)
        assertEquals("DOMAIN,move.example,PROXY", config.ruleEntries()[moveIndex - 1])
        config.removeRule(moveIndex - 1)
        assertFalse(config.ruleEntries().contains("DOMAIN,move.example,PROXY"))

        config.removeGroup("EDGE")
        assertFalse(config.groupEntries().any { it["name"] == "EDGE" })
        // The unchanged rule still references EDGE, which is now a hard error.
        assertFalse(ConfigValidator.validate(config).ok)
    }

    @Test
    fun unknownKeysSurviveRoundTrip() {
        val config = TestFixtures.config()
        config.setValue("custom-top-level", mapOf("keep" to listOf(1, 2, 3), "flag" to true))
        val roundTrip = ClashConfig.parse(config.toYaml())
        assertEquals(mapOf("keep" to listOf(1, 2, 3), "flag" to true), roundTrip.root["custom-top-level"])
    }

    @Test
    fun runtimeVpnCopyHardensAndCompletesConfigWithoutTouchingSavedYaml() {
        val original = TestFixtures.config()
        original.setValue("tun", mapOf("enable" to true, "stack" to "system"))
        original.setValue("external-controller", "0.0.0.0:9090")
        original.setValue("secret", "unit-test-secret")
        original.setValue("allow-lan", true)
        val runtime = RuntimeConfigBuilder.forVpn(original, "global")
        val runtimeYaml = runtime.toYaml()

        assertNotNull(original.root["tun"])
        assertEquals("0.0.0.0:9090", original.string("external-controller"))
        assertEquals("rule", original.string("mode"))

        assertFalse(runtime.root.containsKey("tun"))
        assertFalse(runtime.root.containsKey("external-controller"))
        assertFalse(runtime.root.containsKey("secret"))
        assertEquals("global", runtime.string("mode"))
        assertEquals(false, runtime.bool("ipv6"))
        val dns = runtime.root["dns"] as Map<*, *>
        assertEquals(true, dns["enable"])
        assertTrue((dns["nameserver"] as List<*>).isNotEmpty())
        assertEquals("IP-CIDR6,::/0,REJECT,no-resolve", runtime.ruleEntries().first())
        assertFalse(original.ruleEntries().contains("IP-CIDR6,::/0,REJECT,no-resolve"))
        assertFalse(runtimeYaml.contains("external-controller"))
        assertTrue(ConfigValidator.validate(runtime).errors.toString(), ConfigValidator.validate(runtime).ok)
    }

    @Test
    fun dnsLeakGuardRoutesDohViaTargetGroupAndKeepsSavedConfig() {
        val original = TestFixtures.config()
        original.setValue(
            "dns",
            linkedMapOf(
                "enable" to true,
                "nameserver" to listOf("223.5.5.5"),
                "fallback" to listOf("8.8.8.8"),
                "nameserver-policy" to mapOf("geosite:cn" to listOf("223.5.5.5")),
                "direct-nameserver" to listOf("119.29.29.29"),
                "default-nameserver" to listOf("223.5.5.5"),
            ),
        )
        val runtime = RuntimeConfigBuilder.forVpn(original, "rule", dnsLeakGuard = true)
        val dns = runtime.root["dns"] as Map<*, *>
        assertEquals(listOf("https://1.1.1.1/dns-query", "https://1.0.0.1/dns-query"), dns["nameserver"])
        assertEquals(true, dns["respect-rules"])
        assertEquals(listOf("223.5.5.5"), dns["proxy-server-nameserver"])
        assertFalse(dns.containsKey("fallback"))
        assertFalse(dns.containsKey("nameserver-policy"))
        assertFalse(dns.containsKey("direct-nameserver"))

        val rules = runtime.ruleEntries()
        assertEquals("IP-CIDR6,::/0,REJECT,no-resolve", rules[0])
        assertTrue(rules.contains("IP-CIDR,1.1.1.1/32,PROXY,no-resolve"))
        assertTrue(rules.contains("IP-CIDR,1.0.0.1/32,PROXY,no-resolve"))
        assertTrue(ConfigValidator.validate(runtime).errors.toString(), ConfigValidator.validate(runtime).ok)

        val savedDns = original.root["dns"] as Map<*, *>
        assertEquals(listOf("223.5.5.5"), savedDns["nameserver"])
        assertTrue(savedDns.containsKey("fallback"))
        assertTrue(savedDns.containsKey("nameserver-policy"))
        assertFalse(original.ruleEntries().contains("IP-CIDR6,::/0,REJECT,no-resolve"))
    }
}
