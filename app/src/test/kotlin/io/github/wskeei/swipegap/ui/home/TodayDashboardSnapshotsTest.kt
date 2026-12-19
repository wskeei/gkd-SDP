package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.LocalDay
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

    @Test
    fun failedQueryCanBeResubscribedAndOnlyReadyCanBeEmpty() = runBlocking {
        var attempts = 0
        val query = dashboardStates(Range.ThirtyDays) {
            if (++attempts == 1) error("previous period")
            flowOf(HomeDashboardPolicy.summarize(
                Range.ThirtyDays, LocalDate.ofEpochDay(0), ZoneOffset.UTC,
                emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), 0L,
            ))
        }
        assertEquals(listOf(DashboardState.Loading, DashboardState.Error(Range.ThirtyDays)), query.toList())
        val ready = query.toList().last() as DashboardState.Ready
        assertEquals(true, ready.snapshot.isEmpty)
        assertEquals(DashboardState.Loading, ready.forRange(Range.Today))
        assertEquals(ready, ready.forRange(Range.ThirtyDays))
    }

    @Test
    fun switchingRangesCancelsTheOldQueryAndRetryResubscribesInPlace() = runBlocking {
        val selection = MutableStateFlow(Range.Today to 0)
        val states = mutableListOf<DashboardState>()
        var cancelled = false
        val job = launch(Dispatchers.Unconfined) {
            selection.flatMapLatest { (range, retry) ->
                dashboardStates(range) {
                    flow {
                        if (range == Range.Today) {
                            try {
                                kotlinx.coroutines.awaitCancellation()
                            } finally {
                                cancelled = true
                            }
                        }
                        if (retry == 0) error("previous period failed")
                        emit(HomeDashboardPolicy.summarize(
                            range, LocalDate.ofEpochDay(0), ZoneOffset.UTC,
                            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), 0L,
                        ))
                    }
                }
            }.toList(states)
        }
        selection.value = Range.ThirtyDays to 0
        assertEquals(true, cancelled)
        assertEquals(DashboardState.Error(Range.ThirtyDays), states.last())
        selection.value = Range.ThirtyDays to 1
        assertEquals(Range.ThirtyDays, (states.last() as DashboardState.Ready).snapshot.range)
        selection.value = Range.Today to 0
        assertEquals(DashboardState.Loading, states.last())
        job.cancelAndJoin()
    }
}
