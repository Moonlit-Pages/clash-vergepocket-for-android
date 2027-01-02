package io.github.moonlitpages.vergepocket.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

/** Resolved display language ("zh", "en" or "ja") for the current composition. */
val LocalUiLanguage = staticCompositionLocalOf { "zh" }

/**
 * Runtime renderer for the in-app Chinese / English / Japanese dictionary.
 *
 * Keys are decoded Kotlin string templates with interpolations normalized to
 * <0>, <1>, ... . Static entries are translated by O(1) lookup; templates are
 * matched as whole strings, then by a colon-terminated label prefix, then line
 * by line for multi-line diagnostics. All output is display-only: config,
 * subscription, network and AI request text is never rewritten.
 */
object UiTranslator {
    private val LANGUAGES = setOf("en", "ja")
    private val PLACEHOLDER = Regex("<(\\d+)>")

    private sealed interface Part {
        data class Literal(val text: String) : Part
        data class Capture(val index: Int) : Part
    }

    private data class Rule(
        val regex: Regex,
        val translations: Map<String, List<Part>>,
        val staticChars: Int,
    )

    private val exact: Map<String, Map<String, String>>
    private val rulesByFirst: Map<Char, List<Rule>>
    private val prefixLabels: List<Pair<String, Map<String, String>>>

    init {
        val en = UiTranslations.en
        val ja = UiTranslations.ja
        val exactTemp = HashMap<String, Map<String, String>>()
        val buckets = HashMap<Char, MutableList<Rule>>()

        for (key in en.keys + ja.keys) {
            if (!PLACEHOLDER.containsMatchIn(key)) {
                val byLanguage = HashMap<String, String>()
                en[key]?.takeIf { it.isNotBlank() }?.let { byLanguage["en"] = it }
                ja[key]?.takeIf { it.isNotBlank() }?.let { byLanguage["ja"] = it }
                if (byLanguage.isNotEmpty()) exactTemp[key] = byLanguage
                continue
            }
            val byLanguage = LinkedHashMap<String, List<Part>>()
            en[key]?.let { if (samePlaceholders(key, it)) byLanguage["en"] = parseParts(it) }
            ja[key]?.let { if (samePlaceholders(key, it)) byLanguage["ja"] = parseParts(it) }
            if (byLanguage.isEmpty()) continue
            val bucket = buckets.getOrPut(firstStaticChar(key)) { mutableListOf() }
            bucket += Rule(
                regex = buildRegex(key),
                translations = byLanguage,
                staticChars = key.replace(PLACEHOLDER, "").length,
            )
        }

        exact = exactTemp
        rulesByFirst = buckets.mapValues { (_, list) -> list.sortedByDescending { it.staticChars } }
        prefixLabels = exact.entries
            .filter { it.key.endsWith("：") || it.key.endsWith(":") }
            .map { it.key to it.value }
            .sortedByDescending { it.first.length }
    }

    /**
     * "system" falls back to the current Android system language; unsupported
     * system languages use Simplified Chinese, the app's original locale.
     */
    fun resolveLanguage(preference: String?, systemLanguageTag: String?): String {
        val pref = preference?.trim()?.lowercase().orEmpty()
        if (pref == "zh" || pref == "en" || pref == "ja") return pref
        val system = systemLanguageTag?.trim()?.lowercase().orEmpty()
        return when {
            system.startsWith("en") -> "en"
            system.startsWith("ja") -> "ja"
            else -> "zh"
        }
    }

    /** Display-only translation; original text is returned for unsupported languages or misses. */
    fun translate(text: String, language: String, localize: Boolean = true): String {
        if (!localize || text.isEmpty() || language !in LANGUAGES) return text
        translateCore(text, language, 0)?.let { return it }
        if (text.contains('\n')) {
            var changed = false
            val translated = text.split("\n").joinToString("\n") { line ->
                val hit = translateLine(line, language, 0)
                if (hit != null) {
                    changed = true
                    hit
                } else {
                    line
                }
            }
            if (changed) return translated
        }
        return text
    }

    private fun translateLine(line: String, language: String, depth: Int): String? {
        translateCore(line, language, depth)?.let { return it }
        if (line.isNotEmpty()) {
            translateCore("$line\n", language, depth)?.let { return it.removeSuffix("\n") }
        }
        return null
    }

    private fun translateCore(text: String, language: String, depth: Int): String? {
        exact[text]?.get(language)?.let { return it }
        if (depth > MAX_DEPTH) return null

        val first = text.firstOrNull()
        val candidates = buildList {
            if (first != null) rulesByFirst[first]?.let(::addAll)
            if (first != '\u0000') rulesByFirst['\u0000']?.let(::addAll)
        }
        for (rule in candidates) {
            val match = rule.regex.matchEntire(text) ?: continue
            val parts = rule.translations[language] ?: continue
            val captures = match.groupValues.drop(1)
            val output = buildString {
                for (part in parts) {
                    when (part) {
                        is Part.Literal -> append(part.text)
                        is Part.Capture -> {
                            val captured = captures.getOrNull(part.index).orEmpty()
                            append(translateLine(captured, language, depth + 1) ?: translate(captured, language))
                        }
                    }
                }
            }
            if (output.isNotEmpty()) return output
        }

        // Some Text calls concatenate a localized label with a runtime value
        // ("当前节点延迟：" + delay). Translate the longest known label prefix.
        for ((prefix, translations) in prefixLabels) {
            if (!text.startsWith(prefix)) continue
            val translated = translations[language] ?: continue
            val rest = text.substring(prefix.length)
            return translated + translate(rest, language)
        }
        return null
    }

    private fun parseParts(template: String): List<Part> {
        val result = mutableListOf<Part>()
        var last = 0
        for (match in PLACEHOLDER.findAll(template)) {
            if (match.range.first > last) {
                result += Part.Literal(template.substring(last, match.range.first))
            }
            result += Part.Capture(match.groupValues[1].toInt())
            last = match.range.last + 1
        }
        if (last < template.length) result += Part.Literal(template.substring(last))
        return result
    }

    private fun buildRegex(template: String): Regex {
        val parts = parseParts(template)
        val pattern = buildString {
            append('^')
            parts.forEachIndexed { index, part ->
                when (part) {
                    is Part.Literal -> append(Regex.escape(part.text))
                    is Part.Capture -> append(if (index == parts.lastIndex) "(.*)" else "(.*?)")
                }
            }
            append('$')
        }
        return Regex(pattern, RegexOption.DOT_MATCHES_ALL)
    }

    private fun firstStaticChar(template: String): Char {
        val first = parseParts(template).firstOrNull()
        return (first as? Part.Literal)?.text?.firstOrNull() ?: '\u0000'
    }

    private fun samePlaceholders(source: String, translation: String): Boolean {
        val a = PLACEHOLDER.findAll(source).map { it.groupValues[1] }.sorted().toList()
        val b = PLACEHOLDER.findAll(translation).map { it.groupValues[1] }.sorted().toList()
        return a.isNotEmpty() && a == b
    }

    private const val MAX_DEPTH = 4
}
