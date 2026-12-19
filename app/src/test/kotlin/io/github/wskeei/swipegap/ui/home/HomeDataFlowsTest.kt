package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.LocalDay
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HomeDataFlowsTest {
    private val start = LocalDay(LocalDate.ofEpochDay(0), ZoneOffset.UTC)

    @Test
    fun onlySelectedPageStartsSourcesAndBuildsItsSummary() = runBlocking {
        val days = MutableStateFlow(start)
        val retry = MutableStateFlow(0)
        val range = MutableStateFlow(Range.Today)
        var queries = 0
        var summaries = 0
        val brief = homeBriefs(days, retry, { _, _ ->
            queries++
            flowOf(0)
        }, { _, _ ->
            queries++
            flowOf(emptyList())
        })
        val dashboard = analyticsStates(days, range, retry) { selected, day ->
            dashboardStates(selected) {
                summaries++
                flowOf(HomeDashboardPolicy.summarize(
                    selected, day.date, day.zoneId, emptyList(), emptyList(),
                    emptyList(), emptyList(), emptyList(), 0L,
                ))
            }
        }
        val results = mutableListOf<HomeBrief>()
        fun home() = launch(Dispatchers.Unconfined) { brief.toList(results) }
        val first = home()
        assertEquals(2 to 0, queries to summaries)
        first.cancelAndJoin()
        range.value = Range.ThirtyDays
        val states = mutableListOf<DashboardState>()
        val analysis = launch(Dispatchers.Unconfined) { dashboard.toList(states) }
        assertEquals(Range.ThirtyDays, (states.last() as DashboardState.Ready).snapshot.range)
        assertEquals(2 to 1, queries to summaries)
        analysis.cancelAndJoin()
        val second = home()
        assertEquals(4 to 1, queries to summaries)
        days.value = start.copy(date = start.date.plusDays(1))
        assertEquals(6 to 1, queries to summaries)
        assertEquals(3, results.filterIsInstance<HomeBrief.Ready>().size)
        second.cancelAndJoin()
        assertEquals(0, days.subscriptionCount.value)
    }

    @Test
    fun retryAndZoneChangeRefreshTheWindowWithoutMappingFailureToZero() = runBlocking {
        val days = MutableStateFlow(start)
        val retry = MutableStateFlow(0)
        val bounds = mutableListOf<Pair<Long, Long>>()
        val states = mutableListOf<HomeBrief>()
        val job = launch(Dispatchers.Unconfined) {
            homeBriefs(days, retry, { from, to ->
                bounds.add(from to to)
                if (retry.value == 0) error("synthetic")
                flowOf(0)
            }, { _, _ -> flowOf(emptyList()) }).toList(states)
        }
        assertEquals(listOf(HomeBrief.Loading, HomeBrief.Error), states)
        retry.value++
        assertEquals(HomeBrief.Ready(0, 0, 0), states.last())
        days.value = start.copy(zoneId = ZoneOffset.ofHours(8))
        assertEquals(listOf(0L to 86_400_000L, 0L to 86_400_000L, -28_800_000L to 57_600_000L), bounds)
        job.cancelAndJoin()
    }
}
