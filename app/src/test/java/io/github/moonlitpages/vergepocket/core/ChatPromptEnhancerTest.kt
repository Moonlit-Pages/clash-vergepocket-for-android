package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPromptEnhancerTest {
    @Test
    fun detectsNonAsciiLettersOnly() {
        assertTrue(ChatPromptEnhancer.needsEnglish("给当前配置添加东京节点"))
        assertTrue(ChatPromptEnhancer.needsEnglish("add 东京 node"))
        assertTrue(ChatPromptEnhancer.needsEnglish("東京のノードを追加"))
        assertTrue(ChatPromptEnhancer.needsEnglish("노드 추가"))
        assertTrue(ChatPromptEnhancer.needsEnglish("ajoutez un nœud"))
        assertFalse(ChatPromptEnhancer.needsEnglish("add a Tokyo proxy group"))
        assertFalse(ChatPromptEnhancer.needsEnglish("add rule for example.com (2026) [US]"))
        assertFalse(ChatPromptEnhancer.needsEnglish("12345 ..."))
    }

    @Test
    fun messagesIncludeSystemRulesAndOriginalText() {
        val messages = ChatPromptEnhancer.buildMessages("  给 example.com 添加走 PROXY 的规则  ")
        assertEquals(2, messages.size)
        assertEquals("system", messages[0].role)
        assertTrue(messages[0].content.contains("plain ASCII"))
        assertTrue(messages[0].content.contains("ADB"))
        assertTrue(messages[0].content.contains("Never invent"))
        assertEquals("user", messages[1].role)
        assertEquals("给 example.com 添加走 PROXY 的规则", messages[1].content)
    }

    @Test
    fun normalizeStripsFenceLanguageAndEnglishLabel() {
        val fenced = "```text\nPlease add a rule for example.com via PROXY.\n```"
        assertEquals(
            "Please add a rule for example.com via PROXY.",
            ChatPromptEnhancer.normalize(fenced),
        )
        assertEquals(
            "Add a rule for example.com.",
            ChatPromptEnhancer.normalize("English prompt: Add a rule for example.com.\n"),
        )
        assertEquals("plain text", ChatPromptEnhancer.normalize("  plain text  "))
    }
}
