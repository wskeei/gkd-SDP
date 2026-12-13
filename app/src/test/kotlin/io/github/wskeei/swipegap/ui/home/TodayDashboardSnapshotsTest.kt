package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.LocalDay
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TodayDashboardSnapshotsTest {
    @Test
    fun todayRefreshesOnDayChangesAndReentryButNotWhenBrowsingHistory() = runBlocking {
        val start = LocalDay(LocalDate.ofEpochDay(0), ZoneOffset.UTC)
        val midnight = start.copy(date = start.date.plusDays(1))
        val east = midnight.copy(zoneId = ZoneOffset.ofHours(8))
        val days = MutableStateFlow(start)
        val range = MutableStateFlow(Range.Today)
        val requests = mutableListOf<LocalDay>()
        val job = launch(Dispatchers.Unconfined) {
            todayDashboardRefreshes(days, range).toList(requests)
        }

        range.value = Range.SevenDays
        range.value = Range.ThirtyDays
        days.value = midnight
        days.value = east
        range.value = Range.Today
        days.value = start
        job.cancelAndJoin()

        assertEquals(listOf(start, midnight, east, east, start), requests)
        assertEquals(0, days.subscriptionCount.value)
        assertEquals(0, range.subscriptionCount.value)
    }
}
