package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.component.AppNameText
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.MenuGroupCard
import io.github.wskeei.swipegap.ui.component.MenuItemCheckbox
import io.github.wskeei.swipegap.ui.component.MenuItemRadioButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.RuleGroupCard
import io.github.wskeei.swipegap.ui.component.TowLineText
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.icon.ResetSettings
import io.github.wskeei.swipegap.ui.icon.ToggleMid
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.iconTextSize
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.AppGroupOption
import io.github.wskeei.swipegap.util.AppSortOption
import io.github.wskeei.swipegap.util.EnableGroupOption
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.getCategoryEnable
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubscription

@Serializable
data class SubsCategoryGroupRoute(val subsId: Long, val categoryKey: Int) : NavKey

@Composable
fun SubsCategoryGroupPage(route: SubsCategoryGroupRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel { SubsCategoryGroupVm(route) }
    val subs = vm.subsFlow.collectAsState().value
    val apps = vm.appsFlow.collectAsState().value
    val category = vm.categoryFlow.collectAsState().value
    val subsConfigs = vm.subsConfigsFlow.collectAsState().value
    val categoryConfig = vm.categoryConfigFlow.collectAsState().value
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val groupSize = apps.sumOf { it.groups.size }
    val (scrollBehavior, listState) = useListScrollState(scrollKey, groupSize)
    LiquidGlassScaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection), topBar = {
        PerfTopAppBar(scrollBehavior = scrollBehavior, navigationIcon = {
            PerfIconButton(
                imageVector = PerfIcon.ArrowBack,
                onClick = mainVm::popPage,
            )
        }, title = {
            val modifier = Modifier.noRippleClickable(onClick = { scrollKey.intValue++ })
            val desc = category.desc
            if (desc != null) {
                TowLineText(
                    title = category.name,
                    subtitle = desc,
                    modifier = modifier,
                )
            } else {
                TowLineText(
                    title = subs.displayName,
                    subtitle = category.name,
                    modifier = modifier,
                )
            }
        }, actions = {
            PerfIconButton(
                imageVector = when (getCategoryEnable(category, categoryConfig)) {
                    false -> PerfIcon.ToggleOff
                    null -> ToggleMid
                    true -> PerfIcon.ToggleOn
                },
                onClick = throttle(
                    vm.viewModelScope.launchAsFn {
                        val newValue = when (getCategoryEnable(category, categoryConfig)) {
                            false -> null
                            null -> true
                            true -> false
                        }
                        val option = EnableGroupOption.objects.findOption(newValue)
                        DbSet.categoryConfigDao.insert(
                            (categoryConfig ?: CategoryConfig(
                                enable = option.value,
                                subsId = subs.id,
                                categoryKey = category.key
                            )).copy(enable = option.value)
                        )
                        toast(option.label)
                    },
                ),
            )
            val resetAll = suspend {
                mainVm.dialogFlow.waitResult(
                    title = pageResources.getString(R.string.i18n_pages_reset_switches),
                    text = pageResources.getString(R.string.i18n_pages_restore_all_rule_switches_in_this),
                )
                val updatedList = DbSet.subsConfigDao.batchResetAppGroupEnable(
                    subs.id,
                    apps.flatMap { a -> a.groups }
                        .map { g -> g to subs.getAppByGroup(g) },
                )
                if (updatedList.isNotEmpty()) {
                    toast(pageResources.getString(R.string.i18n_pages_rules_reset, updatedList.size.toString()))
                } else {
                    toast(pageResources.getString(R.string.i18n_pages_no_rules_to_reset))
                }
            }
            if (subs.isLocal) {
                var expanded by remember { mutableStateOf(false) }
                PerfIconButton(imageVector = PerfIcon.MoreVert, onClick = { expanded = true })
                Box(
                    modifier = Modifier
                        .wrapContentSize(Alignment.TopStart)
                ) {
                    LiquidGlassDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        if (groupSize > 0) {
                            DropdownMenuItem(
                                leadingIcon = { PerfIcon(imageVector = ResetSettings) },
                                text = { Text(text = pageResources.getString(R.string.i18n_pages_reset)) },
                                onClick = throttle(vm.viewModelScope.launchAsFn {
                                    expanded = false
                                    resetAll()
                                })
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = { PerfIcon(imageVector = PerfIcon.Edit) },
                            text = { Text(text = pageResources.getString(R.string.i18n_pages_edit)) },
                            onClick = {
                                expanded = false
                                vm.showEditCategoryFlow.value = true
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { PerfIcon(imageVector = PerfIcon.Delete) },
                            text = { Text(text = pageResources.getString(R.string.i18n_pages_delete)) },
                            colors = MenuDefaults.itemColors(
                                textColor = MaterialTheme.colorScheme.error,
                                leadingIconColor = MaterialTheme.colorScheme.error,
                            ),
                            onClick = throttle(mainVm.viewModelScope.launchAsFn {
                                expanded = false
                                mainVm.dialogFlow.waitResult(
                                    title = pageResources.getString(R.string.i18n_pages_delete_category),
                                    text = pageResources.getString(R.string.i18n_pages_delete_344703, category.name),
                                    error = true,
                                )
                                mainVm.popPage()
                                delay(500)
                                updateSubscription(
                                    subs.copy(categories = subs.categories.toMutableList().apply {
                                        removeIf { it.key == category.key }
                                    })
                                )
                                DbSet.categoryConfigDao.deleteByCategoryKey(
                                    subs.id,
                                    category.key
                                )
                                toast(pageResources.getString(R.string.i18n_pages_deleted))
                            })
                        )
                    }
                }
            } else if (!subs.isLocal && groupSize > 0) {
                PerfIconButton(
                    imageVector = ResetSettings,
                    onClick = throttle(vm.viewModelScope.launchAsFn { resetAll() }),
                )
            }
            var sortExpanded by remember { mutableStateOf(false) }
            PerfIconButton(
                imageVector = PerfIcon.Sort,
                onClick = {
                    sortExpanded = true
                },
            )
            Box(
                modifier = Modifier.wrapContentSize(Alignment.TopStart)
            ) {
                LiquidGlassDropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    MenuGroupCard(inTop = true, title = pageResources.getString(R.string.i18n_pages_sort)) {
                        var sortType by vm.sortTypeFlow.asMutableState()
                        AppSortOption.objects.forEach { option ->
                            MenuItemRadioButton(
                                text = option.label,
                                selected = sortType == option,
                                onClick = { sortType = option },
                            )
                        }
                    }
                    MenuGroupCard(title = pageResources.getString(R.string.i18n_pages_grouping)) {
                        var appGroupType by vm.appGroupTypeFlow.asMutableState()
                        AppGroupOption.allObjects.forEach { option ->
                            val newValue = option.invert(appGroupType)
                            MenuItemCheckbox(
                                enabled = newValue != 0,
                                text = option.label,
                                checked = option.include(appGroupType),
                                onClick = { appGroupType = newValue },
                            )
                        }
                    }
                    MenuGroupCard(title = pageResources.getString(R.string.i18n_pages_filter)) {
                        MenuItemCheckbox(
                            text = pageResources.getString(R.string.i18n_pages_allowlist),
                            stateFlow = vm.showBlockAppFlow,
                        )
                    }
                }
            }
        })
    }) { contentPadding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(contentPadding),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            apps.forEach { app ->
                stickyHeader(app.id) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 8.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .clickable(onClick = throttle {
                                mainVm.navigatePage(
                                    SubsAppGroupListRoute(
                                        subsItemId = subs.id,
                                        appId = app.id,
                                    )
                                )
                            })
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppNameText(
                            modifier = Modifier.weight(1f),
                            appId = app.id,
                            fallbackName = app.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.iconTextSize(),
                        )
                    }
                }
                items(app.groups, { app.id to it.key }) { group ->
                    RuleGroupCard(
                        subs = subs,
                        appId = app.id,
                        group = group,
                        subsConfig = subsConfigs.find { c -> c.appId == app.id && c.groupKey == group.key },
                        categoryConfig = categoryConfig,
                    )
                }
            }
            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                Spacer(modifier = Modifier.height(EmptyHeight))
                if (apps.isEmpty()) {
                    EmptyText(text = if (vm.showAllAppFlow.collectAsState().value) pageResources.getString(R.string.i18n_pages_no_data_yet) else pageResources.getString(R.string.i18n_pages_no_data_try_adjusting_your_filters))
                    Spacer(modifier = Modifier.height(EmptyHeight))
                }
            }
        }
    }

    if (vm.showEditCategoryFlow.collectAsState().value) {
        UpsertCategoryDialog(
            subs = subs,
            category = category,
        ) {
            vm.showEditCategoryFlow.value = false
        }
    }
}
