package io.github.moonlitpages.vergepocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProtocolTest {
    @Test
    fun parsesReplyAndYamlFromJson() {
        val content = """{"reply":"已添加节点。","yaml":"mixed-port: 7890\nproxies: []\n"}"""
        val reply = AiProtocol.parseReply(content)
        assertEquals("已添加节点。", reply.reply)
        assertEquals("mixed-port: 7890\nproxies: []", reply.yaml)
    }

    @Test
    fun parsesFencedJsonAndFencedYaml() {
        val content = """
            ```json
            {"reply":"only explanation","yaml":null}
            ```
        """.trimIndent()
        val reply = AiProtocol.parseReply(content)
        assertEquals("only explanation", reply.reply)
        assertNull(reply.yaml)

        val fenced = """{"reply":"draft","yaml":"```yaml\nmixed-port: 7890\n```"}"""
        assertEquals("mixed-port: 7890", AiProtocol.parseReply(fenced).yaml)
    }

    @Test
    fun rejectsNonJsonAndNonStringYaml() {
        try {
            AiProtocol.parseReply("这是普通文本，不是 JSON")
            throw AssertionError("expected AiProtocolException")
        } catch (e: AiProtocolException) {
            assertTrue(e.message!!.contains("JSON"))
        }
        try {
            AiProtocol.parseReply("""{"reply":"x","yaml":{"a":1}}""")
            throw AssertionError("expected AiProtocolException")
        } catch (e: AiProtocolException) {
            assertTrue(e.message!!.contains("字符串"))
        }
    }

    @Test
    fun rejectsEmptyAnswer() {
        try {
            AiProtocol.parseReply("""{"reply":"","yaml":null}""")
            throw AssertionError("expected AiProtocolException")
        } catch (e: AiProtocolException) {
            assertNotNull(e.message)
        }
    }

    @Test
    fun systemPromptContainsSchemaAndCurrentConfigButNotApiKey() {
        val prompt = AiProtocol.systemPrompt("mixed-port: 7890\nproxies: []\n")
        assertTrue(prompt.contains("JSON"))
        assertTrue(prompt.contains("mixed-port: 7890"))
        assertTrue(prompt.contains("API key"))
        assertTrue(prompt.contains("数据"))
    }

    @Test
    fun historyEncodesProposalsAndDropsErrors() {
        val messages = listOf(
            ChatMessage(role = "user", content = "添加一个节点"),
            ChatMessage(
                role = "assistant",
                content = "草稿",
                proposalYaml = "proxies: []",
                baseHash = "hash",
            ),
            ChatMessage(role = "assistant", content = "请求失败", error = true),
            ChatMessage(role = "user", content = "继续"),
        )
        val api = AiProtocol.buildMessages(messages, "mixed-port: 7890")
        assertEquals("system", api.first().role)
        assertEquals(4, api.size)
        assertEquals("添加一个节点", api[1].content)
        assertTrue(api[2].content.contains("proposal") || api[2].content.contains("proxies: []"))
        assertTrue(api[2].content.contains("\"yaml\""))
        assertEquals("继续", api.last().content)
        assertTrue(api.none { it.content == "请求失败" })
    }
}
