package io.github.moonlitpages.vergepocket.core

import java.security.MessageDigest

/** Deterministic merge/replace logic between the current profile and an AI draft. */
object ConfigMerger {
    fun plan(current: ClashConfig, proposal: ClashConfig, mode: ApplyMode): MergePlan {
        val result = when (mode) {
            ApplyMode.REPLACE -> proposal.copy()
            ApplyMode.MERGE -> merge(current, proposal)
        }
        return MergePlan(result, summarize(current, result, mode))
    }

    fun merge(current: ClashConfig, proposal: ClashConfig): ClashConfig {
        val result = current.copy()
        // Top-level scalars/objects set by the AI replace current values, except the
        // three sections that are merged entry-by-entry below.
        for ((key, value) in proposal.root) {
            if (key in setOf("proxies", "proxy-groups", "rules")) continue
            result.setValue(key, value)
        }

        for (entry in proposal.proxyEntries()) {
            result.upsertProxy(entry)
        }
        for (entry in proposal.groupEntries()) {
            result.upsertGroup(entry)
        }
        val existingRules = result.ruleEntries().toMutableSet()
        val newRules = proposal.ruleEntries().filter { existingRules.add(it) }
        if (newRules.isNotEmpty()) {
            val target = result.mutableSection("rules")
            val firstMatch = target.indexOfFirst { it is String && it.trim().uppercase().startsWith("MATCH,") }
            if (firstMatch >= 0) target.addAll(firstMatch, newRules) else target.addAll(newRules)
        }
        return result
    }

    fun summarize(current: ClashConfig, result: ClashConfig, mode: ApplyMode): MergeSummary {
        val currentProxies = current.proxyEntries().associateBy { it["name"] as? String ?: "" }
        val resultProxies = result.proxyEntries().associateBy { it["name"] as? String ?: "" }
        val currentGroups = current.groupEntries().associateBy { it["name"] as? String ?: "" }
        val resultGroups = result.groupEntries().associateBy { it["name"] as? String ?: "" }

        fun added(before: Map<String, *>, after: Map<String, *>) = after.keys.filter { it !in before.keys }
        fun removed(before: Map<String, *>, after: Map<String, *>) = before.keys.filter { it !in after.keys }
        fun updated(before: Map<String, *>, after: Map<String, *>) =
            after.keys.filter { it in before.keys && before[it] != after[it] }

        val currentRules = current.ruleEntries()
        val resultRules = result.ruleEntries()
        val addedRules = resultRules.filter { it !in currentRules }
        val removedRules = currentRules.filter { it !in resultRules }
        val commonCurrent = currentRules.filter { it in resultRules }
        val commonResult = resultRules.filter { it in currentRules }

        val sectionKeys = setOf("proxies", "proxy-groups", "rules")
        val changedTopLevel = (current.root.keys + result.root.keys)
            .filter { it !in sectionKeys && current.root[it] != result.root[it] }

        return MergeSummary(
            mode = mode,
            addedProxies = added(currentProxies, resultProxies),
            updatedProxies = updated(currentProxies, resultProxies),
            removedProxies = removed(currentProxies, resultProxies),
            addedGroups = added(currentGroups, resultGroups),
            updatedGroups = updated(currentGroups, resultGroups),
            removedGroups = removed(currentGroups, resultGroups),
            addedRules = addedRules,
            removedRules = removedRules,
            reorderedRules = commonCurrent != commonResult,
            changedTopLevel = changedTopLevel,
        )
    }
}

fun sha256Hex(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
