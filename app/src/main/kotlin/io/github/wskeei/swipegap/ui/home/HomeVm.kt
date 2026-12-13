package io.github.wskeei.swipegap.ui.home

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.store.actionCountFlow
import io.github.wskeei.swipegap.store.blockMatchAppListFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.localDayState
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.asMutableStateFlow
import io.github.wskeei.swipegap.ui.share.useAppFilter
import io.github.wskeei.swipegap.util.AppSortOption
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.EMPTY_RULE_TIP
import io.github.wskeei.swipegap.util.FocusLockUtils
import io.github.wskeei.swipegap.util.UsageGuardHistoryPolicy
import io.github.wskeei.swipegap.util.UsageGuardReviewPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.getSubsStatus
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow
import java.time.LocalDate
import java.time.ZoneId

data class DigitalSelfDisciplineTodaySummary(
    val requestCount: Int,
    val interceptCount: Int,
)

class HomeVm : BaseViewModel() {

    val subsStatusFlow by lazy {
        combine(ruleSummaryFlow, actionCountFlow) { ruleSummary, count ->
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

    val dashboardSnapshotFlow = combine(
        dashboardRangeFlow,
        todayFlow,
    ) { range, clock ->
        range to clock
    }.flatMapLatest { (range, clock) ->
        observeDashboardSnapshot(range, clock.date, clock.zoneId)
    }.stateInit(emptyDashboardSnapshot())

    val todayDashboardSnapshotFlow = todayFlow.flatMapLatest { clock ->
        observeDashboardSnapshot(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = clock.date,
            zoneId = clock.zoneId,
        )
    }.stateInit(emptyDashboardSnapshot())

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
        ) { current, previous, records, (actionLogs, installCount, appInfoMap) ->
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
        }
    }

    val activeLockCountFlow = combine(
        ruleSummaryFlow,
        FocusLockUtils.allConstraintsFlow,
    ) { summary, constraints ->
        val now = System.currentTimeMillis()
        val activeConstraints = constraints.filter { it.lockEndTime > now }
        fun locked(subsId: Long, appId: String?, groupKey: Int): Boolean {
            return activeConstraints.any {
                when (it.targetType) {
                    ConstraintConfig.TYPE_SUBSCRIPTION -> it.subsId == subsId
                    ConstraintConfig.TYPE_APP -> appId != null && it.subsId == subsId && it.appId == appId
                    ConstraintConfig.TYPE_RULE_GROUP ->
                        it.subsId == subsId && it.appId == appId && it.groupKey == groupKey
                    else -> false
                }
            }
        }
        summary.globalGroups.count { locked(it.subsItem.id, null, it.group.key) } +
            summary.appIdToAllGroups.values.flatten().count {
                locked(it.subsItem.id, it.appId, it.group.key)
            }
    }.stateInit(0)

    val usageGuardReviewSummaryFlow = todayFlow.flatMapLatest { clock ->
        val usageGuardTodayRange = UsageGuardHistoryPolicy.dayRange(clock.date, clock.zoneId)
        DbSet.usageGuardRecordDao
            .queryByRequestedAtRange(usageGuardTodayRange.first, usageGuardTodayRange.second)
            .map { records -> UsageGuardReviewPolicy.summarize(records) }
            .catch { emit(UsageGuardReviewPolicy.summarize(emptyList())) }
    }
        .stateInit(UsageGuardReviewPolicy.summarize(emptyList()))

    val digitalSelfDisciplineTodaySummaryFlow = todayFlow.flatMapLatest { clock ->
        val bounds = UsageGuardHistoryPolicy.dayRange(clock.date, clock.zoneId)
        SelfControlIntervalRepository.fromDb()
            .observeReviewSource(bounds.first, bounds.second)
            .map { source ->
                DigitalSelfDisciplineTodaySummary(
                    requestCount = source.usageRows.count {
                        it.requestedAt >= bounds.first && it.requestedAt < bounds.second
                    },
                    interceptCount = source.interceptEvents.count {
                        SelfControlAttempt.isInterceptKind(it.eventKind) &&
                            it.occurredAt >= bounds.first && it.occurredAt < bounds.second
                    },
                )
            }
            .catch { emit(DigitalSelfDisciplineTodaySummary(0, 0)) }
    }.stateInit(DigitalSelfDisciplineTodaySummary(0, 0))

    val sortTypeFlow = storeFlow.asMutableStateFlow(
        getter = { AppSortOption.objects.findOption(it.appSort) },
        setter = {
            storeFlow.value.copy(appSort = it.value)
        }
    )
    val showBlockAppFlow = storeFlow.asMutableStateFlow(
        getter = { it.showBlockApp },
        setter = {
            storeFlow.value.copy(showBlockApp = it)
        }
    )
    val appGroupTypeFlow = storeFlow.asMutableStateFlow(
        getter = { it.appGroupType },
        setter = {
            storeFlow.value.copy(appGroupType = it)
        }
    )

    val editWhiteListModeFlow = MutableStateFlow(false)
    val blockAppListFlow = MutableStateFlow(blockMatchAppListFlow.value).also { stateFlow ->
        combine(blockMatchAppListFlow, editWhiteListModeFlow) { it }.launchCollect {
            if (!editWhiteListModeFlow.value) {
                stateFlow.value = blockMatchAppListFlow.value
            }
        }
    }

    val appFilter = useAppFilter(
        appGroupTypeFlow = appGroupTypeFlow,
        sortTypeFlow = sortTypeFlow,
        showBlockAppFlow = showBlockAppFlow,
        blockAppListFlow = blockAppListFlow,
    )
    val searchStrFlow = appFilter.searchStrFlow

    val showSearchBarFlow = MutableStateFlow(false).apply {
        launchCollect {
            if (!it) {
                searchStrFlow.value = ""
            }
        }
    }
    val appInfosFlow = appFilter.appListFlow

    val showToastInputDlgFlow = MutableStateFlow(false)
    val showNotifTextInputDlgFlow = MutableStateFlow(false)
    val showToastSettingsDlgFlow = MutableStateFlow(false)
    val showA11yBlockDlgFlow = MutableStateFlow(false)
    val showBackupDlgFlow = MutableStateFlow(false)
    val showExportBackupDlgFlow = MutableStateFlow(false)
}
