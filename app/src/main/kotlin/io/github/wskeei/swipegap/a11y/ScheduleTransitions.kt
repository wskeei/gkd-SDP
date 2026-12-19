package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime

// Coroutine timers use uptime. Re-read the persisted wall-clock deadline after wake or clock edits.
internal suspend fun StateFlow<LocalDateTime>.awaitDeadline(
    deadlineMs: Long,
    nowMs: () -> Long = System::currentTimeMillis,
) {
    while (true) {
        val observed = value
        val remaining = deadlineMs - nowMs()
        if (remaining <= 0) return
        withTimeoutOrNull(remaining) { first { it != observed } }
    }
}

// Compare the last observed time, even after sleep or a clock/time zone change.
internal suspend fun Flow<LocalDateTime>.collectScheduleChanges(
    onChange: (LocalDateTime, LocalDateTime) -> Unit,
) {
    var previous: LocalDateTime? = null
    collect { now ->
        val before = previous
        previous = now
        if (before != null && before != now) onChange(before, now)
    }
}

internal fun AppBlockerDecisionPolicy.Snapshot.blockingChanged(
    pkg: String,
    before: LocalDateTime,
    now: LocalDateTime,
): Boolean {
    fun blocks(at: LocalDateTime) =
        AppBlockerDecisionPolicy.decide(pkg, this, at) is AppBlockerDecision.Block
    return blocks(before) != blocks(now)
}

internal data class EffectiveFocus(val session: FocusSession? = null, val rule: FocusRule? = null) {
    val active get() = session != null || rule != null
    val whitelist get() = session?.getWhitelistPackages() ?: rule?.getWhitelistPackages().orEmpty()
    val message get() = session?.interceptMessage ?: rule?.interceptMessage
}

internal fun effectiveFocus(
    session: FocusSession?,
    rules: List<FocusRule>,
    localTime: LocalDateTime,
    epochMs: Long,
): EffectiveFocus = if (session?.isValidAt(epochMs) == true) {
    EffectiveFocus(session = session)
} else {
    EffectiveFocus(rule = rules.firstOrNull { it.isActiveAt(localTime) })
}

internal class UrlSchedule(groups: List<UrlRuleGroup>, times: List<UrlTimeRule>) {
    private val enabledGroups = groups.filter { it.enabled }.mapTo(mutableSetOf()) { it.id }
    private val schedules = times.filter { it.enabled }.groupBy { it.targetType to it.targetId }

    fun active(rule: UrlBlockRule, now: LocalDateTime): Boolean {
        if (!rule.enabled || (rule.groupId > 0 && rule.groupId !in enabledGroups)) return false
        val own = schedules[UrlTimeRule.TARGET_TYPE_RULE to rule.id].orEmpty()
        val group = if (rule.groupId > 0) {
            schedules[UrlTimeRule.TARGET_TYPE_GROUP to rule.groupId].orEmpty()
        } else emptyList()
        return (own.isEmpty() && group.isEmpty()) ||
            own.any { it.isActiveAt(now) } || group.any { it.isActiveAt(now) }
    }

    fun match(rules: List<UrlBlockRule>, url: String, now: LocalDateTime) =
        rules.firstOrNull { it.matches(url) && active(it, now) }
}
