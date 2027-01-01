package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionQrTest {
    @Test
    fun plainHttpsSubscriptionUrlIsAccepted() {
        val url = "https://subscriptions.example.com/sub?token=unit-test-token-123"
        val result = SubscriptionQr.parse(url)!!
        assertEquals(url, result.url)
        assertNull(result.name)
    }

    @Test
    fun surroundingWhitespaceAndQuotesAreRemoved() {
        val result = SubscriptionQr.parse("  \"https://subscriptions.example.com/sub\" \n")!!
        assertEquals("https://subscriptions.example.com/sub", result.url)
    }

    @Test
    fun clashInstallConfigLinkIsDecodedWithOptionalName() {
        val raw = "clash://install-config?url=https%3A%2F%2Fsubscriptions.example.com%2Fsub%3Ftoken%3Dabc&name=My%20Sub"
        val result = SubscriptionQr.parse(raw)!!
        assertEquals("https://subscriptions.example.com/sub?token=abc", result.url)
        assertEquals("My Sub", result.name)
    }

    @Test
    fun clashMetaAndLocalHttpLinksAreAccepted() {
        val raw = "clashmeta://install-config/?url=http%3A%2F%2F127.0.0.1%3A8080%2Fsub"
        val result = SubscriptionQr.parse(raw)!!
        assertEquals("http://127.0.0.1:8080/sub", result.url)
        assertNull(result.name)
    }

    @Test
    fun textContainingAnHttpUrlExtractsTheUrl() {
        val result = SubscriptionQr.parse("订阅地址：https://subscriptions.example.com/sub")!!
        assertEquals("https://subscriptions.example.com/sub", result.url)
    }

    @Test
    fun nonSubscriptionPayloadsAreRejected() {
        assertNull(SubscriptionQr.parse(""))
        assertNull(SubscriptionQr.parse("not a url"))
        assertNull(SubscriptionQr.parse("ftp://subscriptions.example.com/sub"))
        assertNull(SubscriptionQr.parse("clash://install-config?name=NoUrl"))
    }
}
