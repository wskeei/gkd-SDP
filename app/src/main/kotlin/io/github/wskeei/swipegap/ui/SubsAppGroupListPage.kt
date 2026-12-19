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
import io.github.wskeei.swipegap.util.copyText
import io.github.wskeei.swipegap.util.getUpDownTransform
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.switchItem
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toJson5String
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubscription

@Serializable
data class SubsAppGroupListRoute(
    val subsItemId: Long,
    val appId: String,
    val focusGroupKey: Int? = null, // 背景/边框高亮一下
) : NavKey

@Composable
fun SubsAppGroupListPage(route: SubsAppGroupListRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val subsItemId = route.subsItemId
    val appId = route.appId
    val focusGroupKey = route.focusGroupKey

    val mainVm = LocalMainViewModel.current
    val vm = viewModel { SubsAppGroupListVm(route) }
    val subs = vm.subsFlow.collectAsState().value
    val subsConfigs by vm.subsConfigsFlow.collectAsState()
    val categoryConfigs by vm.categoryConfigsFlow.collectAsState()
    val app by vm.subsAppFlow.collectAsState()

    val editable = subsItemId < 0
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
    val (scrollBehavior, listState) = useListScrollState(resetKey, app.groups.isEmpty())
    if (focusGroupKey != null) {
        LaunchedEffect(null) {
            if (vm.focusGroupFlow?.value != null) {
                val i = app.groups.indexOfFirst { it.key == focusGroupKey }
                if (i >= 0) {
                    listState.scrollToItem(i)
                }
            }
        }
    }
    LiquidGlassScaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection), topBar = {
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
                    text = if (selectedDataSet.isNotEmpty()) selectedDataSet.size.toString() else "",
                )
            } else {
                TowLineText(
                    modifier = titleModifier,
                    title = subs.displayName,
                    subtitle = appId,
                    showApp = true,
                    appFallbackName = app.name,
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
                        PerfIconButton(
                            imageVector = PerfIcon.ContentCopy,
                            onClick = throttle(vm.viewModelScope.launchAsFn(Dispatchers.Default) {
                                val copyGroups = app.groups.filter { g ->
                                    selectedDataSet.any { s -> s.groupKey == g.key }
                                }
                                val str = toJson5String(app.copy(groups = copyGroups))
                                copyText(str)
                            })
                        )
                        BatchActionButtonGroup(vm, selectedDataSet)
                        if (editable) {
                            PerfIconButton(
                                imageVector = PerfIcon.Delete,
                                onClick = throttle(vm.viewModelScope.launchAsFn {
                                    mainVm.dialogFlow.waitResult(
                                        title = pageResources.getString(R.string.i18n_pages_delete_rule),
                                        text = pageResources.getString(R.string.i18n_pages_delete_the_selected_rules),
                                        error = true,
                                    )
                                    val keys = selectedDataSet.mapNotNull { g -> g.groupKey }
                                    vm.isSelectedModeFlow.value = false
                                    if (keys.size == app.groups.size) {
                                        updateSubscription(
                                            subs.copy(
                                                apps = subs.apps.filter { a -> a.id != appId }
                                            )
                                        )
                                        DbSet.subsConfigDao.deleteAppConfig(subsItemId, appId)
                                    } else {
                                        updateSubscription(
                                            subs.copy(
                                                apps = subs.apps.toMutableList().apply {
                                                    set(
                                                        indexOfFirst { a -> a.id == appId },
                                                        app.copy(groups = app.groups.filterNot { g ->
                                                            keys.contains(
                                                                g.key
                                                            )
                                                        })
                                                    )
                                                }
                                            )
                                        )
                                        DbSet.subsConfigDao.batchDeleteAppGroupConfig(
                                            subsItemId,
                                            appId,
                                            keys
                                        )
                                    }
                                    toast(pageResources.getString(R.string.i18n_pages_deleted))
                                })
                            )
                        }
                        PerfIconButton(imageVector = PerfIcon.MoreVert, onClick = {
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
                                vm.selectedDataSetFlow.value = app.groups.map {
                                    it.toGroupState(
                                        subsId = subsItemId,
                                        appId = appId,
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
                                val newSelectedIds = app.groups.map {
                                    it.toGroupState(
                                        subsId = subsItemId,
                                        appId = appId,
                                    )
                                }.toSet() - selectedDataSet
                                vm.selectedDataSetFlow.value = newSelectedIds
                            }
                        )
                    }
                }
            }
        })
    }, floatingActionButton = {
        if (editable) {
            AnimationFloatingActionButton(
                visible = !isSelectedMode,
                onClick = {
                    mainVm.navigatePage(
                        UpsertRuleGroupRoute(
                            subsId = subsItemId,
                            groupKey = null,
                            appId = appId
                        )
                    )
                },
                contentDescription = pageResources.getString(R.string.i18n_pages_add_rule),
                imageVector = PerfIcon.Add,
            )
        }
    }) { contentPadding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(contentPadding),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(app.groups, { it.key }) { group ->
                val category = subs.getCategory(group.name)
                val subsConfig = subsConfigs.find { it.groupKey == group.key }
                val categoryConfig = categoryConfigs.find {
                    it.categoryKey == category?.key
                }
                RuleGroupCard(
                    modifier = Modifier.animateListItem(),
                    subs = subs,
                    appId = appId,
                    group = group,
                    subsConfig = subsConfig,
                    categoryConfig = categoryConfig,
                    focusGroupFlow = vm.focusGroupFlow,
                    isSelectedMode = isSelectedMode,
                    isSelected = selectedDataSet.any { it.groupKey == group.key },
                    onLongClick = {
                        if (app.groups.size > 1) {
                            vm.isSelectedModeFlow.value = true
                            vm.selectedDataSetFlow.value = setOf(
                                group.toGroupState(subsItemId, appId)
                            )
                        }
                    },
                    onSelectedChange = {
                        vm.selectedDataSetFlow.value = selectedDataSet.switchItem(
                            group.toGroupState(
                                subsItemId,
                                appId,
                            )
                        )
                    }
                )
            }
            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                Spacer(modifier = Modifier.height(EmptyHeight))
                if (app.groups.isEmpty()) {
                    EmptyText(text = pageResources.getString(R.string.i18n_pages_no_rules))
                }
            }
        }
    }
}
