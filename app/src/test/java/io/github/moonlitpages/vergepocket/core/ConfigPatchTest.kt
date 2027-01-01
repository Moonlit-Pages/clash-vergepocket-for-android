package io.github.moonlitpages.vergepocket.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigPatchTest {
    private fun patch(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject

    private fun expectFailure(json: String): String {
        try {
            ConfigPatch.apply(TestFixtures.config(), patch(json))
            throw AssertionError("expected ConfigPatchException")
        } catch (e: ConfigPatchException) {
            return e.message.orEmpty()
        }
    }

    @Test
    fun appliesGroupMembershipTopLevelAndRuleUpdates() {
        val result = ConfigPatch.apply(
            TestFixtures.config(),
            patch(
                """
                {"ops":[
                  {"op":"set","key":"mode","value":"global"},
                  {"op":"setGroupMembers","name":"PROXY","proxies":["A","B","DIRECT","REJECT"]},
                  {"op":"upsertGroup","group":{"name":"TikTokUnlock","type":"select","proxies":["PROXY","DIRECT"]}},
                  {"op":"updateRule","index":0,"rule":"DOMAIN-SUFFIX,tiktok.com,PROXY"},
                  {"op":"addRule","rule":"DOMAIN-SUFFIX,tiktok.com,TikTokUnlock","position":"top"},
                  {"op":"upsertProxy","proxy":{"name":"C","type":"ss","server":"c.example.com","port":443,"cipher":"aes-256-gcm","password":"unit-test-password-c"}}
                ]}
                """.trimIndent(),
            ),
        )
        assertTrue(ConfigValidator.validate(result).errors.toString(), ConfigValidator.validate(result).ok)
        assertEquals("global", result.string("mode"))
        assertEquals(listOf("A", "B", "DIRECT", "REJECT"), result.groupEntries().first { it["name"] == "PROXY" }["proxies"])
        assertTrue(result.groupEntries().any { it["name"] == "TikTokUnlock" })
        assertEquals(listOf("A", "B", "C"), result.proxyEntries().map { it["name"] })
        assertEquals(
            listOf(
                "DOMAIN-SUFFIX,tiktok.com,TikTokUnlock",
                "DOMAIN-SUFFIX,tiktok.com,PROXY",
                "GEOIP,CN,DIRECT",
                "MATCH,PROXY",
            ),
            result.ruleEntries(),
        )
    }

    @Test
    fun addsNewRulesBeforeFirstMatchAndSkipsExactDuplicates() {
        val result = ConfigPatch.apply(
            TestFixtures.config(),
            patch(
                """
                {"ops":[
                  {"op":"addRule","rule":"DOMAIN-SUFFIX,new.example,PROXY"},
                  {"op":"addRule","rule":"DOMAIN-SUFFIX,new.example,PROXY"},
                  {"op":"addRule","rule":"DOMAIN-KEYWORD,last,PROXY","position":"top"}
                ]}
                """.trimIndent(),
            ),
        )
        assertEquals(
            listOf(
                "DOMAIN-KEYWORD,last,PROXY",
                "DOMAIN-SUFFIX,example.com,PROXY",
                "GEOIP,CN,DIRECT",
                "DOMAIN-SUFFIX,new.example,PROXY",
                "MATCH,PROXY",
            ),
            result.ruleEntries(),
        )
        assertEquals(1, result.ruleEntries().count { it == "DOMAIN-SUFFIX,new.example,PROXY" })
    }

    @Test
    fun removesRulesAndDeletesNamedEntries() {
        val result = ConfigPatch.apply(
            TestFixtures.config(),
            patch(
                """
                {"ops":[
                  {"op":"removeRule","index":1},
                  {"op":"setGroupMembers","name":"AUTO","proxies":["A"]},
                  {"op":"setGroupMembers","name":"PROXY","proxies":["A","DIRECT"]},
                  {"op":"deleteProxy","name":"B"}
                ]}
                """.trimIndent(),
            ),
        )
        assertFalse(result.proxyEntries().any { it["name"] == "B" })
        assertEquals(listOf("DOMAIN-SUFFIX,example.com,PROXY", "MATCH,PROXY"), result.ruleEntries())
        assertTrue(ConfigValidator.validate(result).errors.toString(), ConfigValidator.validate(result).ok)
    }

    @Test
    fun rejectsInvalidOperationsWithoutReturningPartialResult() {
        assertTrue(expectFailure("""{"ops":[{"op":"set","key":"rules","value":[]}]}""").contains("专用操作"))
        assertTrue(expectFailure("""{"ops":[{"op":"updateRule","index":99,"rule":"MATCH,DIRECT"}]}""").contains("越界"))
        assertTrue(expectFailure("""{"ops":[{"op":"setGroupMembers","name":"Missing","proxies":["DIRECT"]}]}""").contains("不存在"))
        assertTrue(expectFailure("""{"ops":[{"op":"addRule","rule":"DOMAIN,a.example,PROXY","position":"sideways"}]}""").contains("不支持的位置"))
        assertTrue(expectFailure("""{"ops":[{"op":"dropEverything"}]}""").contains("不支持"))
        assertTrue(expectFailure("""{"ops":[]}""").contains("不能为空"))
    }

    @Test
    fun reportsTheFailingOperationNumber() {
        val message = expectFailure(
            """{"ops":[{"op":"set","key":"mixed-port","value":7891},{"op":"removeRule","index":-1}]}""",
        )
        assertTrue(message, message.startsWith("第 2 个补丁操作"))
        assertTrue(message, message.contains("removeRule"))
    }
}
