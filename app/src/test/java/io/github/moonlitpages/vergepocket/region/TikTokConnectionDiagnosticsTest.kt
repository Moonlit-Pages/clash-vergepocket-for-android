package io.github.moonlitpages.vergepocket.region

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokConnectionDiagnosticsTest {
    private fun json(text: String) = Json.parseToJsonElement(text).jsonObject

    @Test
    fun parsesTikTokConnectionRuleAndChains() {
        val info = TikTokConnectionDiagnostics.parse(
            json(
                """{"metadata":{"host":"www.tiktok.com","network":"tcp"},"rule":"DomainSuffix","rulePayload":"tiktok.com","chains":["PROXY","JP-Tokyo"]}"""
            )
        )
        assertTrue(info != null && info.isTikTok)
        assertEquals("www.tiktok.com", info!!.host)
        assertEquals("tcp", info.network)
        assertEquals("DomainSuffix (tiktok.com)", info.rule)
        assertEquals(listOf("PROXY", "JP-Tokyo"), info.chains)
    }

    @Test
    fun filtersUnrelatedConnectionsAndFallsBackToSniffedHost() {
        val other = TikTokConnectionDiagnostics.parse(
            json("""{"metadata":{"host":"example.com","network":"udp"},"rule":"Match","rulePayload":""}""")
        )
        assertFalse(other!!.isTikTok)
        val sniffed = TikTokConnectionDiagnostics.parse(
            json("""{"metadata":{"sniffHost":"api.tiktokv.com","destinationIP":"1.2.3.4"},"rule":"DomainSuffix","rulePayload":"tiktokv.com"}""")
        )
        assertTrue(sniffed!!.isTikTok)
        assertEquals("api.tiktokv.com", sniffed.host)
        assertNull(TikTokConnectionDiagnostics.parse(json("""{"metadata":{},"rule":"Match"}""")))
    }

    @Test
    fun recognizesTikTokByResolvedProcessAndUidWhenHostIsEmpty() {
        val info = TikTokConnectionDiagnostics.parse(
            json("""{"metadata":{"host":"","sniffHost":"","process":"com.ss.android.ugc.trill","processPath":"","uid":10281,"destinationIP":"23.11.207.139","network":"tcp"},"rule":"Match","chains":["US-01","Proxy","Others"]}""")
        )
        assertTrue(info!!.isTikTok)
        assertEquals("com.ss.android.ugc.trill", info.host)
        assertEquals(10281, info.uid)
        assertTrue(TikTokConnectionDiagnostics.isTikTokProcess("com.ss.android.ugc.trill"))
        assertFalse(TikTokConnectionDiagnostics.isTikTokProcess("com.example.app"))
    }
}
