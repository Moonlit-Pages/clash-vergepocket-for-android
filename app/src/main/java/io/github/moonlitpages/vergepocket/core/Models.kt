package io.github.moonlitpages.vergepocket.core

import kotlinx.serialization.Serializable

@Serializable
enum class ProfileSource(val label: String) {
    MANUAL("手动"),
    IMPORT("导入"),
    CHAT("对话"),
    SUBSCRIPTION("订阅"),
    TEMPLATE("模板"),
}

@Serializable
data class ProfileMeta(
    val id: String,
    val name: String,
    val source: ProfileSource,
    val sourceUrl: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /** Optional subscription traffic/expiry numbers from subscription-userinfo. */
    val subscription: SubscriptionUserInfo? = null,
)

enum class Severity { ERROR, WARNING }

data class Issue(
    val severity: Severity,
    val path: String,
    val message: String,
) {
    fun display(): String = if (path.isBlank()) message else "$path：$message"
}

data class ValidationReport(val issues: List<Issue> = emptyList()) {
    val errors: List<Issue> get() = issues.filter { it.severity == Severity.ERROR }
    val warnings: List<Issue> get() = issues.filter { it.severity == Severity.WARNING }
    val ok: Boolean get() = errors.isEmpty()
}

@Serializable
data class ChatMessage(
    val role: String,
    val content: String,
    val proposalYaml: String? = null,
    val baseHash: String? = null,
    val proposalIssues: List<String> = emptyList(),
    /** True when a large-config patch was applied locally to produce proposalYaml; apply it exactly. */
    val proposalExact: Boolean = false,
    val applied: Boolean = false,
    val discarded: Boolean = false,
    val error: Boolean = false,
    val at: Long = 0L,
)

enum class ApplyMode { MERGE, REPLACE }

data class MergeSummary(
    val mode: ApplyMode,
    val addedProxies: List<String> = emptyList(),
    val updatedProxies: List<String> = emptyList(),
    val removedProxies: List<String> = emptyList(),
    val addedGroups: List<String> = emptyList(),
    val updatedGroups: List<String> = emptyList(),
    val removedGroups: List<String> = emptyList(),
    val addedRules: List<String> = emptyList(),
    val removedRules: List<String> = emptyList(),
    val reorderedRules: Boolean = false,
    val changedTopLevel: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = addedProxies.isEmpty() && updatedProxies.isEmpty() && removedProxies.isEmpty() &&
            addedGroups.isEmpty() && updatedGroups.isEmpty() && removedGroups.isEmpty() &&
            addedRules.isEmpty() && removedRules.isEmpty() && !reorderedRules && changedTopLevel.isEmpty()
}

data class MergePlan(
    val config: ClashConfig,
    val summary: MergeSummary,
)
