package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.ui.builtInRulePreset

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.pagesText

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import io.github.wskeei.swipegap.MainViewModel
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.data.ExcludeData
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.getGlobalGroupChecked
import io.github.wskeei.swipegap.ui.SubsGlobalGroupExcludeRoute
import io.github.wskeei.swipegap.ui.UpsertRuleGroupRoute
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.getGroupEnable
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubscription

data class ShowGroupState(
    val subsId: Long,
    val appId: String? = null,
    val groupKey: Int? = null,
    val pageAppId: String? = null,
    val addAppRule: Boolean = false,
) {
    val groupType: Int
        get() = if (appId != null) {
            SubsConfig.AppGroupType
        } else {
            SubsConfig.GlobalGroupType
        }

    suspend fun querySubsConfig(): SubsConfig? {
        groupKey ?: error("require groupKey")
        return if (groupType == SubsConfig.AppGroupType) {
            appId ?: error("require appId")
            DbSet.subsConfigDao.queryAppGroupTypeConfig(subsId, appId, groupKey).first()
        } else {
            DbSet.subsConfigDao.queryGlobalGroupTypeConfig(subsId, groupKey).first()
        }
    }

    suspend fun queryCategoryConfig(): CategoryConfig? {
        groupKey ?: error("require groupKey")
        val subs = subsMapFlow.value[subsId] ?: error("require subs")
        val group = if (groupType == SubsConfig.AppGroupType) {
            subs.apps.find { it.id == appId }?.groups
        } else {
            subs.globalGroups
        }?.find { it.key == groupKey } ?: error("require group")
        val category = subs.getCategory(group.name) ?: return null
        return DbSet.categoryConfigDao.queryCategoryConfig(subsId, category.key).first()
    }
}

fun RawSubscription.RawGroupProps.toGroupState(
    subsId: Long,
    appId: String? = null,
) = when (this) {
    is RawSubscription.RawAppGroup -> ShowGroupState(
        subsId = subsId,
        appId = appId ?: error("require appId"),
        groupKey = key,
        pageAppId = appId,
    )

    is RawSubscription.RawGlobalGroup -> ShowGroupState(
        subsId = subsId,
        groupKey = key,
        pageAppId = appId,
    )
}

suspend fun batchUpdateGroupEnable(
    groups: Collection<ShowGroupState>,
    enable: Boolean?
): List<Pair<ShowGroupState, SubsConfig>> {
    val diffDataList = groups.map { g ->
        if (g.groupKey == null) return@map null
        val subscription = subsMapFlow.value[g.subsId] ?: return@map null
        val targetGroup = subscription.run {
            if (g.appId != null) {
                apps.find { a -> a.id == g.appId }?.groups?.find { it.key == g.groupKey }
            } else {
                globalGroups.find { it.key == g.groupKey }
            }
        }
        if (targetGroup?.valid != true) {
            return@map null
        }
        val subsConfig = g.querySubsConfig()
        val categoryConfig = g.queryCategoryConfig()

        // Disable modifying locked rules in batch operations
        if (io.github.wskeei.swipegap.util.FocusLockUtils.isRuleLocked(g.subsId, g.appId, g.groupKey)) {
            return@map null
        }

        if (enable == null && subsConfig?.enable == null && subsConfig?.exclude.isNullOrEmpty()) {
            return@map null
        }
        val newSubsConfig = if (g.appId != null) {
            targetGroup as RawSubscription.RawAppGroup
            val oldEnable = getGroupEnable(
                targetGroup,
                subsConfig,
                subscription.getCategory(targetGroup.name),
                categoryConfig
            )
            // app rule
            val newSubsConfig = (subsConfig?.copy(enable = enable) ?: SubsConfig(
                type = SubsConfig.AppGroupType,
                subsId = g.subsId,
                appId = g.appId,
                groupKey = g.groupKey,
                enable = enable
            ))
            val newEnable = getGroupEnable(
                targetGroup,
                newSubsConfig,
                subscription.getCategory(targetGroup.name),
                categoryConfig
            )
            if (enable == newEnable && oldEnable == newEnable) {
                return@map null
            }
            newSubsConfig
        } else {
            // global rule
            if (g.pageAppId != null) {
                // global rule for some app
                targetGroup as RawSubscription.RawGlobalGroup
                val excludeData = ExcludeData.parse(subsConfig?.exclude)
                getGlobalGroupChecked(subscription, excludeData, targetGroup, g.pageAppId).let {
                    if (it == null) return@map null
                }
                (subsConfig ?: SubsConfig(
                    type = SubsConfig.GlobalGroupType,
                    subsId = g.subsId,
                    groupKey = g.groupKey,
                )).copy(
                    exclude = excludeData.copy(
                        appIds = excludeData.appIds.toMutableMap().apply {
                            if (enable != null) {
                                if (!contains(g.pageAppId) && enable) {
                                    return@map null
                                }
                                set(g.pageAppId, !enable)
                            } else {
                                if (!contains(g.pageAppId)) {
                                    return@map null
                                }
                                remove(g.pageAppId)
                            }
                        }
                    ).stringify()
                )
            } else {
                // full global rule
                val newSubsConfig = (subsConfig?.copy(enable = enable) ?: SubsConfig(
                    type = SubsConfig.GlobalGroupType,
                    subsId = g.subsId,
                    groupKey = g.groupKey,
                    enable = enable
                ))
                val oldEnable = getGroupEnable(
                    targetGroup,
                    subsConfig,
                )
                val newEnable = getGroupEnable(targetGroup, newSubsConfig)
                if (enable == newEnable && oldEnable == newEnable) {
                    return@map null
                }
                newSubsConfig
            }
        }

        if (subsConfig != newSubsConfig) {
            g to newSubsConfig
        } else {
            null
        }
    }.filterNotNull()
    val newSubsConfigs = diffDataList.map { it.second }
    val canDeleteList = newSubsConfigs.filter {
        it.type == SubsConfig.AppGroupType && it.enable == null && it.exclude.isEmpty()
    }
    if (enable == false && diffDataList.isNotEmpty()) {
        val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
        if (!attempt.allowed) {
            toast(pagesText(R.string.i18n_pages_daily_turn_off_limit_reached_resets, attempt.limit))
            return emptyList()
        }
    }
    DbSet.subsConfigDao.insertAndDelete(
        newSubsConfigs.filterNot { canDeleteList.contains(it) },
        canDeleteList
    )
    return diffDataList
}

class RuleGroupState(
    private val mainVm: MainViewModel,
) {
    fun getSubsConfigFlow(state: MutableStateFlow<ShowGroupState?>): StateFlow<SubsConfig?> {
        return state.map {
            if (it?.groupKey != null) {
                if (it.appId != null) {
                    DbSet.subsConfigDao.queryAppGroupTypeConfig(it.subsId, it.appId, it.groupKey)
                } else {
                    DbSet.subsConfigDao.queryGlobalGroupTypeConfig(it.subsId, it.groupKey)
                }
            } else {
                flow { emit(null) }
            }
        }.flatMapLatest { it }.stateIn(mainVm.viewModelScope, SharingStarted.Eagerly, null)
    }

    val showGroupFlow = MutableStateFlow<ShowGroupState?>(null)
    private val showSubsConfigFlow = getSubsConfigFlow(showGroupFlow)
    private val dismissGroupShow = { showGroupFlow.value = null }

    val editExcludeGroupFlow = MutableStateFlow<ShowGroupState?>(null)
    private val excludeTextFlow = MutableStateFlow("")
    private val dismissExcludeGroupShow = {
        editExcludeGroupFlow.value = null
        excludeTextFlow.value = ""
    }
    private val excludeSubsConfigFlow = getSubsConfigFlow(editExcludeGroupFlow).apply {
        mainVm.run {
            launchOnChange {
                excludeTextFlow.value = value?.let { config ->
                    ExcludeData.parse(config.exclude).stringify(config.appId)
                } ?: ""
            }
        }
    }
    private val changedExcludeData: ExcludeData?
        get() {
            val oldValue =
                ExcludeData.parse(excludeSubsConfigFlow.value?.exclude)
            val newValue = ExcludeData.parse(
                excludeTextFlow.value,
                editExcludeGroupFlow.value?.appId!!
            )
            if (oldValue != newValue) {
                return newValue
            }
            return null
        }

    @Composable
    fun Render() {
        val pageResources = androidx.compose.ui.platform.LocalResources.current
        val showGroupState = showGroupFlow.collectAsState().value
        val showSubs = useSubs(showGroupState?.subsId)
        val showGroup = useSubsGroup(showSubs, showGroupState?.groupKey, showGroupState?.appId)
        if (showGroupState?.groupKey != null && showSubs != null && showGroup != null) {
            val subsConfig = showSubsConfigFlow.collectAsState().value
            val excludeData = remember(subsConfig?.exclude) {
                ExcludeData.parse(subsConfig?.exclude)
            }
            RuleGroupDialog(
                subs = showSubs,
                group = showGroup,
                appId = showGroupState.appId,
                onDismissRequest = dismissGroupShow,
                onClickEdit = {
                    dismissGroupShow()
                    mainVm.navigatePage(
                        UpsertRuleGroupRoute(
                            subsId = showGroupState.subsId,
                            groupKey = showGroupState.groupKey,
                            appId = showGroupState.appId,
                        )
                    )
                },
                onClickEditExclude = {
                    dismissGroupShow()
                    if (showGroupState.appId == null) {
                        mainVm.navigatePage(
                            SubsGlobalGroupExcludeRoute(
                                showGroupState.subsId,
                                showGroupState.groupKey
                            )
                        )
                    } else {
                        editExcludeGroupFlow.value = showGroupState
                    }
                },
                onClickResetSwitch = subsConfig?.let {
                    if (showGroup is RawSubscription.RawGlobalGroup) {
                        if (showGroupState.pageAppId != null) {
                            if (excludeData.appIds.contains(showGroupState.pageAppId)) {
                                mainVm.viewModelScope.launchAsFn {
                                    DbSet.subsConfigDao.update(
                                        subsConfig.copy(
                                            exclude = excludeData.clear(
                                                appId = showGroupState.pageAppId
                                            ).stringify()
                                        )
                                    )
                                    toast(pageResources.getString(R.string.i18n_pages_local_switches_reset))
                                }
                            } else {
                                null
                            }
                        } else {
                            subsConfig.enable?.let {
                                mainVm.viewModelScope.launchAsFn {
                                    DbSet.subsConfigDao.update(subsConfig.copy(enable = null))
                                    toast(pageResources.getString(R.string.i18n_pages_switches_reset))
                                }
                            }
                        }
                    } else {
                        subsConfig.enable?.let {
                            mainVm.viewModelScope.launchAsFn {
                                DbSet.subsConfigDao.update(subsConfig.copy(enable = null))
                                toast(pageResources.getString(R.string.i18n_pages_switches_reset))
                            }
                        }
                    }
                },
                onClickDelete = mainVm.viewModelScope.launchAsFn {
                    dismissGroupShow()
                    val r = mainVm.dialogFlow.getResult(
                        title = pageResources.getString(R.string.i18n_pages_delete_rule_group),
                        text = pageResources.getString(R.string.i18n_pages_delete_344703, builtInRulePreset(showSubs.id, showGroupState.appId, showGroup)?.displayGroupName ?: showGroup.name),
                        error = true,
                    )
                    if (!r) {
                        showGroupFlow.value = showGroupState
                        return@launchAsFn
                    }
                    if (showGroup is RawSubscription.RawGlobalGroup) {
                        updateSubscription(
                            showSubs.copy(
                                globalGroups = showSubs.globalGroups.filter { g -> g.key != showGroup.key }
                            )
                        )
                        DbSet.subsConfigDao.deleteGlobalGroupConfig(
                            showGroupState.subsId,
                            showGroupState.groupKey
                        )
                    } else if (showGroupState.appId != null) {
                        updateSubscription(
                            showSubs.copy(
                                apps = showSubs.apps.map { a ->
                                    if (a.id == showGroupState.appId) {
                                        a.copy(groups = a.groups.filter { g -> g.key != showGroup.key })
                                    } else {
                                        a
                                    }
                                }
                            )
                        )
                        DbSet.subsConfigDao.deleteAppGroupConfig(
                            showGroupState.subsId,
                            showGroupState.appId,
                            showGroupState.groupKey
                        )
                    }
                    toast(pageResources.getString(R.string.i18n_pages_deleted))
                }
            )
        }

        val excludeGroupState = editExcludeGroupFlow.collectAsState().value
        val excludeSubs = useSubs(excludeGroupState?.subsId)
        val excludeGroup =
            useSubsGroup(excludeSubs, excludeGroupState?.groupKey, excludeGroupState?.appId)
        if (excludeGroupState?.groupKey != null && excludeGroupState.appId != null && excludeSubs != null && excludeGroup is RawSubscription.RawAppGroup) {
            FullscreenDialog(onDismissRequest = dismissExcludeGroupShow) {
                val keyboardController = LocalSoftwareKeyboardController.current
                val onBack = mainVm.viewModelScope.launchAsFn {
                    keyboardController?.hide()
                    val newValue = changedExcludeData
                    if (newValue != null) {
                        mainVm.dialogFlow.waitResult(
                            title = pageResources.getString(R.string.i18n_pages_notice),
                            text = pageResources.getString(R.string.i18n_pages_discard_your_unsaved_changes),
                        )
                    }
                    dismissExcludeGroupShow()
                }
                BackHandler(onBack = onBack)
                LiquidGlassScaffold(
                    topBar = {
                        PerfTopAppBar(
                            navigationIcon = {
                                PerfIconButton(
                                    imageVector = PerfIcon.Close,
                                    onClick = onBack
                                )
                            },
                            title = {
                                TowLineText(
                                    title = builtInRulePreset(excludeSubs.id, excludeGroupState.appId, excludeGroup)?.displayGroupName ?: excludeGroup.name,
                                    subtitle = pageResources.getString(R.string.i18n_pages_edit_exclusions),
                                )
                            },
                            actions = {
                                PerfIconButton(imageVector = PerfIcon.Save, onClick = throttle {
                                    val newValue = changedExcludeData
                                    if (newValue == null) {
                                        toast(pageResources.getString(R.string.i18n_pages_no_changes_a2a693))
                                        dismissExcludeGroupShow()
                                    } else {
                                        val newSubsConfig =
                                            (excludeSubsConfigFlow.value ?: SubsConfig(
                                                type = SubsConfig.AppGroupType,
                                                subsId = excludeSubs.id,
                                                appId = excludeGroupState.appId,
                                                groupKey = excludeGroupState.groupKey,
                                            )).copy(
                                                exclude = newValue.stringify()
                                            )
                                        dismissExcludeGroupShow()
                                        mainVm.viewModelScope.launchTry {
                                            DbSet.subsConfigDao.insert(newSubsConfig)
                                            toast(pageResources.getString(R.string.i18n_pages_updated))
                                        }
                                    }
                                })
                            }
                        )
                    },
                ) { contentPadding ->
                    MultiTextField(
                        modifier = Modifier.scaffoldPadding(contentPadding),
                        textFlow = excludeTextFlow,
                        placeholderText = pageResources.getString(R.string.i18n_pages_enter_one_activityid_to_disable_per),
                    )
                }
            }
        }
    }
}
