package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExitCountryProbeTest {
    @Test
    fun parsesCloudflareTraceWithCountryAndIp() {
        val sample = """
            fl=123f
            h=www.cloudflare.com
            ip=203.0.113.7
            ts=1767225600.0
            loc=JP
            colo=NRT
        """.trimIndent()
        val result = ExitCountryProbe.parseCloudflareTrace(sample)!!
        assertEquals("203.0.113.7", result.ip)
        assertEquals("JP", result.country)
        assertEquals("cloudflare", result.source)
    }

    @Test
    fun cloudflareTraceWithoutCountryIsRejected() {
        assertNull(ExitCountryProbe.parseCloudflareTrace("fl=1\nip=203.0.113.7\nloc=\n"))
        assertNull(ExitCountryProbe.parseCloudflareTrace("not a trace"))
    }

    @Test
    fun parsesIpinfoJson() {
        val sample = """{"ip":"198.51.100.9","city":"Tokyo","region":"Tokyo","country":"JP","country_name":"Japan","org":"AS123 Example"}"""
        val result = ExitCountryProbe.parseIpinfoJson(sample)!!
        assertEquals("198.51.100.9", result.ip)
        assertEquals("JP", result.country)
        assertEquals("Japan", result.countryName)
        assertEquals("ipinfo", result.source)
    }

    @Test
    fun invalidIpinfoResponsesAreRejected() {
        assertNull(ExitCountryProbe.parseIpinfoJson("{bad json"))
        assertNull(ExitCountryProbe.parseIpinfoJson("""{"ip":"198.51.100.9"}"""))
        assertNull(ExitCountryProbe.parseIpinfoJson("""{"ip":"x","country":"US"}"""))
    }
}
