package io.github.wskeei.swipegap.ui.home

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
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
import io.github.wskeei.swipegap.util.EMPTY_RULE_TIP
import io.github.wskeei.swipegap.util.UsageGuardHistoryPolicy
import io.github.wskeei.swipegap.util.UsageGuardReviewPolicy
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.getSubsStatus
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow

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
