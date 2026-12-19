package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.component.AnimationFloatingActionButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.BatchActionButtonGroup
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.RuleGroupCard
import io.github.wskeei.swipegap.ui.component.TowLineText
import io.github.wskeei.swipegap.ui.component.animateListItem
import io.github.wskeei.swipegap.ui.component.toGroupState
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.icon.BackCloseIcon
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.getUpDownTransform
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.switchItem
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubscription


@Serializable
data class SubsGlobalGroupListRoute(val subsItemId: Long, val focusGroupKey: Int? = null) : NavKey

@Composable
fun SubsGlobalGroupListPage(route: SubsGlobalGroupListRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val subsItemId = route.subsItemId
    val focusGroupKey = route.focusGroupKey

    val mainVm = LocalMainViewModel.current
    val vm = viewModel { SubsGlobalGroupListVm(route) }
    val subs = vm.subsRawFlow.collectAsState().value
    val subsConfigs by vm.subsConfigsFlow.collectAsState()

    val editable = subsItemId < 0
    val globalGroups = subs.globalGroups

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

    val resetKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, listState) = useListScrollState(resetKey, globalGroups.isEmpty())
    if (focusGroupKey != null) {
        LaunchedEffect(null) {
            if (vm.focusGroupFlow?.value != null) {
                val i = globalGroups.indexOfFirst { it.key == focusGroupKey }
                if (i >= 0) {
                    listState.scrollToItem(i)
                }
            }
        }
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
                val titleModifier = Modifier.noRippleClickable { resetKey.intValue++ }
                if (isSelectedMode) {
                    Text(
                        modifier = titleModifier,
                        text = selectedDataSet.size.toString(),
                    )
                } else {
                    TowLineText(
                        modifier = titleModifier,
                        title = subs.displayName,
                        subtitle = pageResources.getString(R.string.i18n_pages_global_rules)
                    )
                }
            }, actions = {
                var expanded by remember { mutableStateOf(false) }
                AnimatedContent(
                    targetState = isSelectedMode,
                    transitionSpec = { getUpDownTransform() },
                    contentAlignment = Alignment.TopEnd,
                ) {
                    if (it) {
                        Row {
                            BatchActionButtonGroup(vm, selectedDataSet)
                            if (editable) {
                                PerfIconButton(
                                    imageVector = PerfIcon.Delete,
                                    onClick = throttle(
                                        vm.viewModelScope.launchAsFn(
                                            Dispatchers.Default
                                        ) {
                                            mainVm.dialogFlow.waitResult(
                                                title = pageResources.getString(R.string.i18n_pages_delete_rule),
                                                text = pageResources.getString(R.string.i18n_pages_delete_the_selected_rules),
                                                error = true,
                                            )
                                            val keys = selectedDataSet.mapNotNull { g ->
                                                g.groupKey
                                            }
                                            vm.isSelectedModeFlow.value = false
                                            updateSubscription(
                                                subs.copy(
                                                    globalGroups = globalGroups.filterNot { g ->
                                                        keys.contains(g.key)
                                                    }
                                                )
                                            )
                                            DbSet.subsConfigDao.batchDeleteGlobalGroupConfig(
                                                subsItemId,
                                                keys
                                            )
                                            toast(pageResources.getString(R.string.i18n_pages_deleted))
                                        })
                                )
                            }
                            PerfIconButton(
                                imageVector = PerfIcon.MoreVert,
                                onClick = {
                                    expanded = true
                                })
                        }
                    }
                }
                if (isSelectedMode) {
                    Box(
                        modifier = Modifier
                            .wrapContentSize(Alignment.TopStart)
                    ) {
                        LiquidGlassDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(text = pageResources.getString(R.string.i18n_pages_select_all))
                                },
                                onClick = {
                                    expanded = false
                                    vm.selectedDataSetFlow.value = globalGroups.map {
                                        it.toGroupState(
                                            subsId = subsItemId,
                                        )
                                    }.toSet()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(text = pageResources.getString(R.string.i18n_pages_invert_selection))
                                },
                                onClick = {
                                    expanded = false
                                    val newSelectedIds = globalGroups.map {
                                        it.toGroupState(
                                            subsId = subsItemId,
                                        )
                                    }.toSet() - selectedDataSet
                                    vm.selectedDataSetFlow.value = newSelectedIds
                                }
                            )
                        }
                    }
                }
            })
        },
        floatingActionButton = {
            if (editable) {
                AnimationFloatingActionButton(
                    visible = !isSelectedMode,
                    onClick = {
                        mainVm.navigatePage(
                            UpsertRuleGroupRoute(
                                subsId = subsItemId,
                                groupKey = null,
                                appId = null,
                            )
                        )
                    },
                    imageVector = PerfIcon.Add,
                    contentDescription = pageResources.getString(R.string.i18n_pages_add_rule)
                )
            }
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(paddingValues),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(globalGroups, { g -> g.key }) { group ->
                val subsConfig = subsConfigs.find { it.groupKey == group.key }
                RuleGroupCard(
                    modifier = Modifier.animateListItem(),
                    subs = subs,
                    appId = null,
                    group = group,
                    focusGroupFlow = vm.focusGroupFlow,
                    subsConfig = subsConfig,
                    categoryConfig = null,
                    isSelectedMode = isSelectedMode,
                    isSelected = selectedDataSet.any { it.groupKey == group.key },
                    onLongClick = {
                        if (globalGroups.size > 1) {
                            vm.isSelectedModeFlow.value = true
                            vm.selectedDataSetFlow.value = setOf(
                                group.toGroupState(subsId = subsItemId)
                            )
                        }
                    },
                    onSelectedChange = {
                        vm.selectedDataSetFlow.value = selectedDataSet.switchItem(
                            group.toGroupState(subsId = subsItemId)
                        )
                    }
                )
            }
            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                Spacer(modifier = Modifier.height(EmptyHeight))
                if (globalGroups.isEmpty()) {
                    EmptyText(text = pageResources.getString(R.string.i18n_pages_no_rules))
                }
            }
        }
    }
}
