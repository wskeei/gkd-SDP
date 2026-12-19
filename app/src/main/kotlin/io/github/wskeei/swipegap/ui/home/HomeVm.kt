package io.github.wskeei.swipegap.ui.home

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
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
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow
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

class HomeVm : BaseViewModel() {

    // Configuration changes can retain this ViewModel and its cached, formatted snapshot.
    private val languageTags = MutableStateFlow(java.util.Locale.getDefault().toLanguageTag())
    fun onLanguageChanged(tags: String) { languageTags.value = tags }

    val subsStatusFlow by lazy {
        combine(ruleSummaryFlow, actionCountFlow, languageTags) { ruleSummary, count, _ ->
            getSubsStatus(ruleSummary, count)
        }.stateInit(EMPTY_RULE_TIP)
    }

    val usedSubsItemCountFlow = usedSubsEntriesFlow.mapNew { it.size }

    private val todayFlow = localDayState(viewModelScope)
    private val reviewRepository by lazy { SelfControlIntervalRepository.fromDb() }

    val dashboardRangeFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.Range.Today)
    val dashboardTrendMetricFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO)
    val dashboardBreakdownTabFlow = MutableStateFlow(HomeDashboardPolicy.BreakdownTab.InterceptSources)

    fun updateDashboardRange(range: DigitalSelfDisciplineReviewPolicy.Range) {
        dashboardRangeFlow.value = range
    }

    fun updateDashboardTrendMetric(metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric) {
        dashboardTrendMetricFlow.value = metric
    }

    fun updateDashboardBreakdownTab(tab: HomeDashboardPolicy.BreakdownTab) {
        dashboardBreakdownTabFlow.value = tab
    }

    private fun emptyDashboardSnapshot(
        range: DigitalSelfDisciplineReviewPolicy.Range = DigitalSelfDisciplineReviewPolicy.Range.Today,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): HomeDashboardPolicy.HomeDashboardSnapshot = HomeDashboardPolicy.summarize(
        range = range,
        today = today,
        zoneId = zoneId,
        currentUsageRows = emptyList(),
        currentInterceptEvents = emptyList(),
        previousUsageRows = emptyList(),
        previousInterceptEvents = emptyList(),
        currentUsageRecords = emptyList(),
        nowEpochMs = System.currentTimeMillis(),
    )

    val todayDashboardSnapshotFlow = todayDashboardRefreshes(todayFlow, dashboardRangeFlow)
        .flatMapLatest { clock ->
            observeDashboardSnapshot(
                range = DigitalSelfDisciplineReviewPolicy.Range.Today,
                today = clock.date,
                zoneId = clock.zoneId,
            )
        }.stateInit(emptyDashboardSnapshot())

    val dashboardSnapshotFlow = dashboardRangeFlow.flatMapLatest { range ->
        if (range == DigitalSelfDisciplineReviewPolicy.Range.Today) {
            todayDashboardSnapshotFlow
        } else {
            todayFlow.flatMapLatest { clock ->
                observeDashboardSnapshot(range, clock.date, clock.zoneId)
            }
        }
    }.stateInit(todayDashboardSnapshotFlow.value)

    private fun observeDashboardSnapshot(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        today: LocalDate,
        zoneId: ZoneId,
    ) = run {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zoneId)
        val previousBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            range = range,
            today = today.minusDays(range.days),
            zoneId = zoneId,
        )
        val activityBundleFlow = combine(
            DbSet.actionLogDao.queryByCtimeRange(bounds.startAt, bounds.endAt),
            DbSet.appInstallLogDao.countByTimestampRange(bounds.startAt, bounds.endAt),
            appInfoMapFlow,
        ) { actionLogs, installCount, appInfoMap ->
            Triple(actionLogs, installCount, appInfoMap)
        }
        combine(
            reviewRepository.observeReviewSource(bounds.startAt, bounds.endAt),
            reviewRepository.observeReviewSource(previousBounds.startAt, previousBounds.endAt),
            DbSet.usageGuardRecordDao.queryByRequestedAtRange(bounds.startAt, bounds.endAt),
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
                appNameResolver = { id -> appInfoMap[id]?.name },
            )
        }.catch {
            emit(emptyDashboardSnapshot(range, today, zoneId))
        }.flowOn(Dispatchers.Default)
    }

    val showToastInputDlgFlow = MutableStateFlow(false)
    val showNotifTextInputDlgFlow = MutableStateFlow(false)
    val showToastSettingsDlgFlow = MutableStateFlow(false)
    val showA11yBlockDlgFlow = MutableStateFlow(false)
    val showBackupDlgFlow = MutableStateFlow(false)
    val showExportBackupDlgFlow = MutableStateFlow(false)
}
