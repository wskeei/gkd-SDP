package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.data.ActionLog
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.prepareAppGroupsForCopy
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.AnimatedBooleanContent
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.AnimationFloatingActionButton
import io.github.wskeei.swipegap.ui.component.AppNameText
import io.github.wskeei.swipegap.ui.component.BatchActionButtonGroup
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.MenuGroupCard
import io.github.wskeei.swipegap.ui.component.MenuItemCheckbox
import io.github.wskeei.swipegap.ui.component.MenuItemRadioButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.RuleGroupCard
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.animateListItem
import io.github.wskeei.swipegap.ui.component.toGroupState
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.icon.BackCloseIcon
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.iconTextSize
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.RuleSortOption
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.copyText
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.switchItem
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toJson5String

@Serializable
data class AppConfigRoute(
    val appId: String,
    val focusLog: ActionLog? = null,
) : NavKey

@Composable
fun AppConfigPage(route: AppConfigRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val appId = route.appId
    val focusLog = route.focusLog
    val mainVm = LocalMainViewModel.current
    val vm = viewModel { AppConfigVm(route) }

    val ruleSortType by vm.ruleSortTypeFlow.collectAsState()
    val groupSize by vm.groupSizeFlow.collectAsState()
    val firstLoading by vm.firstLoadingFlow.collectAsState()
    val resetKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, listState) = useListScrollState(
        resetKey,
        groupSize > 0,
        firstLoading,
    )
    if (focusLog != null && groupSize > 0) {
        LaunchedEffect(null) {
            if (vm.focusGroupFlow?.value != null) {
                val i = vm.subsPairsFlow.value.run {
                    var j = 0
                    forEach { (entry, groups) ->
                        groups.forEach {
                            if (entry.subsItem.id == focusLog.subsId && it.groupType == focusLog.groupType && it.key == focusLog.groupKey) {
                                return@run j
                            }
                            j++
                        }
                    }
                    -1
                }
                if (i >= 0) {
                    listState.scrollToItem(i)
                }
            }
        }
    }

    val isSelectedMode = vm.isSelectedModeFlow.collectAsState().value
    val selectedDataSet = vm.selectedDataSetFlow.collectAsState().value
    LaunchedEffect(key1 = isSelectedMode) {
        if (!isSelectedMode) {
            vm.selectedDataSetFlow.value = emptySet()
        }
    }
    LaunchedEffect(key1 = selectedDataSet.isEmpty()) {
        if (selectedDataSet.isEmpty()) {
            vm.isSelectedModeFlow.value = false
        }
    }
    BackHandler(isSelectedMode) {
        vm.isSelectedModeFlow.value = false
    }
    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(scrollBehavior = scrollBehavior, navigationIcon = {
                IconButton(onClick = throttle {
                    if (isSelectedMode) {
                        vm.isSelectedModeFlow.value = false
                    } else {
                        mainVm.popPage()
                    }
                }) {
                    BackCloseIcon(backOrClose = !isSelectedMode)
                }
            }, title = {
                val titleModifier = Modifier.noRippleClickable {
                    resetKey.intValue++
                }
                if (isSelectedMode) {
                    Text(
                        modifier = titleModifier,
                        text = if (selectedDataSet.isNotEmpty()) selectedDataSet.size.toString() else "",
                    )
                } else {
                    AppNameText(
                        modifier = titleModifier,
                        appId = appId
                    )
                }
            }, actions = {
                var expanded by remember { mutableStateOf(false) }
                AnimatedBooleanContent(
                    targetState = isSelectedMode,
                    contentAlignment = Alignment.TopEnd,
                    contentTrue = {
                        Row {
                            PerfIconButton(
                                imageVector = PerfIcon.ContentCopy,
                                enabled = selectedDataSet.any { a -> a.appId != null },
                                onClick = throttle(vm.viewModelScope.launchAsFn(Dispatchers.Default) {
                                    val selectedKeys = selectedDataSet.mapNotNullTo(mutableSetOf()) {
                                        if (it.appId == appId && it.groupKey != null) {
                                            it.subsId to it.groupKey
                                        } else {
                                            null
                                        }
                                    }
                                    val selectedGroups = vm.subsPairsFlow.value.flatMap { (entry, groups) ->
                                        val source = entry.subsItem.id
                                        groups.mapNotNull { group ->
                                            if (group is RawSubscription.RawAppGroup &&
                                                (source to group.key) in selectedKeys
                                            ) {
                                                source to group
                                            } else {
                                                null
                                            }
                                        }
                                    }
                                    check(selectedGroups.isNotEmpty() && selectedGroups.size == selectedKeys.size) {
                                        pageResources.getString(R.string.i18n_pages_the_selected_app_rules_have_changed)
                                    }
                                    val a = RawSubscription.RawApp(
                                        id = appId,
                                        name = appInfoMapFlow.value[appId]?.name,
                                        groups = prepareAppGroupsForCopy(selectedGroups),
                                    )
                                    copyText(toJson5String(a))
                                })
                            )
                            BatchActionButtonGroup(vm, selectedDataSet)
                            PerfIconButton(imageVector = PerfIcon.MoreVert, onClick = {
                                expanded = true
                            })
                        }
                    },
                    contentFalse = {
                        Row {
                            PerfIconButton(imageVector = PerfIcon.History, onClick = throttle {
                                mainVm.navigatePage(ActionLogRoute(appId = appId))
                            })
                            PerfIconButton(imageVector = PerfIcon.Sort, onClick = {
                                expanded = true
                            })
                        }
                    },
                )
                Box(
                    modifier = Modifier.wrapContentSize(Alignment.TopStart)
                ) {
                    key(isSelectedMode) {
                        LiquidGlassDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            if (isSelectedMode) {
                                DropdownMenuItem(
                                    text = {
                                        Text(text = pageResources.getString(R.string.i18n_pages_select_all))
                                    },
                                    onClick = {
                                        expanded = false
                                        vm.selectAll()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(text = pageResources.getString(R.string.i18n_pages_invert_selection))
                                    },
                                    onClick = {
                                        expanded = false
                                        vm.invertSelect()
                                    }
                                )
                            } else {
                                MenuGroupCard(inTop = true, title = pageResources.getString(R.string.i18n_pages_sort)) {
                                    val handleItem: (RuleSortOption) -> Unit = throttle { v ->
                                        storeFlow.update { s -> s.copy(appRuleSort = v.value) }
                                    }
                                    RuleSortOption.objects.forEach { s ->
                                        MenuItemRadioButton(
                                            text = s.label,
                                            selected = ruleSortType == s,
                                            onClick = {
                                                handleItem(s)
                                            },
                                        )
                                    }
                                }
                                MenuGroupCard(title = pageResources.getString(R.string.i18n_pages_filter)) {
                                    MenuItemCheckbox(
                                        text = pageResources.getString(R.string.i18n_pages_off),
                                        stateFlow = vm.showDisabledRuleFlow,
                                    )
                                }
                            }
                        }
                    }
                }
            })
        },
        floatingActionButton = {
            AnimationFloatingActionButton(
                visible = !isSelectedMode,
                onClick = {
                    mainVm.navigatePage(
                        UpsertRuleGroupRoute(
                            subsId = LOCAL_SUBS_ID,
                            groupKey = null,
                            appId = appId
                        )
                    )
                },
                imageVector = PerfIcon.Add,
                contentDescription = pageResources.getString(R.string.i18n_pages_add_rule)
            )
        },
    ) { contentPadding ->
        val globalSubsConfigs by vm.globalSubsConfigsFlow.collectAsState()
        val categoryConfigs by vm.categoryConfigsFlow.collectAsState()
        val appSubsConfigs by vm.appSubsConfigsFlow.collectAsState()
        val subsPairs by vm.subsPairsFlow.collectAsState()
        val presets = if (!firstLoading && !isSelectedMode) {
            vm.presets.filterNot { preset ->
                subsPairs.any { (entry, groups) ->
                    entry.subsItem.id == LOCAL_SUBS_ID && groups.any(preset::isPreset)
                }
            }
        } else {
            emptyList()
        }
        LazyColumn(
            modifier = Modifier.scaffoldPadding(contentPadding),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            presets.forEach { preset ->
                item(preset.asset) {
                    val enabled by vm.localEnabledFlow.collectAsState()
                    if (enabled) {
                        TextSwitch(
                            title = preset.displayGroupName,
                            subtitle = preset.subtitle,
                            checked = false,
                            onCheckedChange = { vm.installAppRulePreset(preset) },
                        )
                    } else {
                        Text(pageResources.getString(R.string.i18n_pages_to_use_enable_the_local_subscription, preset.displayGroupName, preset.displayAppName), Modifier.padding(16.dp))
                    }
                }
            }
            subsPairs.forEach { (entry, groups) ->
                val subsId = entry.subsItem.id
                stickyHeader(entry.subsItem.id) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 8.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .clickable(onClick = throttle {
                                mainVm.navigatePage(
                                    SubsAppGroupListRoute(
                                        subsItemId = subsId,
                                        appId = appId,
                                    )
                                )
                            })
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modifier = Modifier.weight(1f),
                            text = entry.subscription.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.iconTextSize()
                        )
                    }
                }
                items(groups, { Triple(subsId, it.groupType, it.key) }) { group ->
                    val subsConfig = when (group) {
                        is RawSubscription.RawAppGroup -> appSubsConfigs
                        is RawSubscription.RawGlobalGroup -> globalSubsConfigs
                    }?.find { it.subsId == entry.subsItem.id && it.groupKey == group.key }
                    val category = when (group) {
                        is RawSubscription.RawAppGroup -> entry.subscription.getCategory(group.name)
                        is RawSubscription.RawGlobalGroup -> null
                    }
                    val categoryConfig = if (category != null) {
                        categoryConfigs?.find { it.subsId == subsId && it.categoryKey == category.key }
                    } else {
                        null
                    }
                    val isSelected = selectedDataSet.any {
                        it.subsId == subsId && it.groupType == group.groupType && it.groupKey == group.key
                    }
                    val onLongClick = {
                        if (groupSize > 1 && !isSelectedMode) {
                            vm.isSelectedModeFlow.value = true
                            vm.selectedDataSetFlow.value = setOf(
                                group.toGroupState(
                                    subsId = subsId,
                                    appId = appId,
                                )
                            )
                        }
                    }
                    val onSelectedChange = {
                        vm.selectedDataSetFlow.value =
                            selectedDataSet.switchItem(
                                group.toGroupState(
                                    subsId = subsId,
                                    appId = appId,
                                )
                            )
                    }
                    RuleGroupCard(
                        modifier = Modifier.animateListItem(),
                        subs = entry.subscription,
                        appId = appId,
                        group = group,
                        subsConfig = subsConfig,
                        categoryConfig = categoryConfig,
                        onLongClick = onLongClick,
                        isSelectedMode = isSelectedMode,
                        isSelected = isSelected,
                        onSelectedChange = onSelectedChange,
                        focusGroupFlow = vm.focusGroupFlow,
                    )
                }
            }
            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                Spacer(modifier = Modifier.height(EmptyHeight))
                if (groupSize == 0 && !firstLoading && presets.isEmpty()) {
                    EmptyText(text = if (vm.showDisabledRuleFlow.collectAsState().value) pageResources.getString(R.string.i18n_pages_no_data_yet) else pageResources.getString(R.string.i18n_pages_no_data_try_adjusting_your_filters))
                }
            }
        }
    }
}
