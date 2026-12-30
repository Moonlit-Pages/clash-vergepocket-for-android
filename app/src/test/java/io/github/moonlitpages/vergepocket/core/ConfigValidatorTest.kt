package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigValidatorTest {
    @Test
    fun validSamplePassesWithoutIssues() {
        val outcome = ConfigValidator.validateText(TestFixtures.SAMPLE_YAML)
        assertNotNull(outcome.config)
        assertTrue(outcome.report.errors.toString(), outcome.report.ok)
        assertTrue(outcome.report.warnings.toString(), outcome.report.warnings.isEmpty())
    }

    @Test
    fun malformedYamlReportsSyntaxErrorWithLocation() {
        val outcome = ConfigValidator.validateText("mixed-port: '7890\nproxies: []\n")
        assertNull(outcome.config)
        // Unterminated quoted scalars are reported by the parser with a location.
        assertTrue(outcome.report.errors.isNotEmpty())
        assertTrue(outcome.report.errors.first().message.contains("YAML"))
        assertTrue(outcome.report.errors.first().message.contains("行"))
    }

    @Test
    fun topLevelListIsRejected() {
        val outcome = ConfigValidator.validateText("- not\n- a\n- mapping\n")
        assertFalse(outcome.report.ok)
        assertEquals(null, outcome.config)
        assertTrue(outcome.report.errors.first().message.contains("顶层"))
    }

    @Test
    fun missingRequiredProxyFieldsAreErrors() {
        val broken = TestFixtures.SAMPLE_YAML
            .replace("    server: a.example.com\n", "")
            .replace("    password: unit-test-password-a\n", "")
        val report = ConfigValidator.validateText(broken).report
        assertFalse(report.ok)
        val paths = report.errors.map { it.path }
        assertTrue(paths.toString(), "proxies[0].server" in paths)
        assertTrue(paths.toString(), "proxies[0].password" in paths)
    }

    @Test
    fun duplicateProxyNameIsRejected() {
        val broken = TestFixtures.SAMPLE_YAML.replace("name: B", "name: A")
        val report = ConfigValidator.validateText(broken).report
        assertFalse(report.ok)
        assertTrue(report.errors.any { it.message.contains("重复") })
    }

    @Test
    fun unknownGroupMemberIsRejected() {
        val broken = TestFixtures.SAMPLE_YAML.replace("    - DIRECT", "    - MISSING_POLICY")
        val report = ConfigValidator.validateText(broken).report
        assertFalse(report.ok)
        assertTrue(report.errors.any { it.path.contains("proxy-groups") && it.message.contains("MISSING_POLICY") })
    }

    @Test
    fun groupCyclesAreRejected() {
        val yaml = """
            proxies: []
            proxy-groups:
              - name: G1
                type: select
                proxies: [G2]
              - name: G2
                type: select
                proxies: [G1]
            rules:
              - MATCH,G1
        """.trimIndent()
        val report = ConfigValidator.validateText(yaml).report
        assertFalse(report.ok)
        assertTrue(report.errors.any { it.message.contains("循环引用") })
    }

    @Test
    fun ruleTargetAndShapeAreChecked() {
        val broken = TestFixtures.SAMPLE_YAML
            .replace("DOMAIN-SUFFIX,example.com,PROXY", "DOMAIN-SUFFIX,example.com,MISSING_TARGET")
            .replace("MATCH,PROXY", "MATCH")
        val report = ConfigValidator.validateText(broken).report
        assertFalse(report.ok)
        assertTrue(report.errors.any { it.message.contains("MISSING_TARGET") })
        assertTrue(report.errors.any { it.message.contains("MATCH") })
    }

    @Test
    fun invalidTopLevelTypesAreRejected() {
        val broken = TestFixtures.SAMPLE_YAML
            .replace("mixed-port: 7890", "mixed-port: 70000")
            .replace("mode: rule", "mode: fast")
            .replace("allow-lan: false", "allow-lan: sometimes")
            .replace("log-level: info", "log-level: verbose")
        val report = ConfigValidator.validateText(broken).report
        val paths = report.errors.map { it.path }
        assertTrue(paths.toString(), "mixed-port" in paths)
        assertTrue(paths.toString(), "mode" in paths)
        assertTrue(paths.toString(), "allow-lan" in paths)
        assertTrue(paths.toString(), "log-level" in paths)
    }

    @Test
    fun missingSectionsProduceWarningsButCanStillBeValid() {
        val report = ConfigValidator.validateText("mixed-port: 7890\n").report
        assertTrue(report.ok)
        assertTrue(report.errors.isEmpty())
        assertEquals(3, report.warnings.size)
    }

    @Test
    fun missingMatchOnlyWarns() {
        val yaml = TestFixtures.SAMPLE_YAML.replace("  - MATCH,PROXY", "")
        val report = ConfigValidator.validateText(yaml).report
        assertTrue(report.ok)
        assertTrue(report.warnings.any { it.path == "rules" && it.message.contains("MATCH") })
    }

    @Test
    fun duplicateKeysAreRejectedBySafeLoader() {
        val outcome = ConfigValidator.validateText("mixed-port: 7890\nmixed-port: 7891\nproxies: []\nproxy-groups: []\nrules: []\n")
        assertFalse(outcome.report.ok)
        assertTrue(outcome.report.errors.first().message.contains("YAML"))
    }
}
