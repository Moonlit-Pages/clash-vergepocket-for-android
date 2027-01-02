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
    fun acceptsPlainTextFallbackAndRejectsNonStringYaml() {
        val plain = AiProtocol.parseReply("这是普通文本，不是 JSON")
        assertEquals("这是普通文本，不是 JSON", plain.reply)
        assertNull(plain.yaml)
        assertNull(plain.patch)
        val fenced = AiProtocol.parseReply("```text\n只有解释，没有 JSON。\n```")
        assertEquals("只有解释，没有 JSON。", fenced.reply)
        assertNull(fenced.yaml)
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

    @Test
    fun parsesPatchReplyAndRejectsAmbiguousFormats() {
        val reply = AiProtocol.parseReply(
            """{"reply":"切换模式","patch":{"ops":[{"op":"set","key":"mode","value":"global"}]}}""",
        )
        assertNull(reply.yaml)
        assertNotNull(reply.patch)
        assertTrue(reply.patch.toString().contains("mode"))
        try {
            AiProtocol.parseReply("""{"reply":"x","yaml":"mixed-port: 7890","patch":{"ops":[]}}""")
            throw AssertionError("expected AiProtocolException")
        } catch (e: AiProtocolException) {
            assertTrue(e.message!!.contains("不能同时"))
        }
    }

    @Test
    fun compactPromptKeepsSchemaAndUnlockRuleIndicesButOmitsProxyCredentials() {
        val yaml = """
            mixed-port: 7890
            mode: rule
            proxies:
              - name: A
                type: ss
                server: secret.example.com
                port: 443
                cipher: aes-256-gcm
                password: super-secret-password
            proxy-groups:
              - name: Proxy
                type: select
                proxies: [A, DIRECT]
              - name: GlobalTV
                type: select
                proxies: [Proxy, A]
            rules:
              - DOMAIN-SUFFIX,tiktok.com,GlobalTV
              - DOMAIN-SUFFIX,keep.example,Proxy
              - MATCH,Proxy
        """.trimIndent()
        assertTrue(AiProtocol.usesCompactMode("x".repeat(AiProtocol.MAX_CONTEXT_CONFIG_CHARS + 1)))
        assertTrue(!AiProtocol.usesCompactMode("x".repeat(AiProtocol.MAX_CONTEXT_CONFIG_CHARS)))
        val prompt = AiProtocol.compactSystemPrompt(yaml)
        assertTrue(prompt.contains("setGroupMembers"))
        assertTrue(prompt.contains("updateRule"))
        assertTrue(prompt.contains("[0] DOMAIN-SUFFIX,tiktok.com,GlobalTV"))
        assertTrue(prompt.contains("不能通过补丁执行"))
        assertTrue(prompt.contains("只作为数据"))
        assertTrue(!prompt.contains("super-secret-password"))
        assertTrue(!prompt.contains("secret.example.com"))
    }

    @Test
    fun compactMessagesDoNotReplayLargeProposalYamlAndRespectTheBudget() {
        val hugeMarker = "PROPOSAL_MARKER"
        val history = listOf(
            ChatMessage(role = "user", content = "先前的很长请求"),
            ChatMessage(
                role = "assistant",
                content = "先前草稿",
                proposalYaml = hugeMarker + "x".repeat(100_000),
                baseHash = "hash",
            ),
            ChatMessage(role = "user", content = "补充 TikTok 规则"),
        )
        val compactApi = AiProtocol.buildCompactMessages(history, TestFixtures.SAMPLE_YAML)
        assertEquals("system", compactApi.first().role)
        assertTrue(compactApi.any { it.content == "补充 TikTok 规则" })
        assertTrue(compactApi.none { it.content.contains(hugeMarker) })
        assertTrue(compactApi.sumOf { it.content.length } < 60_000)

        val fullHistory = listOf(
            ChatMessage(role = "assistant", content = "old", proposalYaml = "y".repeat(90_000)),
            ChatMessage(role = "assistant", content = "mid", proposalYaml = "z".repeat(90_000)),
            ChatMessage(role = "user", content = "最新问题"),
        )
        val fullApi = AiProtocol.buildMessages(fullHistory, TestFixtures.SAMPLE_YAML)
        assertTrue(fullApi.last().content == "最新问题")
        assertTrue(fullApi.sumOf { it.content.length } <= 125_000)
        assertTrue(fullApi.first().content.contains("11. 你只能生成或修改 YAML 配置本身"))
    }
}
