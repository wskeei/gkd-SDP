package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.AutomatorModeOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.yield
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleTransitionTest {
    private val appId = "example.reader"
    private val monday = LocalDateTime.parse("2026-12-14T23:59:59")
    private val midnight = monday.plusSeconds(1)
    private val allow = BlockTimeRule(
        id = 1, targetType = BlockTimeRule.TARGET_TYPE_APP, targetId = appId,
        startTime = "22:00", endTime = "23:59", daysOfWeek = "1", isAllowMode = true,
    )

    @Test
    fun sameForegroundGetsOneNewDecisionAtMidnightAndOnClockRollback() = runBlocking {
        val job = Job()
        try {
            val seen = mutableListOf<String>()
            val coordinator = SdpRuntimeFeatureCoordinator(
                foregroundApps = MutableStateFlow(appId),
                scope = CoroutineScope(job + Dispatchers.Unconfined),
                foregroundDispatcher = Dispatchers.Unconfined,
                handlers = listOf(SdpRuntimeFeatureCoordinator.Handler("app-blocker",
                    onAppChanged = { pkg, owner -> seen += "${owner.generation}:$pkg" },
                )),
            )
            val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(allow))
            val old = coordinator.attach("first", AutomatorModeOption.A11yMode)
            suspend fun tick(vararg times: LocalDateTime) {
                flowOf(*times).collectScheduleChanges { before, now ->
                    coordinator.reconcileSchedule { pkg ->
                        snapshot.blockingChanged(pkg, before, now)
                    }
                }
            }
            tick(monday.minusMinutes(30), monday, midnight, midnight, midnight.plusMinutes(1))
            assertEquals(listOf("1:$appId", "1:$appId"), seen)
            coordinator.reconcileSchedule {
                coordinator.attach("second", AutomatorModeOption.AutomationMode)
                true
            }
            val current = requireNotNull(coordinator.currentOwner())
            coordinator.detach(old)
            tick(midnight, monday)
            coordinator.invalidateCurrentApp("dismissed", appId)
            tick(monday, midnight)
            coordinator.detach(current)
            tick(midnight, monday)
            assertEquals(listOf("1:$appId", "1:$appId", "2:$appId", "2:$appId"), seen)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun deadlineSurvivesRollbackAndCatchesUpAfterSleep() = runBlocking {
        val ticks = MutableStateFlow(monday)
        var now = 80_000L
        val pending = async(start = CoroutineStart.UNDISPATCHED) {
            ticks.awaitDeadline(120_000L) { now }
        }
        now = 10_000L
        ticks.value = monday.minusMinutes(1)
        yield()
        assertFalse(pending.isCompleted)
        now = 140_000L
        ticks.value = midnight
        yield()
        assertTrue(pending.isCompleted)
        pending.await()
    }

    @Test
    fun ordinaryEndMinuteTriggersWithoutWaitingForMidnight() {
        val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(allow.copy(endTime = "23:00")))
        val end = monday.withMinute(0).withSecond(0)
        assertTrue(snapshot.blockingChanged(appId, end.minusNanos(1), end))
        assertFalse(snapshot.blockingChanged(appId, end, monday))
    }

    @Test
    fun overnightGroupUsesStartDayAndOnlyAffectsMembers() {
        val rule = allow.copy(
            targetType = BlockTimeRule.TARGET_TYPE_GROUP, targetId = "2",
            endTime = "01:00", isAllowMode = false,
        )
        val group = AppGroup(id = 2, name = "reading", appIds = "[\"$appId\"]")
        val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(rule), listOf(group))
        assertFalse(snapshot.blockingChanged(appId, monday, midnight))
        assertTrue(snapshot.blockingChanged(appId, midnight, midnight.plusHours(1)))
        assertFalse(snapshot.blockingChanged("other", midnight, midnight.plusHours(1)))
    }

    @Test
    fun scheduledFocusTakesOverAtSessionExpiryAndChangesWhitelistAtBoundary() {
        val first = FocusRule(name = "first", daysOfWeek = "1", startTime = "22:00", endTime = "23:59")
        val next = first.copy(name = "next", daysOfWeek = "2", startTime = "00:00", endTime = "01:00",
            whitelistApps = "[\"$appId\"]")
        val session = FocusSession(isActive = true, startTime = 1, endTime = 10)
        val rules = listOf(first, next)
        assertEquals(session, effectiveFocus(session, rules, monday, 9).session)
        assertEquals(first, effectiveFocus(session, rules, monday, 10).rule)
        assertEquals(listOf(appId), effectiveFocus(session, rules, midnight, 11).whitelist)
        assertFalse(effectiveFocus(null, rules, midnight.plusHours(1), 12).active)
    }

    @Test
    fun inactiveUrlMatchDoesNotMaskLaterActiveGroupRule() {
        val rule = UrlBlockRule(id = 1, pattern = "example.org")
        val grouped = rule.copy(id = 2, groupId = 3)
        val time = UrlTimeRule(targetType = UrlTimeRule.TARGET_TYPE_GROUP, targetId = 3,
            startTime = "22:00", endTime = "23:59", daysOfWeek = "1", isAllowMode = true)
        val inactive = time.copy(targetType = UrlTimeRule.TARGET_TYPE_RULE, targetId = 1, endTime = "01:00")
        val group = UrlRuleGroup(id = 3, name = "example")
        val policy = UrlSchedule(listOf(group), listOf(time, inactive))
        assertFalse(policy.active(grouped, monday))
        assertTrue(policy.active(grouped, midnight))
        assertEquals(grouped, policy.match(listOf(rule, grouped), "example.org", midnight))
        assertFalse(UrlSchedule(emptyList(), listOf(time)).active(grouped, midnight))
    }
}
