package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.region.TikTokRules
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class TikTokConnectionInfo(
    val host: String,
    val network: String,
    val rule: String,
    val chains: List<String>,
    val process: String = "",
    val uid: Int? = null,
) {
    val isTikTok: Boolean
        get() = TikTokConnectionDiagnostics.isTikTokHost(host) ||
            rule.contains("tiktok", ignoreCase = true) ||
            TikTokConnectionDiagnostics.isTikTokProcess(process)
}

/** Read-only parser for the core's current-connection snapshots. No data leaves the device. */
object TikTokConnectionDiagnostics {
    fun parse(connection: JsonObject): TikTokConnectionInfo? {
        val metadata = connection["metadata"] as? JsonObject ?: JsonObject(emptyMap())
        fun text(obj: JsonObject, key: String): String =
            (obj[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

        val process = text(metadata, "process").ifBlank { text(metadata, "processPath") }
        val uid = (metadata["uid"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        val host = text(metadata, "host")
            .ifBlank { text(metadata, "sniffHost") }
            .ifBlank { process }
            .ifBlank { text(metadata, "destinationIP") }
        if (host.isBlank()) return null
        val network = text(metadata, "network").ifBlank { "?" }
        val ruleName = text(connection, "rule")
        val rulePayload = text(connection, "rulePayload")
        val rule = listOfNotNull(
            ruleName.takeIf { it.isNotBlank() },
            rulePayload.takeIf { it.isNotBlank() }?.let { "($it)" },
        )
            .joinToString(" ")
            .ifBlank { "未知" }
        val chains = (connection["chains"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return TikTokConnectionInfo(host, network, rule, chains, process, uid)
    }

    fun isTikTokHost(host: String): Boolean {
        val normalized = host.trim().trimEnd('.').lowercase()
        if (normalized.isBlank()) return false
        return TikTokRules.DOMAIN_SUFFIXES.any { suffix ->
            normalized == suffix || normalized.endsWith(".$suffix")
        }
    }

    fun isTikTokProcess(process: String): Boolean {
        val normalized = process.trim().lowercase()
        if (normalized.isBlank()) return false
        return normalized in TIKTOK_PACKAGES ||
            normalized.contains("tiktok") ||
            normalized.contains("trill") ||
            normalized.contains("musically")
    }

    private val TIKTOK_PACKAGES = setOf(
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
        "com.zhiliaoapp.musically.go",
    )
}
