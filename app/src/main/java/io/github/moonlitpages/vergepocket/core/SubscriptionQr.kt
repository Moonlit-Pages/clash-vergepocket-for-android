package io.github.moonlitpages.vergepocket.core

import java.net.URLDecoder

data class SubscriptionQrResult(
    val url: String,
    val name: String? = null,
)

/**
 * Parses the text payload of a scanned QR code. Only subscription URLs are
 * accepted; the result is still validated by MainViewModel.importFromUrl()
 * (HTTPS for public hosts, no embedded user-info/fragment rules, etc.).
 */
object SubscriptionQr {
    private val plainUrl = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val clashScheme = Regex(
        """^(?:clash|clashmeta|mihomo)://install-config/?\?(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(raw: String): SubscriptionQrResult? {
        val text = raw.trim().trim('"')
        if (text.isEmpty()) return null
        clashScheme.matchEntire(text)?.let { match ->
            val params = match.groupValues[1].split('&').mapNotNull { part ->
                val index = part.indexOf('=')
                if (index <= 0) null else part.substring(0, index) to part.substring(index + 1)
            }.toMap()
            val encoded = params["url"] ?: params["link"] ?: return null
            val url = decode(encoded).trim()
            if (!plainUrl.matches(url)) return null
            val name = params["name"]?.let { decode(it).trim() }.orEmpty().takeIf { it.isNotBlank() }
            return SubscriptionQrResult(url, name)
        }
        val match = plainUrl.find(text) ?: return null
        val url = match.value.trimEnd('.', ',', ';', ')', ']')
        if (!plainUrl.matches(url)) return null
        return SubscriptionQrResult(url)
    }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
