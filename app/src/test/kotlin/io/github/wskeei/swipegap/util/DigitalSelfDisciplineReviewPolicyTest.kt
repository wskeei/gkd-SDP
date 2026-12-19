package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageReviewRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DigitalSelfDisciplineReviewPolicyTest {
    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun rangeBoundsUseNaturalDaysAndPreviousPeriod() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
            LocalDate.of(2026, 8, 4),
            shanghai,
        )

        assertEquals(LocalDate.of(2026, 7, 29), bounds.startDate)
        assertEquals(LocalDate.of(2026, 8, 5), bounds.endDateExclusive)
        assertEquals(LocalDate.of(2026, 7, 22), bounds.previousStartDate)
        assertEquals(LocalDate.of(2026, 7, 29), bounds.previousEndDateExclusive)
        assertTrue(bounds.startAt < bounds.endAt)
    }

    @Test
    fun dstBoundaryStillUsesZoneStartOfDay() {
        val zone = ZoneId.of("America/New_York")
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today,
            LocalDate.of(2026, 3, 8),
            zone,
        )
        val next = LocalDate.of(2026, 3, 9).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(next, bounds.endAt)
        assertEquals(23L * 60L * 60L * 1_000L, bounds.endAt - bounds.startAt)
    }

    @Test
    fun usageSummarySeparatesCoverageAndCalculatesAverageRatio() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today,
            LocalDate.of(2026, 8, 4),
            shanghai,
        )
        val rows = (0 until 8).map { index ->
            row(
                id = index.toLong() + 1L,
                appId = if (index < 6) "target" else "other",
                requestedAt = bounds.startAt + (index + 1L) * 60_000L,
                gapMs = if (index < 6) {
                    if (index % 2 == 0) 120L * 60_000L else 60L * 60_000L
                } else {
                    null
                },
                durationMinutes = if (index % 2 == 0) 30 else 60,
                tags = if (index % 2 == 0) listOf("学习") else listOf("其他"),
            )
        }

        val summary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = rows,
            events = emptyList(),
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = shanghai,
        )

        assertEquals(8, summary.coverage.eventCount)
        assertEquals(6, summary.coverage.validIntervalCount)
        assertEquals(6, summary.coverage.validRatioCount)
        assertEquals(2, summary.coverage.excludedIntervalCount)
        assertEquals(2, summary.coverage.excludedRatioCount)
        assertEquals(2.5, requireNotNull(summary.ratioStats).average!!, 0.0001)
        assertEquals(8, summary.recentIntervals.size)
        assertTrue(summary.usageDetails!!.tagBreakdown.isNotEmpty())
        assertEquals(8, summary.usageDetails.appBreakdown.sumOf { it.count })
    }

    @Test
    fun usageDurationTotalsUseLongAndDoNotOverflow() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today,
            LocalDate.of(2026, 8, 4),
            shanghai,
        )
        val rows = listOf(
            row(1L, "target", bounds.startAt + 1_000L, 0L, Int.MAX_VALUE),
            row(2L, "target", bounds.startAt + 2_000L, null, Int.MAX_VALUE),
        )
        val summary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = rows,
            events = emptyList(),
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
        )

        assertEquals(2L * Int.MAX_VALUE.toLong(), summary.usageDetails!!.totalRequestedMinutes)
    }

    @Test
    fun interceptFilterKeepsRatioEmptyAndMissingDatesMissing() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
            LocalDate.of(2026, 8, 4),
            shanghai,
        )
        val events = listOf(
            event(1, "app_blocker:a", SelfControlAttempt.KIND_APP_BLOCKER, bounds.startAt + 1_000L, null),
            event(2, "app_blocker:a", SelfControlAttempt.KIND_APP_BLOCKER, bounds.startAt + 2_000L, 1_000L),
            event(3, "url_intercept:7", SelfControlAttempt.KIND_URL_INTERCEPT, bounds.startAt + 3_000L, 2_000L),
        )
        val summary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = emptyList(),
            events = events,
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.AppBlocker,
            zoneId = shanghai,
        )

        assertEquals(2, summary.coverage.eventCount)
        assertEquals(1, summary.coverage.validIntervalCount)
        assertEquals(0, summary.coverage.validRatioCount)
        assertNull(summary.ratioStats)
        assertEquals(1, summary.intervalStats.sampleCount)
        assertEquals(1_000L, summary.intervalStats.averageMs)
        assertEquals(listOf(2, 0, 0, 0, 0, 0, 0), summary.dailyBuckets.map { it.eventCount })
    }

    @Test
    fun nonPositiveDurationIsExcludedFromRatioButNotIntervalCoverage() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today,
            LocalDate.of(2026, 8, 4),
            shanghai,
        )
        val rows = listOf(
            row(1L, "app", bounds.startAt + 1_000L, 60_000L, 30),
            row(2L, "app", bounds.startAt + 2_000L, 60_000L, 0),
            row(3L, "app", bounds.startAt + 3_000L, 60_000L, -5),
        )
        val summary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = rows,
            events = emptyList(),
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = shanghai,
        )

        assertEquals(3, summary.coverage.eventCount)
        assertEquals(3, summary.coverage.validIntervalCount)
        assertEquals(1, summary.coverage.validRatioCount)
        assertEquals(0, summary.coverage.excludedIntervalCount)
        assertEquals(2, summary.coverage.excludedRatioCount)
    }

    @Test
    fun rankingsMergeLabelsByStableKeyAndChooseDeterministicLabel() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today,
            LocalDate.of(2026, 8, 4),
            shanghai,
        )
        val rows = listOf(
            row(1L, "same.app", bounds.startAt + 1_000L, 60_000L, 30).copy(appName = "Z 名称"),
            row(2L, "same.app", bounds.startAt + 2_000L, 60_000L, 30).copy(appName = "A 名称"),
        )
        val usage = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = rows,
            events = emptyList(),
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = shanghai,
        )
        assertEquals(1, usage.usageDetails!!.appBreakdown.size)
        assertEquals(2, usage.usageDetails.appBreakdown.single().count)
        assertEquals("A 名称", usage.usageDetails.appBreakdown.single().label)

        val events = listOf(
            event(1L, "stable-rule", SelfControlAttempt.KIND_SELECTOR_INTERCEPT, bounds.startAt + 1_000L, 1_000L)
                .copy(subjectLabel = "Z 规则"),
            event(2L, "stable-rule", SelfControlAttempt.KIND_SELECTOR_INTERCEPT, bounds.startAt + 2_000L, 1_000L)
                .copy(subjectLabel = "A 规则"),
        )
        val intercept = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = emptyList(),
            events = events,
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = shanghai,
        )
        assertEquals(1, intercept.rankedTargets.size)
        assertEquals(2, intercept.rankedTargets.single().count)
        assertEquals("A 规则", intercept.rankedTargets.single().label)
    }

    @Test
    fun comparisonReportsExactDifferenceWithSmallSamples() {
        val current = SelfControlIntervalPolicy.statsFor(listOf(10L, 20L))
        val previous = SelfControlIntervalPolicy.statsFor(listOf(30L, 40L))

        val comparison = DigitalSelfDisciplineReviewPolicy.compare(current, previous)

        assertEquals(2, comparison.currentSampleCount)
        assertEquals(2, comparison.previousSampleCount)
        assertEquals(-20.0, comparison.metricDelta!!, 0.0001)
        assertEquals(-20L, comparison.deltaAverageMs)
        assertTrue(comparison.message.contains("低"))
    }

    private fun row(
        id: Long,
        appId: String,
        requestedAt: Long,
        gapMs: Long?,
        durationMinutes: Int,
        tags: List<String> = emptyList(),
    ) = UsageReviewRow(
        id = id,
        appId = appId,
        appName = appId,
        tagNames = tags,
        requestedDurationMinutes = durationMinutes,
        requestedAt = requestedAt,
        endReason = 5,
        requestGapMs = gapMs,
    )

    private fun event(
        id: Long,
        key: String,
        kind: Int,
        at: Long,
        interval: Long?,
    ) = SelfControlAttemptEvent(
        id = id,
        eventKey = key,
        eventKind = kind,
        subjectId = key,
        subjectLabel = key,
        occurredAt = at,
        intervalMs = interval,
    )

    @Test
    fun meanOfRatiosAndEndedSharesExcludeUnknownAndActiveRespectively() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today, LocalDate.of(2026, 8, 4), shanghai)
        val result = DigitalSelfDisciplineReviewPolicy.summarize(
            listOf(row(1, "a", bounds.startAt, 600000, 5), row(2, "b", bounds.startAt, 3600000, 10),
                row(3, "c", bounds.startAt, null, 5).copy(endReason = 0)),
            emptyList(), bounds, DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest,
            DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All)
        assertEquals(4.0, result.ratioStats!!.average!!, 0.001)
        assertEquals(2, result.coverage.validRatioCount)
        assertEquals(3, result.eventCount)
        assertEquals(1, result.usageDetails!!.activeCount)
        assertEquals(1.0, result.usageDetails.endReasonBreakdown.single().share, 0.001)
    }
}
