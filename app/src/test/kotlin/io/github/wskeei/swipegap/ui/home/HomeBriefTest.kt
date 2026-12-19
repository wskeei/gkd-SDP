package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HomeBriefTest {
    @Test
    fun countsMatchTodayAndExcludeUnknownEventsAndNextMidnight() {
        val kinds = listOf(
            SelfControlAttempt.KIND_APP_BLOCKER,
            SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            SelfControlAttempt.KIND_URL_INTERCEPT,
            SelfControlAttempt.KIND_FOCUS_INTERCEPT,
            999,
        )
        val events = kinds.mapIndexed { index, kind ->
            SelfControlAttemptEvent(index.toLong(), "sample", kind, "sample", "Sample", 0L, null)
        }
        val rows = listOf(0L, 86_399_999L, 86_400_000L).map {
            UsageReviewRow(it, "sample", "Sample", emptyList(), 1, it, 0, null)
        }
        val snapshot = HomeDashboardPolicy.summarize(
            Range.Today, LocalDate.ofEpochDay(0), ZoneOffset.UTC, rows,
            events + events.first().copy(occurredAt = 86_400_000L),
            emptyList(), emptyList(), emptyList(), 86_399_999L,
        )
        val expected = HomeBrief.Ready(2, 1, 3)
        assertEquals(expected, HomeBrief.fromSnapshot(snapshot))
        assertEquals(expected, HomeBrief.fromCounts(2, kinds))
        assertEquals(HomeBrief.Ready(0, 0, 0), HomeBrief.fromCounts(0, emptyList()))
    }
}
