package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.ReviewMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsFocusTest {
    private val date = LocalDate.of(2026, 12, 13)
    private val zone = ZoneId.of("Asia/Shanghai")
    private val start = date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun usage(gap: Long?, daysAgo: Long = 0) = UsageReviewRow(
        id = daysAgo,
        appId = "com.example.app",
        appName = "示例",
        tagNames = emptyList(),
        requestedDurationMinutes = 5,
        requestedAt = start - daysAgo * 86_400_000L,
        endReason = 1,
        requestGapMs = gap,
    )

    private fun event(hour: Int, label: String = "示例", gap: Long? = null) = SelfControlAttemptEvent(
        eventKey = "app:key",
        eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
        subjectId = "com.example.app",
        subjectLabel = label,
        occurredAt = start + hour * 3_600_000L,
        intervalMs = gap,
    )

    private fun summarize(
        range: Range = Range.Today,
        requests: List<UsageReviewRow> = emptyList(),
        previous: List<UsageReviewRow> = emptyList(),
        events: List<SelfControlAttemptEvent> = emptyList(),
    ) = HomeDashboardPolicy.summarize(
        range, date, zone, requests, events, previous, emptyList(), emptyList(), start + 86_399_999L,
    )

    @Test
    fun distinguishEmptyMissingAndRealZero() {
        val empty = summarize()
        assertEquals("暂无记录", empty.focusOptions().first().value)
        assertEquals(-1, peakIndex(empty.barColumns))
        assertNull(empty.topTargetDescription())
        assertEquals("5分钟", summarize(requests = listOf(usage(null))).focusOptions().first().value)
        val zero = summarize(requests = listOf(usage(0)))
        assertEquals("0秒", zero.focusOptions().first().value)
        assertEquals("上期无可比样本", zero.focusOptions().first().context)
    }

    @Test
    fun compareAbsoluteIntervalsToMatchingPeriodEvenWhenPreviousIsZero() {
        for (range in Range.entries) {
            val current = summarize(range, listOf(usage(60_000)), listOf(usage(0, range.days)))
            assertTrue(current.focusOptions().first().context.endsWith("+1分 00秒"))
            assertFalse(current.focusOptions().first().context.contains('%'))
            val flat = summarize(range, listOf(usage(60_000)), listOf(usage(60_000, range.days)))
            assertTrue(flat.focusOptions().first().context.endsWith("持平"))
            val shorter = summarize(range, listOf(usage(1_000)), listOf(usage(2_000, range.days)))
            assertTrue(shorter.focusOptions().first().context.endsWith("-1秒"))
        }
    }

    @Test
    fun fallbackToInterceptAndDistinguishTiesFromUniquePeaks() {
        val morning = event(9, gap = 30_000)
        val night = event(22)
        val tied = summarize(events = listOf(morning, night))
        assertEquals("30秒", tied.focusOptions().first().value)
        assertEquals("平均拦截间隔", tied.focusOptions().first().label)
        assertTrue(tied.peakDescription().contains("并列"))
        val peak = summarize(events = listOf(morning, night, event(23)))
        assertEquals(5, peakIndex(peak.barColumns))
        assertEquals("夜间拦截最多 · 2 次", peak.peakDescription())
        val monthly = summarize(range = Range.ThirtyDays, events = listOf(morning))
        assertTrue(monthly.peakDescription().startsWith(monthly.barColumns.last().fullLabel))
    }

    @Test
    fun onlyValidMetricsAreAvailableToRotateAndTieNamesStayExplicit() {
        val requests = listOf(usage(60_000))
        val noIntervals = summarize(events = listOf(event(7)))
        assertNull(noIntervals.focusOptions().single().metric)
        val requestsOnly = summarize(requests = requests)
        assertEquals(
            listOf(ReviewMetric.USAGE_GAP, ReviewMetric.USAGE_RATIO),
            requestsOnly.focusOptions().map { it.metric },
        )
        assertEquals("凌晨申请最多 · 1 次", requestsOnly.peakDescription())
        val both = summarize(requests = requests, events = listOf(event(7, gap = 30_000), event(22)))
        assertTrue(both.focusOptions().mapNotNull { it.metric }.containsAll(ReviewMetric.entries))
        assertEquals("上午、夜间拦截并列最多 · 各 1 次", both.peakDescription())
    }

    @Test
    fun cancellationsAreNotInterceptionsOrUsage() {
        val cancel = event(9).copy(eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED)
        val only = summarize(events = listOf(cancel))
        assertFalse(only.isEmpty)
        assertEquals("放弃打开", only.focusOptions().single().label)
        assertEquals(-1, peakIndex(only.barColumns))
        assertNull(only.topTargetDescription())
    }

    @Test
    fun neverPromoteAggregateTiesOrIdentifiersToTopTarget() {
        val tied = summarize(events = listOf(event(0), event(1), event(2, "阅读"), event(3, "阅读")))
        assertNull(tied.topTargetDescription())
        val raw = event(5, "https://private.example")
        assertNull(summarize(events = listOf(raw, raw)).topTargetDescription())
        val many = List(12) { event(it, "目标$it") } + List(3) { event(it, "示例") }
        val all = summarize(events = many)
        assertTrue(all.topAppSlices.last().count > all.topAppSlices.first().count)
        assertEquals("示例 · 拦截和申请共 3 次，占 20.0%", all.topTargetDescription())
    }
}
