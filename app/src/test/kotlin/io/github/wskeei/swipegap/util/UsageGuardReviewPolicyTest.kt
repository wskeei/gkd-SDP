package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.UsageGuardRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class UsageGuardReviewPolicyTest {
    private val zoneId = ZoneId.systemDefault()

    @Test
    fun summarizeDayCountsRequestsMinutesRanksAndEndReasons() {
        val records = listOf(
            recordAt(9, "chat.app", "微信", listOf("回复消息"), 10, UsageGuardRecord.END_REASON_EXPIRED),
            recordAt(12, "chat.app", "微信", listOf("回复消息", "联系工作"), 5, UsageGuardRecord.END_REASON_LEFT_APP),
            recordAt(22, "video.app", "视频", listOf("其他"), 30, UsageGuardRecord.END_REASON_HOME_BUTTON),
        )

        val summary = UsageGuardReviewPolicy.summarize(
            records = records,
            now = at(23),
            zoneId = zoneId,
        )

        assertEquals(3, summary.requestCount)
        assertEquals(45, summary.totalRequestedMinutes)
        assertEquals("微信", summary.topApps.first().label)
        assertEquals(2, summary.topApps.first().count)
        assertEquals("回复消息", summary.topTags.first().label)
        assertEquals(2, summary.topTags.first().count)
        assertEquals(1, summary.endReasonCounts.getValue(UsageGuardRecord.END_REASON_EXPIRED))
        assertEquals(1, summary.endReasonCounts.getValue(UsageGuardRecord.END_REASON_LEFT_APP))
        assertEquals(1, summary.endReasonCounts.getValue(UsageGuardRecord.END_REASON_HOME_BUTTON))
        assertEquals("夜间", summary.riskPeriod.label)
        assertEquals(1, summary.riskPeriod.count)
    }

    @Test
    fun widgetSummaryPrefersHighSignalTopAppAndRiskPeriod() {
        val summary = UsageGuardReviewPolicy.summarize(
            records = listOf(
                recordAt(21, "chat.app", "微信", listOf("回复消息"), 10, UsageGuardRecord.END_REASON_EXPIRED),
                recordAt(22, "chat.app", "微信", listOf("回复消息"), 10, UsageGuardRecord.END_REASON_EXPIRED),
            ),
            now = at(23),
            zoneId = zoneId,
        )

        val widget = UsageGuardReviewPolicy.widgetSummary(summary)

        assertEquals("今日申请 2 次", widget.title)
        assertEquals("累计授权时长 20 分钟 · 高频 微信", widget.metric)
        assertEquals("夜间申请偏多，睡前先收紧入口。", widget.hint)
    }

    @Test
    fun emptyWidgetSummaryGivesCalmEmptyState() {
        val summary = UsageGuardReviewPolicy.summarize(
            records = emptyList(),
            now = at(10),
            zoneId = zoneId,
        )

        val widget = UsageGuardReviewPolicy.widgetSummary(summary)

        assertEquals("今日申请 0 次", widget.title)
        assertEquals("保持安静", widget.metric)
        assertEquals("还没有新的使用申请。", widget.hint)
    }

    @Test
    fun widgetSummaryCanLabelASelectedReviewPeriod() {
        val summary = UsageGuardReviewPolicy.summarize(emptyList(), now = at(10), zoneId = zoneId)
        val widget = UsageGuardReviewPolicy.widgetSummary(summary, "近 30 天")

        assertEquals("近 30 天申请 0 次", widget.title)
        assertEquals("近 30 天还没有新的使用申请。", widget.hint)
    }

    @Test
    fun manualTerminationUsesActualElapsedTimeInSummaryAndWidget() {
        val requestedAt = at(9)
        val record = UsageGuardRecord(
            id = 99L,
            appId = "chat.app",
            appName = "微信",
            tagNames = listOf("回复消息"),
            reasonText = "回一条消息",
            requestedDurationMinutes = 2,
            requestedAt = requestedAt,
            grantedAt = requestedAt,
            expiresAt = requestedAt + 2 * 60_000L,
            endedAt = requestedAt + 10_000L,
            endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
        )

        val summary = UsageGuardReviewPolicy.summarize(
            records = listOf(record),
            now = requestedAt + 20_000L,
            zoneId = zoneId,
        )
        val widget = UsageGuardReviewPolicy.widgetSummary(summary)

        assertEquals(10, summary.totalUsedSeconds)
        assertEquals("累计授权时长 10 秒 · 高频 微信", widget.metric)
        assertEquals("主动终止", UsageGuardReviewPolicy.endReasonLabel(UsageGuardRecord.END_REASON_USER_TERMINATED))
    }

    @Test
    fun delayedExpiryDoesNotExtendTheGrantInDashboardOrWidgetTotals() {
        val grant = recordAt(10, "a", "Sample", emptyList(), 5, UsageGuardRecord.END_REASON_EXPIRED)
        val lateClose = grant.copy(endedAt = grant.grantedAt + 30 * 60_000L)

        assertEquals(300L, UsageGuardReviewPolicy.effectiveUsedSeconds(lateClose, at(11)))
        assertEquals(300L, UsageGuardReviewPolicy.summarize(listOf(lateClose), at(11), zoneId).totalUsedSeconds)
        assertEquals(120L, UsageGuardReviewPolicy.effectiveUsedSeconds(lateClose, grant.grantedAt + 120_000L))
        assertEquals(0L, UsageGuardReviewPolicy.effectiveUsedSeconds(lateClose, grant.grantedAt - 1L))
    }

    @Test
    fun missingExpiryDoesNotEraseARecordedGrantOrAnOngoingSpan() {
        val grant = recordAt(10, "a", "Sample", emptyList(), 5, UsageGuardRecord.END_REASON_USER_TERMINATED)
        val legacy = grant.copy(expiresAt = 0L, endedAt = grant.grantedAt + 10_000L)
        assertEquals(10L, UsageGuardReviewPolicy.effectiveUsedSeconds(legacy, at(11)))
        val active = legacy.copy(endedAt = 0L, endReason = UsageGuardRecord.END_REASON_ACTIVE)
        assertEquals(75L, UsageGuardReviewPolicy.effectiveUsedSeconds(active, grant.grantedAt + 75_000L))
    }

    private fun recordAt(
        hour: Int,
        appId: String,
        appName: String,
        tags: List<String>,
        minutes: Int,
        endReason: Int,
    ): UsageGuardRecord {
        val requestedAt = at(hour)
        return UsageGuardRecord(
            id = requestedAt,
            appId = appId,
            appName = appName,
            tagNames = tags,
            reasonText = "临时申请",
            requestedDurationMinutes = minutes,
            requestedAt = requestedAt,
            grantedAt = requestedAt,
            expiresAt = requestedAt + minutes * 60_000L,
            endedAt = requestedAt + minutes * 60_000L,
            endReason = endReason,
        )
    }

    private fun at(hour: Int): Long {
        return LocalDateTime.of(LocalDate.of(2026, 4, 9), java.time.LocalTime.of(hour, 0))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun grantSpansIncludeAbsenceAndAccumulateIndependentlyAcrossMidnight() {
        val grant = recordAt(10, "a", "Sample", emptyList(), 10, UsageGuardRecord.END_REASON_EXPIRED)
        assertEquals(600L, UsageGuardReviewPolicy.effectiveUsedSeconds(grant))
        val active = grant.copy(endedAt = 0, endReason = UsageGuardRecord.END_REASON_ACTIVE)
        assertEquals(0L, UsageGuardReviewPolicy.effectiveUsedSeconds(active, at(9)))
        assertEquals(120L, UsageGuardReviewPolicy.effectiveUsedSeconds(active, at(10) + 120_000))
        assertEquals(600L, UsageGuardReviewPolicy.effectiveUsedSeconds(active, at(11)))
        val late = recordAt(23, "b", "Sample", emptyList(), 90, UsageGuardRecord.END_REASON_EXPIRED)
        assertEquals(6600L, UsageGuardReviewPolicy.summarize(
            listOf(grant, grant.copy(appId = "c"), late), late.endedAt, zoneId,
        ).totalUsedSeconds)
    }

    @Test
    fun widgetRanksByAppIdEvenWhenNamesChangeOrCollide() {
        val first = recordAt(9, "a", "Sample", emptyList(), 2, UsageGuardRecord.END_REASON_EXPIRED)
        val summary = UsageGuardReviewPolicy.summarize(
            listOf(first, first.copy(appName = "Renamed"), first.copy(appId = "b")), at(10), zoneId,
        )
        assertEquals(listOf(2, 1), summary.topApps.map { it.count })
    }
}
