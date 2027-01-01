package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionInfoTest {
    @Test
    fun parsesSubscriptionUserInfoHeader() {
        val info = SubscriptionInfoFormat.parse(
            "upload=1048576; download=2097152; total=10737418240; expire=1798761600",
        )!!
        assertEquals(1_048_576L, info.upload)
        assertEquals(2_097_152L, info.download)
        assertEquals(10_737_418_240L, info.total)
        assertEquals(1_798_761_600L, info.expire)
        assertTrue(info.updatedAt > 0L)
    }

    @Test
    fun missingAndInvalidHeaderFieldsBecomeNull() {
        assertNull(SubscriptionInfoFormat.parse(null))
        assertNull(SubscriptionInfoFormat.parse("   "))
        assertNull(SubscriptionInfoFormat.parse("no recognized fields"))
        assertNull(SubscriptionInfoFormat.parse("upload=abc; total=-1; expire=0"))
        val partial = SubscriptionInfoFormat.parse("download=2048; total=0; expire=0")!!
        assertEquals(2048L, partial.download)
        assertNull(partial.upload)
        assertNull(partial.total)
        assertNull(partial.expire)
    }

    @Test
    fun formatsBytesAndUsageSummary() {
        assertEquals("512 B", SubscriptionInfoFormat.bytes(512))
        assertEquals("1.00 KB", SubscriptionInfoFormat.bytes(1024))
        assertEquals("2.00 MB", SubscriptionInfoFormat.bytes(2L * 1024 * 1024))
        val summary = SubscriptionInfoFormat.summary(
            SubscriptionUserInfo(upload = 1_048_576, download = 2_097_152, total = 10_737_418_240, expire = 1_798_761_600),
        )
        assertTrue(summary.contains("已用 3.00 MB / 10.00 GB"))
        assertTrue(summary.contains("剩余"))
        assertTrue(summary.contains("到期 "))
        assertEquals("", SubscriptionInfoFormat.summary(SubscriptionUserInfo()))
    }
}
