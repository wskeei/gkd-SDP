package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.parseTimeOrNull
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
    ) {
        // Built on the existing IO collector and published with the same snapshot.
        private val groupsByPackage = buildMap<String, MutableList<AppGroup>> {
            for (group in groups) {
                for (pkg in group.getAppList().distinct()) {
                    getOrPut(pkg) { mutableListOf() }.add(group)
                }
            }
        }
        private val appRules = rules.filter { it.targetType == BlockTimeRule.TARGET_TYPE_APP }
            .groupBy { it.targetId }
        internal val groupRules = rules.filter { it.targetType == BlockTimeRule.TARGET_TYPE_GROUP }

        internal fun groupsFor(pkg: String): List<AppGroup> = groupsByPackage[pkg].orEmpty()
        internal fun rulesFor(pkg: String): List<BlockTimeRule> = appRules[pkg].orEmpty()
    }

    fun decide(
        packageName: String,
        snapshot: Snapshot,
        now: LocalDateTime,
        enabled: Boolean = true,
    ): AppBlockerDecision {
        if (!enabled) return AppBlockerDecision.EngineDisabled
        if (packageName.isBlank()) return AppBlockerDecision.NoMatchingTarget

        val matchingGroups = snapshot.groupsFor(packageName)
        val appRules = snapshot.rulesFor(packageName)
        if (matchingGroups.isEmpty() && appRules.isEmpty()) return AppBlockerDecision.NoMatchingTarget

        val groupIds = matchingGroups.filter { it.enabled }.mapTo(mutableSetOf()) { it.id.toString() }
        // Preserve DAO order across groups when creation times tie.
        val allTargetRules = if (groupIds.isEmpty()) appRules else {
            appRules + snapshot.groupRules.filter { it.targetId in groupIds }
        }
        if (allTargetRules.isEmpty()) {
            return when {
                matchingGroups.any { !it.enabled } -> AppBlockerDecision.GroupDisabled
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
