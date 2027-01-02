package io.github.moonlitpages.vergepocket.core

/**
 * Pure prompt helpers for the chat editor's "enhance non-English input to
 * English first, let the user review and send" flow.
 */
object ChatPromptEnhancer {
    private val ENGLISH_PROMPT_PREFIXES = listOf(
        "Enhanced English prompt:",
        "English prompt:",
        "Enhanced prompt:",
    )

    val SYSTEM_PROMPT: String = """
        You rewrite the user's request into one clear, self-contained English prompt for a Mihomo/Clash configuration assistant.
        Rules:
        - Preserve every requirement, count, name, domain, policy group, proxy name, ordering and constraint from the user's text. Never invent facts, rules, nodes or configuration values.
        - Keep YAML keys, policy group names, proxy names, domain names and other identifiers exactly as written; do not translate identifiers the user explicitly named. If an identifier is Chinese, keep its original name and add a short English gloss in parentheses only when helpful.
        - Convert Chinese or any other non-English prose into natural, precise English. Prefer plain ASCII punctuation (straight quotes, no emoji or decorative symbols) so the prompt can be pasted or entered via ADB. Do not use Markdown fences or add a preamble.
        - If the intent is vague (add/modify/delete/explain), make it explicit without expanding scope or adding examples the user did not ask for.
        - Output only the rewritten English prompt. Do not answer the configuration request itself.
    """.trimIndent()

    /** True when the text contains a non-ASCII letter (Chinese, Japanese, Korean, Cyrillic, accented Latin, etc.). */
    fun needsEnglish(input: String): Boolean =
        input.any { ch -> ch.isLetter() && ch.code > 0x7F }

    fun buildMessages(input: String): List<ApiMessage> = listOf(
        ApiMessage("system", SYSTEM_PROMPT),
        ApiMessage("user", input.trim()),
    )

    /** Removes a wrapping Markdown fence and common English label prefixes the model may add. */
    fun normalize(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```") && text.endsWith("```") && text.length > 6) {
            text = text.removePrefix("```").removeSuffix("```").trim()
            val firstLineEnd = text.indexOf('\n')
            if (firstLineEnd > 0) {
                val firstLine = text.substring(0, firstLineEnd).trim()
                if (firstLine.matches(Regex("[A-Za-z0-9_-]{1,16}"))) {
                    text = text.substring(firstLineEnd + 1).trim()
                }
            }
        }
        for (prefix in ENGLISH_PROMPT_PREFIXES) {
            if (text.startsWith(prefix, ignoreCase = true)) {
                text = text.substring(prefix.length).trimStart()
                break
            }
        }
        return text.trim()
    }
}
