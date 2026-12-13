package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AppBlockerDecisionPolicyTest {
    @Test
    fun normalWindowIncludesStartAndExcludesEnd() {
        val rule = rule(start = "09:00", end = "10:00")

        assertTrue(
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ) is AppBlockerDecision.Block
        )
        assertEquals(
            AppBlockerDecision.OutsideSchedule,
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 10, 0),
            ),
        )
    }

    @Test
    fun overnightWindowUsesTheSelectedStartDay() {
        val rule = rule(start = "22:00", end = "08:00", days = "1")

        assertTrue(
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 4, 2, 0), // Tuesday, Monday rule is active.
            ) is AppBlockerDecision.Block
        )
    }

    @Test
    fun allDayTemplateIncludesTheLastMinuteOfTheDay() {
        val rule = rule(start = "00:00", end = "23:59", days = "1,2,3,4,5,6,7")

        assertTrue(
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 23, 59, 59),
            ) is AppBlockerDecision.Block
        )
    }

    @Test
    fun invalidRuleIsReturnedAsDecisionInsteadOfThrowing() {
        val rule = rule(start = "not-a-time", end = "10:00")

        assertEquals(
            AppBlockerDecision.InvalidRule(listOf(rule.id)),
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
    }

    @Test
    fun emptyWeekdayListIsInvalidLegacyData() {
        val rule = rule(days = "")

        assertEquals(
            AppBlockerDecision.InvalidRule(listOf(rule.id)),
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
    }

    @Test
    fun malformedWeekdayTokenIsInvalidLegacyData() {
        val rule = rule(days = "1,x")

        assertEquals(
            AppBlockerDecision.InvalidRule(listOf(rule.id)),
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
    }

    @Test
    fun disabledGroupAndMissingRuleAreDistinguishable() {
        val disabledGroup = AppGroup(id = 7, name = "短视频", appIds = "[\"com.example.app\"]", enabled = false)

        assertEquals(
            AppBlockerDecision.GroupDisabled,
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = AppBlockerDecisionPolicy.Snapshot(groups = listOf(disabledGroup)),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
        assertEquals(
            AppBlockerDecision.NoMatchingTarget,
            AppBlockerDecisionPolicy.decide(
                packageName = "com.other.app",
                snapshot = AppBlockerDecisionPolicy.Snapshot(groups = listOf(disabledGroup)),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
    }

    @Test
    fun enabledGroupRuleBlocksMemberApp() {
        val group = AppGroup(id = 8, name = "娱乐", appIds = "[\"com.example.app\"]")
        val rule = rule(targetType = BlockTimeRule.TARGET_TYPE_GROUP, targetId = "8")

        assertTrue(
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = AppBlockerDecisionPolicy.Snapshot(
                    rules = listOf(rule),
                    groups = listOf(group),
                ),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ) is AppBlockerDecision.Block
        )
    }

    @Test
    fun groupWithoutTimeRuleReturnsNoEnabledRule() {
        val group = AppGroup(id = 9, name = "娱乐", appIds = "[\"com.example.app\"]")

        assertEquals(
            AppBlockerDecision.NoEnabledRule,
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = AppBlockerDecisionPolicy.Snapshot(groups = listOf(group)),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
    }

    @Test
    fun disabledRuleDoesNotBlock() {
        val rule = rule().copy(enabled = false)

        assertEquals(
            AppBlockerDecision.NoEnabledRule,
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
    }

    @Test
    fun outsideForbiddenWindowDoesNotBlock() {
        val rule = rule(start = "09:00", end = "10:00")

        assertEquals(
            AppBlockerDecision.OutsideSchedule,
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 12, 0),
            ),
        )
    }

    @Test
    fun allowModeBlocksOutsideAllowedWindow() {
        val rule = rule(start = "09:00", end = "10:00").copy(isAllowMode = true)

        assertEquals(
            AppBlockerDecision.Block(
                ruleId = rule.id,
                message = rule.interceptMessage,
                ruleSnapshot = rule,
            ),
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(rule),
                now = LocalDateTime.of(2026, 8, 3, 12, 0),
            ),
        )
    }

    @Test
    fun newestBlockingRuleWinsMessagePriority() {
        val older = rule(id = 1, createdAt = 1, message = "旧")
        val newer = rule(id = 2, createdAt = 2, message = "新")

        assertEquals(
            AppBlockerDecision.Block(ruleId = 2, message = "新", ruleSnapshot = newer),
            AppBlockerDecisionPolicy.decide(
                packageName = "com.example.app",
                snapshot = snapshot(older, newer),
                now = LocalDateTime.of(2026, 8, 3, 9, 0),
            ),
        )
    }

    @Test
    fun groupIndexIsReplacedWithTheSnapshotAndPreservesRuleOrder() {
        val pkg = "com.example.app"
        val group = AppGroup(id = 1, name = "one").withAppList(listOf(pkg, pkg))
        val second = group.copy(id = 2)
        val malformed = group.copy(id = 3, appIds = "invalid")
        val firstRule = rule(id = 2, targetType = BlockTimeRule.TARGET_TYPE_GROUP, targetId = "2")
        val snapshot = AppBlockerDecisionPolicy.Snapshot(
            rules = listOf(firstRule, firstRule.copy(id = 1, targetId = "1")),
            groups = listOf(group, second, malformed),
        )
        val now = LocalDateTime.of(2026, 8, 3, 9, 0)
        assertEquals(listOf(group, second), snapshot.groupsFor(pkg))
        assertEquals(
            AppBlockerDecision.Block(firstRule.id, firstRule.interceptMessage, firstRule),
            AppBlockerDecisionPolicy.decide(pkg, snapshot, now),
        )
        val updated = snapshot.copy(groups = listOf(group.withAppList(emptyList()), malformed))
        assertEquals(AppBlockerDecision.NoMatchingTarget, AppBlockerDecisionPolicy.decide(pkg, updated, now))
        assertEquals(listOf(group, second), snapshot.groupsFor(pkg))
    }

    @Test
    fun disabledGroupFastPathAndAppOverGroupTiePrecedence() {
        val pkg = "com.example.app"
        val now = LocalDateTime.of(2026, 8, 3, 9, 0)
        val disabledGroup = AppGroup(id = 1, name = "g", enabled = false).withAppList(listOf(pkg))
        val enabledGroup = disabledGroup.copy(id = 2, enabled = true)
        val disabledApp = rule(id = 1, targetId = pkg).copy(enabled = false)
        val groupRule = rule(id = 2, targetType = BlockTimeRule.TARGET_TYPE_GROUP, targetId = "2", message = "组")
        val appRule = rule(id = 3, targetId = pkg, message = "应用")

        val disabled = AppBlockerDecisionPolicy.Snapshot(listOf(disabledApp), listOf(disabledGroup))
        val tied = AppBlockerDecisionPolicy.Snapshot(listOf(groupRule, appRule), listOf(enabledGroup))
        assertEquals(AppBlockerDecision.NoEnabledRule, AppBlockerDecisionPolicy.decide(pkg, disabled, now))
        assertEquals(
            AppBlockerDecision.Block(appRule.id, appRule.interceptMessage, appRule),
            AppBlockerDecisionPolicy.decide(pkg, tied, now),
        )
    }

    private fun snapshot(vararg rules: BlockTimeRule) =
        AppBlockerDecisionPolicy.Snapshot(rules = rules.toList())

    private fun rule(
        id: Long = 1,
        targetType: Int = BlockTimeRule.TARGET_TYPE_APP,
        targetId: String = "com.example.app",
        start: String = "09:00",
        end: String = "10:00",
        days: String = "1,2,3,4,5,6,7",
        createdAt: Long = 1,
        message: String = "这真的重要吗？",
    ) = BlockTimeRule(
        id = id,
        targetType = targetType,
        targetId = targetId,
        startTime = start,
        endTime = end,
        daysOfWeek = days,
        createdAt = createdAt,
        interceptMessage = message,
    )
}
