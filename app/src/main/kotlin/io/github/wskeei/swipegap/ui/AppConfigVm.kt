package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flattenConcat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.data.AppRulePreset
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.ShowGroupState
import io.github.wskeei.swipegap.ui.component.getActualGroupChecked
import io.github.wskeei.swipegap.ui.component.toGroupState
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.asMutableStateFlow
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.RuleSortOption
import io.github.wskeei.swipegap.util.UsedSubsEntry
import io.github.wskeei.swipegap.util.collator
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.updateSubscription
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow


class AppConfigVm(val route: AppConfigRoute) : BaseViewModel() {
    val presets = AppRulePreset.forApp(route.appId)
    val ruleSortTypeFlow = storeFlow.mapNew {
        RuleSortOption.objects.findOption(it.appRuleSort)
    }
    val showDisabledRuleFlow = storeFlow.asMutableStateFlow(
        getter = { it.showDisabledRule },
        setter = {
            storeFlow.value.copy(showDisabledRule = it)
        }
    )

    private val usedSubsIdsFlow = subsItemsFlow.mapNew { list ->
        list.filter { it.enable }.map { it.id }.sorted()
    }

    private val appConfigsFlow = DbSet.appConfigDao.queryAppUsedList(route.appId).attachLoad()

    private val appUsedSubsIdsFlow = combine(usedSubsIdsFlow, appConfigsFlow) { ids, configs ->
        ids.filter {
            configs.find { c -> c.subsId == it }?.enable != false
        }
    }.stateInit(usedSubsIdsFlow.value)

    val localEnabledFlow = appUsedSubsIdsFlow.mapNew { LOCAL_SUBS_ID in it }

    fun installAppRulePreset(preset: AppRulePreset) {
        if (route.appId != preset.appId || !localEnabledFlow.value) return
        appScope.launchTry(Dispatchers.IO) {
            val source = app.assets.open(preset.asset).bufferedReader().use { it.readText() }
            updateSubscription {
                val local = checkNotNull(subsMapFlow.value[LOCAL_SUBS_ID]) { pagesText(R.string.i18n_pages_local_subscription_not_loaded_yet) }
                preset.install(local, source).takeUnless { it === local }
            }
        }
    }

    private val latestLogsFlow = ruleSortTypeFlow.map {
        if (it == RuleSortOption.ByActionTime) {
            DbSet.actionLogDao.queryLatestByAppId(route.appId)
        } else {
            flowOf(emptyList())
        }
    }.flattenConcat().attachLoad().stateInit(emptyList())

    val globalSubsConfigsFlow = DbSet.subsConfigDao.queryUsedGlobalConfig().attachLoad()
        .stateInit(null)

    val appSubsConfigsFlow = appUsedSubsIdsFlow.map {
        DbSet.subsConfigDao.queryAppConfig(it, route.appId)
    }.flattenConcat().attachLoad()
        .stateInit(null)

    val categoryConfigsFlow = appUsedSubsIdsFlow.map {
        DbSet.categoryConfigDao.queryBySubsIds(it)
    }.flattenConcat().attachLoad()
        .stateInit(null)

    private val temp1ListFlow = combine(
        appUsedSubsIdsFlow,
        usedSubsEntriesFlow,
        globalSubsConfigsFlow,
    ) { usedSubsIds, list, configs ->
        if (configs == null) return@combine emptyList()
        list.map { e ->
            val globalGroups = e.subscription.globalGroups
                .filter { g -> configs.find { it.subsId == e.subsItem.id && it.groupKey == g.key }?.enable != false }
            val appGroups = if (usedSubsIds.contains(e.subsItem.id)) {
                e.subscription.getAppGroups(route.appId)
            } else {
                emptyList()
            }
            e to (globalGroups + appGroups)
        }.filter { it.second.isNotEmpty() }
    }.stateInit(emptyList())

    private val checkedGroupSetFlow = combine(
        temp1ListFlow,
        globalSubsConfigsFlow,
        categoryConfigsFlow,
        appSubsConfigsFlow,
    ) { list, globalSubsConfigs, categoryConfigs, appSubsConfigs ->
        if (globalSubsConfigs == null || categoryConfigs == null || appSubsConfigs == null) {
            return@combine emptySet()
        }
        val checkedSet = mutableSetOf<Triple<Long, Int, Int>>()
        list.forEach { (entry, groups) ->
            groups.forEach { group ->
                val subsConfig = when (group) {
                    is RawSubscription.RawAppGroup -> appSubsConfigs
                    is RawSubscription.RawGlobalGroup -> globalSubsConfigs
                }.find { it.subsId == entry.subsItem.id && it.groupKey == group.key }
                val category = when (group) {
                    is RawSubscription.RawAppGroup -> entry.subscription.getCategory(group.name)
                    is RawSubscription.RawGlobalGroup -> null
                }
                val categoryConfig = if (category != null) {
                    categoryConfigs.find { it.subsId == entry.subsItem.id && it.categoryKey == category.key }
                } else {
                    null
                }
                val checked = getActualGroupChecked(
                    subs = entry.subscription,
                    group = group,
                    appId = route.appId,
                    subsConfig = subsConfig,
                    categoryConfig = categoryConfig,
                ) && (group !is RawSubscription.RawGlobalGroup || subsConfig?.enable != false)
                if (checked) {
                    checkedSet.add(Triple(entry.subsItem.id, group.groupType, group.key))
                }
            }
        }
        checkedSet
    }.stateInit(emptySet())

    private val actualCheckedGroupSetFlow =
        MutableStateFlow<Set<Triple<Long, Int, Int>>>(emptySet())

    init {
        showDisabledRuleFlow.launchOnChange {
            actualCheckedGroupSetFlow.value = checkedGroupSetFlow.value
        }
        viewModelScope.launch {
            combine(checkedGroupSetFlow, firstLoadingFlow) { a, first -> first to a }
                .collect { (first, a) ->
                    if (!first) {
                        actualCheckedGroupSetFlow.update { b -> a + b }
                    }
                }
        }
    }

    private val temp2ListFlow = combine(
        temp1ListFlow,
        showDisabledRuleFlow,
        actualCheckedGroupSetFlow,
    ) { list, showDisabledRule, checkedSet ->
        if (showDisabledRule) {
            list
        } else {
            val newList = mutableListOf<Pair<UsedSubsEntry, List<RawSubscription.RawGroupProps>>>()
            list.forEach { (entry, groups) ->
                val newGroups = groups.filter { g ->
                    checkedSet.contains(Triple(entry.subsItem.id, g.groupType, g.key)) ||
                        (entry.subsItem.id == LOCAL_SUBS_ID &&
                            presets.any { it.isPreset(g) })
                }
                if (newGroups.isNotEmpty()) {
                    newList.add(entry to newGroups)
                }
            }
            newList
        }
    }.stateInit(emptyList())

    val subsPairsFlow = combine(
        temp2ListFlow,
        latestLogsFlow,
        ruleSortTypeFlow
    ) { list, logs, sortType ->
        when (sortType) {
            RuleSortOption.ByDefault -> list
            RuleSortOption.ByRuleName -> list.map { e ->
                e.first to e.second.sortedWith { a, b ->
                    collator.compare(
                        a.name,
                        b.name
                    )
                }
            }

            RuleSortOption.ByActionTime -> list.map { e ->
                e.first to e.second.sortedBy { a ->
                    -(logs.find { c ->
                        c.subsId == e.first.subsItem.id && c.groupType == a.groupType && c.groupKey == a.key
                    }?.id ?: 0)
                }
            }
        }
    }.combine(firstLoadingFlow) { list, firstLoading ->
        if (firstLoading) {
            emptyList()
        } else {
            list
        }
    }.stateInit(emptyList())

    val groupSizeFlow = subsPairsFlow.mapNew { list ->
        list.sumOf { it.second.size }
    }

    val isSelectedModeFlow = MutableStateFlow(false)
    val selectedDataSetFlow = MutableStateFlow(emptySet<ShowGroupState>())

    private fun getAllSelectedDataSet() = subsPairsFlow.value.flatMap { e ->
        e.second.map { g ->
            g.toGroupState(subsId = e.first.subsItem.id, appId = route.appId)
        }
    }.toSet()

    fun selectAll() {
        selectedDataSetFlow.value = getAllSelectedDataSet()
    }

    fun invertSelect() {
        selectedDataSetFlow.value = getAllSelectedDataSet() - selectedDataSetFlow.value
    }

    val focusGroupFlow = route.focusLog?.let {
        MutableStateFlow<Triple<Long, String?, Int>?>(
            Triple(
                it.subsId,
                if (it.groupType == SubsConfig.AppGroupType) it.appId else null,
                it.groupKey,
            )
        )
    }

    init {
        viewModelScope.launch {
            appUsedSubsIdsFlow.collect {
                LogUtils.d(it)
            }
        }
    }

}
