package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.LocalDay
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

internal fun homeBriefs(
    days: Flow<LocalDay>,
    retry: Flow<Int>,
    requests: (Long, Long) -> Flow<Int>,
    eventKinds: (Long, Long) -> Flow<List<Int>>,
): Flow<HomeBrief> = days.combine(retry) { day, _ -> day }.flatMapLatest { day ->
    flow<HomeBrief> {
        emit(HomeBrief.Loading)
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(Range.Today, day.date, day.zoneId)
        combine(
            requests(bounds.startAt, bounds.endAt),
            eventKinds(bounds.startAt, bounds.endAt),
        ) { count, kinds -> HomeBrief.fromCounts(count, kinds) }.collect { emit(it) }
    }.catch { emit(HomeBrief.Error) }
}

internal fun analyticsStates(
    days: Flow<LocalDay>,
    selection: Flow<Range>,
    retry: Flow<Int>,
    source: (Range, LocalDay) -> Flow<DashboardState>,
): Flow<DashboardState> = combine(days, selection, retry) { day, range, _ ->
    range to day
}.flatMapLatest { (range, day) -> source(range, day) }
