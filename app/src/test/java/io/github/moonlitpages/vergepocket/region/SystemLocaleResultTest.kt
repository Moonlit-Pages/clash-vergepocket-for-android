package io.github.moonlitpages.vergepocket.region

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemLocaleResultTest {
    @Test
    fun parsesBeforeAndAfterOnSuccess() {
        val result = SystemLocaleResult.parse("before=zh-CN\nafter=en-US\n")
        assertTrue(result.ok)
        assertTrue(result.applied("en-US"))
        assertFalse(result.applied("ja-JP"))
        assertEquals("zh-CN", result.before)
        assertEquals("en-US", result.after)
    }

    @Test
    fun parsesErrorAndCauseChain() {
        val result = SystemLocaleResult.parse(
            "error=java.lang.reflect.InvocationTargetException\ncause=java.lang.SecurityException: denied\n"
        )
        assertFalse(result.ok)
        assertTrue(result.error.contains("InvocationTargetException"))
        assertTrue(result.error.contains("SecurityException"))
    }

    @Test
    fun blankOrPartialOutputIsNotOk() {
        assertFalse(SystemLocaleResult.parse("").ok)
        assertFalse(SystemLocaleResult.parse("before=zh-CN\n").ok)
        assertFalse(SystemLocaleResult.parse("after=en-US\n").applied("ja-JP"))
    }
}
