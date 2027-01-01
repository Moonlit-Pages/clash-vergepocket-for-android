package io.github.moonlitpages.vergepocket.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

class ConfigPatchException(message: String) : Exception(message)

/**
 * Applies the model's small, explicit edit operations to a full config.
 * Large subscriptions are never round-tripped through the model; they stay
 * local and only these deterministic operations are validated and applied.
 */
object ConfigPatch {
    private const val MAX_OPS = 12
    private val reservedSections = setOf("proxies", "proxy-groups", "rules")

    fun apply(current: ClashConfig, patch: JsonObject): ClashConfig {
        val ops = patch["ops"] as? JsonArray ?: throw ConfigPatchException("补丁必须包含 ops 数组")
        if (ops.isEmpty()) throw ConfigPatchException("补丁 ops 不能为空")
        if (ops.size > MAX_OPS) throw ConfigPatchException("单次补丁最多 $MAX_OPS 个操作")
        val result = current.copy()
        ops.forEachIndexed { index, element ->
            val opObject = element as? JsonObject
                ?: throw ConfigPatchException("第 ${index + 1} 个补丁操作必须是 JSON 对象")
            val name = stringValue(opObject, "op")
                ?: throw ConfigPatchException("第 ${index + 1} 个补丁操作缺少 op")
            try {
                when (name) {
                    "set" -> applySet(result, opObject)
                    "upsertGroup" -> applyUpsertGroup(result, opObject)
                    "setGroupMembers" -> applySetGroupMembers(result, opObject)
                    "deleteGroup" -> applyDeleteGroup(result, opObject)
                    "upsertProxy" -> applyUpsertProxy(result, opObject)
                    "deleteProxy" -> applyDeleteProxy(result, opObject)
                    "addRule" -> applyAddRule(result, opObject)
                    "updateRule" -> applyUpdateRule(result, opObject)
                    "removeRule" -> applyRemoveRule(result, opObject)
                    else -> throw ConfigPatchException("不支持的 op：$name")
                }
            } catch (e: ConfigPatchException) {
                throw ConfigPatchException("第 ${index + 1} 个补丁操作（$name）失败：${e.message}")
            } catch (e: Exception) {
                throw ConfigPatchException("第 ${index + 1} 个补丁操作（$name）失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
        return result
    }

    private fun applySet(result: ClashConfig, obj: JsonObject) {
        val key = stringValue(obj, "key") ?: throw ConfigPatchException("缺少 key")
        if (key in reservedSections) throw ConfigPatchException("$key 必须使用对应的专用操作，不能用 set 整段覆盖")
        if (!obj.containsKey("value")) throw ConfigPatchException("缺少 value")
        result.setValue(key, obj["value"]?.toAny())
    }

    private fun applyUpsertGroup(result: ClashConfig, obj: JsonObject) {
        val group = obj["group"] as? JsonObject ?: throw ConfigPatchException("group 必须是对象")
        val map = group.toConfigMap()
        val name = map["name"] as? String
        if (name.isNullOrBlank()) throw ConfigPatchException("策略组缺少 name")
        if (map["type"] == null) throw ConfigPatchException("策略组缺少 type")
        result.upsertGroup(map)
    }

    private fun applySetGroupMembers(result: ClashConfig, obj: JsonObject) {
        val name = stringValue(obj, "name") ?: throw ConfigPatchException("缺少 name")
        val existing = result.groupEntries().firstOrNull { it["name"] == name }
            ?: throw ConfigPatchException("策略组不存在：$name")
        val memberArray = obj["proxies"] as? JsonArray ?: throw ConfigPatchException("proxies 必须是字符串数组")
        val members = memberArray.map { element ->
            val primitive = element as? JsonPrimitive
                ?: throw ConfigPatchException("proxies 只能包含字符串")
            if (!primitive.isString) throw ConfigPatchException("proxies 只能包含字符串")
            primitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                ?: throw ConfigPatchException("策略组成员不能为空")
        }
        if (members.isEmpty()) throw ConfigPatchException("策略组成员列表不能为空")
        result.upsertGroup(existing.toMutableMap().apply { this["proxies"] = members.toMutableList() })
    }

    private fun applyDeleteGroup(result: ClashConfig, obj: JsonObject) {
        val name = stringValue(obj, "name") ?: throw ConfigPatchException("缺少 name")
        if (result.groupEntries().none { it["name"] == name }) throw ConfigPatchException("策略组不存在：$name")
        result.removeGroup(name)
    }

    private fun applyUpsertProxy(result: ClashConfig, obj: JsonObject) {
        val proxy = obj["proxy"] as? JsonObject ?: throw ConfigPatchException("proxy 必须是对象")
        val map = proxy.toConfigMap()
        val name = map["name"] as? String
        if (name.isNullOrBlank()) throw ConfigPatchException("代理节点缺少 name")
        if (map["type"] == null) throw ConfigPatchException("代理节点缺少 type")
        result.upsertProxy(map)
    }

    private fun applyDeleteProxy(result: ClashConfig, obj: JsonObject) {
        val name = stringValue(obj, "name") ?: throw ConfigPatchException("缺少 name")
        if (result.proxyEntries().none { it["name"] == name }) throw ConfigPatchException("代理节点不存在：$name")
        result.removeProxy(name)
    }

    private fun applyAddRule(result: ClashConfig, obj: JsonObject) {
        val rule = stringValue(obj, "rule") ?: throw ConfigPatchException("缺少 rule")
        val position = (stringValue(obj, "position") ?: "before_match").lowercase()
        val rules = result.mutableSection("rules")
        if (rules.any { it is String && it.trim() == rule }) return
        when (position) {
            "top" -> rules.add(0, rule)
            "before_match" -> {
                val matchIndex = rules.indexOfFirst { it is String && it.trim().uppercase().startsWith("MATCH,") }
                if (matchIndex >= 0) rules.add(matchIndex, rule) else rules.add(rule)
            }
            "end" -> rules.add(rule)
            else -> throw ConfigPatchException("不支持的位置：$position（可用 top、before_match、end）")
        }
    }

    private fun applyUpdateRule(result: ClashConfig, obj: JsonObject) {
        val index = indexValue(obj) ?: throw ConfigPatchException("index 必须是 0 到规则数之间的整数")
        val rule = stringValue(obj, "rule") ?: throw ConfigPatchException("缺少 rule")
        val rules = result.mutableSection("rules")
        if (index !in rules.indices) throw ConfigPatchException("规则索引越界：$index（共 ${rules.size} 条）")
        rules[index] = rule
    }

    private fun applyRemoveRule(result: ClashConfig, obj: JsonObject) {
        val index = indexValue(obj) ?: throw ConfigPatchException("index 必须是 0 到规则数之间的整数")
        val rules = result.mutableSection("rules")
        if (index !in rules.indices) throw ConfigPatchException("规则索引越界：$index（共 ${rules.size} 条）")
        rules.removeAt(index)
    }

    private fun indexValue(obj: JsonObject): Int? {
        val primitive = obj["index"] as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        return primitive.intOrNull
    }

    private fun stringValue(obj: JsonObject, key: String): String? {
        val primitive = obj[key] as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun JsonObject.toConfigMap(): Map<String, Any?> = toAny() as Map<String, Any?>

    private fun JsonElement.toAny(): Any? = when (this) {
        is JsonNull -> null
        is JsonPrimitive -> when {
            isString -> content
            booleanOrNull != null -> booleanOrNull
            longOrNull != null -> longOrNull
            doubleOrNull != null -> doubleOrNull
            else -> content
        }
        is JsonObject -> LinkedHashMap<String, Any?>().also { map ->
            for ((key, value) in this) map[key] = value.toAny()
        }
        is JsonArray -> map { it.toAny() }
    }
}
