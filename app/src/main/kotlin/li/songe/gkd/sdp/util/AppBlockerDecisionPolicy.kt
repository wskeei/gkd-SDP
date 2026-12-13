package li.songe.gkd.sdp.util

import li.songe.gkd.sdp.data.AppGroup
import li.songe.gkd.sdp.data.BlockTimeRule
import li.songe.gkd.sdp.data.parseTimeOrNull
import java.time.LocalDateTime

sealed interface AppBlockerDecision {
    data class Block(
        val ruleId: Long,
        val message: String,
        /** Immutable rule data captured in the same snapshot as the decision. */
        val ruleSnapshot: BlockTimeRule? = null,
    ) : AppBlockerDecision
    data object EngineDisabled : AppBlockerDecision
    data object NoMatchingTarget : AppBlockerDecision
    data object GroupDisabled : AppBlockerDecision
    data object NoEnabledRule : AppBlockerDecision
    data object OutsideSchedule : AppBlockerDecision
    data class InvalidRule(val ruleIds: List<Long>) : AppBlockerDecision
}

/** Pure, deterministic application blocker decision logic. */
object AppBlockerDecisionPolicy {
    data class Snapshot(
        val rules: List<BlockTimeRule> = emptyList(),
        val groups: List<AppGroup> = emptyList(),
    )

    fun decide(
        packageName: String,
        snapshot: Snapshot,
        now: LocalDateTime,
        enabled: Boolean = true,
    ): AppBlockerDecision {
        if (!enabled) return AppBlockerDecision.EngineDisabled
        if (packageName.isBlank()) return AppBlockerDecision.NoMatchingTarget

        val matchingGroups = snapshot.groups.filter { group ->
            group.containsApp(packageName)
        }
        val appRules = snapshot.rules.filter { rule ->
            rule.targetType == BlockTimeRule.TARGET_TYPE_APP &&
                rule.targetId == packageName
        }
        val groupIds = matchingGroups
            .filter { it.enabled }
            .map { it.id.toString() }
            .toSet()
        val groupRules = snapshot.rules.filter { rule ->
            rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP &&
                rule.targetId in groupIds
        }
        val allTargetRules = appRules + groupRules
        if (allTargetRules.isEmpty()) {
            return when {
                matchingGroups.any { !it.enabled } -> AppBlockerDecision.GroupDisabled
                appRules.isEmpty() && matchingGroups.isEmpty() -> AppBlockerDecision.NoMatchingTarget
                else -> AppBlockerDecision.NoEnabledRule
            }
        }

        val enabledRules = allTargetRules.filter { it.enabled }
        if (enabledRules.isEmpty()) return AppBlockerDecision.NoEnabledRule

        val (validRules, invalidRules) = enabledRules.partition(::hasValidSchedule)
        val blockingRule = validRules.asSequence()
            .filter { it.isActiveAt(now) }
            .maxByOrNull { it.createdAt }
        if (blockingRule != null) {
            return AppBlockerDecision.Block(
                ruleId = blockingRule.id,
                message = blockingRule.interceptMessage,
                ruleSnapshot = blockingRule,
            )
        }
        if (invalidRules.isNotEmpty()) return AppBlockerDecision.InvalidRule(invalidRules.map { it.id })
        return AppBlockerDecision.OutsideSchedule
    }

    private fun hasValidSchedule(rule: BlockTimeRule): Boolean =
        parseTimeOrNull(rule.startTime) != null &&
            parseTimeOrNull(rule.endTime) != null &&
            hasValidDays(rule.daysOfWeek)

    private fun hasValidDays(value: String): Boolean {
        if (value.isBlank()) return false
        return value.split(',').all { token ->
            val day = token.trim().toIntOrNull()
            day != null && day in 1..7
        }
    }

    fun isValidTime(value: String): Boolean = parseTimeOrNull(value) != null

    fun isValidDays(value: String): Boolean = hasValidDays(value)
}
