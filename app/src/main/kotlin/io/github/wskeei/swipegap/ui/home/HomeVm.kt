package io.github.wskeei.swipegap.ui.home

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.store.actionCountFlow
import io.github.wskeei.swipegap.ui.LocalDay
import io.github.wskeei.swipegap.ui.localDayState
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.EMPTY_RULE_TIP
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.getSubsStatus
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import java.time.LocalDate
import java.time.ZoneId

// Day changes drive both pages. Re-entering Today must also refresh ongoing usage and retry
// a previously failed query, but switching to or between historical ranges needs no Today restart.
internal fun todayDashboardRefreshes(
    days: StateFlow<LocalDay>,
    range: StateFlow<DigitalSelfDisciplineReviewPolicy.Range>,
) = merge(
    days,
    range.drop(1).filter { it == DigitalSelfDisciplineReviewPolicy.Range.Today }.map { days.value },
)

private typealias Range = DigitalSelfDisciplineReviewPolicy.Range
private typealias Snapshot = HomeDashboardPolicy.HomeDashboardSnapshot

sealed interface DashboardState {
    data object Loading : DashboardState
    data class Ready(val snapshot: Snapshot) : DashboardState
    data class Error(val range: Range) : DashboardState

    fun forRange(range: Range): DashboardState = when (this) {
        Loading -> Loading
        is Ready -> if (snapshot.range == range) this else Loading
        is Error -> if (this.range == range) this else Loading
    }
}

internal fun dashboardStates(range: Range, source: () -> Flow<Snapshot>) = flow<DashboardState> {
    emit(DashboardState.Loading)
    emitAll(source().map { DashboardState.Ready(it) })
}.catch { emit(DashboardState.Error(range)) }

private fun <T> Flow<T>.optional(): Flow<T?> = map<T, T?> { it }.catch { emit(null) }

class HomeVm : BaseViewModel() {

    // Configuration changes can retain this ViewModel and its cached, formatted snapshot.
    private val languageTags = MutableStateFlow(java.util.Locale.getDefault().toLanguageTag())
    fun onLanguageChanged(tags: String) { languageTags.value = tags }

    val subsStatusFlow by lazy {
        combine(ruleSummaryFlow, actionCountFlow, languageTags) { ruleSummary, count, _ ->
            getSubsStatus(ruleSummary, count)
        }.stateInit(EMPTY_RULE_TIP)
    }

    private val todayFlow = localDayState(viewModelScope)
    private val reviewRepository by lazy { SelfControlIntervalRepository.fromDb() }

    val dashboardRangeFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.Range.Today)
    val dashboardTrendMetricFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO)
    val dashboardBreakdownTabFlow = MutableStateFlow(HomeDashboardPolicy.BreakdownTab.TopApps)

    fun updateDashboardRange(range: DigitalSelfDisciplineReviewPolicy.Range) {
        dashboardRangeFlow.value = range
    }

    fun updateDashboardTrendMetric(metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric) {
        dashboardTrendMetricFlow.value = metric
    }

    fun updateDashboardBreakdownTab(tab: HomeDashboardPolicy.BreakdownTab) {
        dashboardBreakdownTabFlow.value = tab
    }

    private val briefRetry = MutableStateFlow(0)
    private val analyticsRetry = MutableStateFlow(0)

    fun retryBrief() { briefRetry.value++ }

    fun retryDashboard(range: Range) {
        if (range == dashboardRangeFlow.value) analyticsRetry.value++
    }

    // Only the selected tab composes its content. Drop cached results on exit so
    // a new collector never starts with an old date, time zone or range.
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    internal val briefFlow = homeBriefs(
        days = todayDashboardRefreshes(todayFlow, dashboardRangeFlow),
        retry = briefRetry,
        requests = { start, end -> DbSet.usageGuardRecordDao.countRequests(start, end) },
        eventKinds = { start, end -> DbSet.selfControlAttemptDao.eventKinds(start, end) },
    ).flowOn(Dispatchers.Default).stateIn(viewModelScope, whileVisible, HomeBrief.Loading)

    val dashboardSnapshotFlow = analyticsStates(todayFlow, dashboardRangeFlow, analyticsRetry) { range, day ->
        observeDashboardSnapshot(range, day.date, day.zoneId)
    }.stateIn(viewModelScope, whileVisible, DashboardState.Loading)

    private fun observeDashboardSnapshot(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        today: LocalDate,
        zoneId: ZoneId,
    ) = dashboardStates(range) {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zoneId)
        val previousBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            range = range,
            today = today.minusDays(range.days),
            zoneId = zoneId,
        )
        val activityBundleFlow = combine(
            DbSet.actionLogDao.queryByCtimeRange(bounds.startAt, bounds.endAt).optional(),
            DbSet.appInstallLogDao.countByTimestampRange(bounds.startAt, bounds.endAt).optional(),
            appInfoMapFlow.optional(),
        ) { actionLogs, installCount, appInfoMap ->
            Triple(actionLogs, installCount, appInfoMap)
        }
        combine(
            reviewRepository.observeReviewSource(bounds.startAt, bounds.endAt),
            reviewRepository.observeReviewSource(previousBounds.startAt, previousBounds.endAt),
            DbSet.usageGuardRecordDao.queryByRequestedAtRange(bounds.startAt, bounds.endAt).optional(),
            activityBundleFlow,
            languageTags,
        ) { current, previous, records, (actionLogs, installCount, appInfoMap), _ ->
            HomeDashboardPolicy.summarize(
                range = range,
                today = today,
                zoneId = zoneId,
                currentUsageRows = current.usageRows,
                currentInterceptEvents = current.interceptEvents,
                previousUsageRows = previous.usageRows,
                previousInterceptEvents = previous.interceptEvents,
                currentUsageRecords = records,
                nowEpochMs = System.currentTimeMillis(),
                currentActionLogs = actionLogs,
                installEventCount = installCount,
                appNameResolver = { id -> appInfoMap?.get(id)?.name },
            )
        }.flowOn(Dispatchers.Default)
    }

    val showToastInputDlgFlow = MutableStateFlow(false)
    val showNotifTextInputDlgFlow = MutableStateFlow(false)
    val showToastSettingsDlgFlow = MutableStateFlow(false)
    val showA11yBlockDlgFlow = MutableStateFlow(false)
    val showBackupDlgFlow = MutableStateFlow(false)
    val showExportBackupDlgFlow = MutableStateFlow(false)
}
