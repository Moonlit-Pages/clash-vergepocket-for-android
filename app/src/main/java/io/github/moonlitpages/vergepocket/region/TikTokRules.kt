package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.core.ClashConfig

/**
 * Curated TikTok/ByteDance domains that should use the proxy exit. This is a
 * routing convenience, not a guarantee that TikTok will accept the device or
 * account: TikTok also evaluates SIM, IP, locale, location, account region and
 * server-side risk signals.
 */
object TikTokRules {
    val DOMAIN_SUFFIXES: List<String> = listOf(
        "tiktok.com",
        "tiktokv.com",
        "tiktokcdn.com",
        "tiktokcdn-us.com",
        "tiktokv.us",
        "tiktokv.eu",
        "tiktokw.us",
        "ttwstatic.com",
        "musical.ly",
        "muscdn.com",
        "byteoversea.com",
        "byteoversea.net",
        "ibytedtos.com",
        "ipstatp.com",
        "isnssdk.com",
        "pstatp.com",
        "snssdk.com",
        "bytegsdk.com",
        "bytedns.net",
        "pangle.io",
    )

    /** First select group, preferring the conventional PROXY name. */
    fun targetGroup(config: ClashConfig): String? {
        val groups = config.groupEntries()
        return (groups.firstOrNull { it["name"] == "PROXY" } ?: groups.firstOrNull { it["type"] == "select" } ?: groups.firstOrNull())
            ?.get("name") as? String
    }

    /**
     * Adds missing TikTok rules before the first MATCH rule and keeps every
     * existing rule intact. Returns the number of newly added rules.
     */
    fun addTo(config: ClashConfig, target: String): Int {
        require(target.isNotBlank()) { "策略组名称不能为空" }
        val existing = config.ruleEntries().toSet()
        val missing = DOMAIN_SUFFIXES
            .map { "DOMAIN-SUFFIX,$it,$target" }
            .filterNot { it in existing }
        if (missing.isEmpty()) return 0
        val rules = config.mutableSection("rules")
        val firstMatch = rules.indexOfFirst { it is String && it.trim().uppercase().startsWith("MATCH,") }
        val insertAt = if (firstMatch >= 0) firstMatch else rules.size
        rules.addAll(insertAt, missing)
        return missing.size
    }

    fun alreadyRouted(config: ClashConfig): Boolean {
        return config.ruleEntries().any { rule ->
            val lower = rule.lowercase()
            lower.contains("tiktok.com") || lower.contains("tiktokv.com")
        }
    }
}
