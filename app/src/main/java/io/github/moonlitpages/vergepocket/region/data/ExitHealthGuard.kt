package io.github.moonlitpages.vergepocket.region.data

data class ExitGuardDecision(
    val currentLeaf: String?,
    val currentMatchesCountry: Boolean,
    val currentHealthy: Boolean,
    val chosenPlan: ExitPlan?,
    val chosenDelayMs: Int?,
    val rejectTikTok: Boolean,
)

/**
 * Pure JP/US exit-health policy for TikTok's target group:
 * - keep the current leaf when it matches the target country and is healthy;
 * - otherwise switch to the lowest-latency healthy same-country leaf;
 * - if none is healthy, reject only TikTok domains in the runtime rules.
 * Delay is measured by the caller through the core (generate_204 probe); this
 * object performs no I/O and never changes the saved YAML.
 */
object ExitHealthGuard {
    const val DEFAULT_MAX_DELAY_MS = 1_500
    const val MAX_CANDIDATES = 5

    fun isHealthy(delayMs: Int?, maxDelayMs: Int = DEFAULT_MAX_DELAY_MS): Boolean =
        delayMs != null && delayMs in 1..maxDelayMs

    /** Follows nested group selections until a leaf name (or a cycle/blank) is reached. */
    fun resolveLeaf(groups: Map<String, ExitGroup>, selected: String?): String? {
        var current = selected?.takeIf { it.isNotBlank() } ?: return null
        val seen = mutableSetOf<String>()
        while (seen.add(current)) {
            val next = groups[current]?.selected?.takeIf { it.isNotBlank() } ?: return current
            current = next
        }
        return current
    }

    /**
     * Leaves worth probing this cycle, capped so a health pass cannot run for
     * unbounded time. Current matching leaf comes first, then planner order.
     */
    fun candidateLeaves(
        targetGroupName: String,
        groups: Map<String, ExitGroup>,
        profile: TargetCountryProfile,
        currentLeaf: String?,
        limit: Int = MAX_CANDIDATES,
    ): List<String> {
        val current = currentLeaf?.takeIf { CountryNodeMatcher.matches(it, profile) }
        val planned = CountryExitPlanner.plans(targetGroupName, groups, profile).map { it.selectedNode }
        return (listOfNotNull(current) + planned).distinct().take(limit.coerceAtLeast(1))
    }

    fun decide(
        targetGroupName: String,
        groups: Map<String, ExitGroup>,
        profile: TargetCountryProfile,
        currentLeaf: String?,
        delaysMs: Map<String, Int?>,
        maxDelayMs: Int = DEFAULT_MAX_DELAY_MS,
    ): ExitGuardDecision {
        val matches = currentLeaf != null && CountryNodeMatcher.matches(currentLeaf, profile)
        val healthy = matches && isHealthy(delaysMs[currentLeaf], maxDelayMs)
        if (matches && healthy) {
            return ExitGuardDecision(
                currentLeaf = currentLeaf,
                currentMatchesCountry = true,
                currentHealthy = true,
                chosenPlan = null,
                chosenDelayMs = delaysMs[currentLeaf],
                rejectTikTok = false,
            )
        }

        val plans = CountryExitPlanner.plans(targetGroupName, groups, profile)
        val best = plans
            .filter { it.selectedNode != currentLeaf }
            .filter { isHealthy(delaysMs[it.selectedNode], maxDelayMs) }
            .minByOrNull { delaysMs[it.selectedNode] ?: Int.MAX_VALUE }
        return ExitGuardDecision(
            currentLeaf = currentLeaf,
            currentMatchesCountry = matches,
            currentHealthy = healthy,
            chosenPlan = best,
            chosenDelayMs = best?.let { delaysMs[it.selectedNode] },
            rejectTikTok = best == null,
        )
    }
}
