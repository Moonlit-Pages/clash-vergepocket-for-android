package io.github.moonlitpages.vergepocket.core

import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.MarkedYAMLException

class ConfigParseException(message: String) : IllegalArgumentException(message)

/** Safe YAML parsing (no arbitrary Java types) and deterministic block-style dumping. */
object YamlCodec {
    const val MAX_CHARS = 1_000_000

    fun parse(text: String): LinkedHashMap<String, Any?> {
        if (text.isBlank()) throw ConfigParseException("YAML 内容为空")
        if (text.length > MAX_CHARS) {
            throw ConfigParseException("YAML 过大（${text.length} 字符），上限为 $MAX_CHARS 字符")
        }
        val loaded: Any? = try {
            val options = LoaderOptions().apply {
                setAllowDuplicateKeys(false)
                setMaxAliasesForCollections(50)
                setCodePointLimit(MAX_CHARS)
                setNestingDepthLimit(50)
                setProcessComments(false)
            }
            Yaml(SafeConstructor(options)).load<Any?>(text)
        } catch (e: MarkedYAMLException) {
            val mark = e.problemMark
            val where = if (mark != null) "（第 ${mark.line + 1} 行，第 ${mark.column + 1} 列）" else ""
            val problem = (e.problem ?: e.message ?: "语法错误").lineSequence().firstOrNull().orEmpty().take(300)
            throw ConfigParseException("YAML 语法错误$where：$problem")
        } catch (e: ConfigParseException) {
            throw e
        } catch (e: Exception) {
            throw ConfigParseException("YAML 解析失败：${(e.message ?: "无法读取内容").take(300)}")
        }
        if (loaded == null) throw ConfigParseException("YAML 内容为空")
        if (loaded !is Map<*, *>) throw ConfigParseException("YAML 顶层必须是键值映射（对象）")
        return toRootMap(loaded)
    }

    fun dump(root: Map<String, Any?>): String {
        val options = DumperOptions().apply {
            defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
            defaultScalarStyle = DumperOptions.ScalarStyle.PLAIN
            isPrettyFlow = true
            indent = 2
            indicatorIndent = 0
            width = 120
            splitLines = false
            isAllowUnicode = true
            lineBreak = DumperOptions.LineBreak.UNIX
        }
        return Yaml(options).dump(root).trimEnd() + "\n"
    }

    private fun toRootMap(map: Map<*, *>): LinkedHashMap<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        for ((key, value) in map) {
            if (key !is String) throw ConfigParseException("顶层键必须是字符串：${key ?: "null"}")
            out[key] = deepCopy(value)
        }
        return out
    }
}

@Suppress("UNCHECKED_CAST")
fun deepCopy(value: Any?): Any? = when (value) {
    is Map<*, *> -> {
        val out = LinkedHashMap<String, Any?>()
        for ((key, item) in value) {
            out[key.toString()] = deepCopy(item)
        }
        out
    }
    is List<*> -> value.mapTo(ArrayList()) { deepCopy(it) }
    else -> value
}

fun deepCopyMap(root: Map<String, Any?>): LinkedHashMap<String, Any?> = deepCopy(root) as LinkedHashMap<String, Any?>
