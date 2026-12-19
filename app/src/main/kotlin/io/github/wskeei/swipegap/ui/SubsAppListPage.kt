package io.github.wskeei.swipegap.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppConfig
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.component.AnimatedIconButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.AppBarTextField
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.MenuGroupCard
import io.github.wskeei.swipegap.ui.component.MenuItemCheckbox
import io.github.wskeei.swipegap.ui.component.MenuItemRadioButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.SubsAppCard
import io.github.wskeei.swipegap.ui.component.TowLineText
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.useSubs
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.AppGroupOption
import io.github.wskeei.swipegap.util.AppSortOption
import io.github.wskeei.swipegap.util.LOCAL_SUBS_IDS
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle


@Serializable
data class SubsAppListRoute(val subsItemId: Long) : NavKey

@Composable
fun SubsAppListPage(route: SubsAppListRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val subsItemId = route.subsItemId
    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity
    val vm = viewModel { SubsAppListVm(route) }

    val appTripleList by vm.appItemListFlow.collectAsState()
    val searchStr by vm.searchStrFlow.collectAsState()
    val constraints by io.github.wskeei.swipegap.util.FocusLockUtils.allConstraintsFlow.collectAsState()

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(key1 = showSearchBar, block = {
        if (!showSearchBar) {
            vm.searchStrFlow.value = ""
        }
    })
    val (scrollBehavior, listState) = useListScrollState(
        vm.resetKey,
    )
    var expanded by remember { mutableStateOf(false) }

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(scrollBehavior = scrollBehavior, navigationIcon = {
                PerfIconButton(
                    imageVector = PerfIcon.ArrowBack,
                    onClick = throttle(vm.viewModelScope.launchAsFn {
                        context.hideSoftInput()
                        mainVm.popPage()
                    }),
                )
            }, title = {
                val firstShowSearchBar = remember { showSearchBar }
                if (showSearchBar) {
                    BackHandler {
                        if (!context.justHideSoftInput()) {
                            showSearchBar = false
                        }
                    }
                    AppBarTextField(
                        value = searchStr,
                        onValueChange = { newValue -> vm.searchStrFlow.value = newValue.trim() },
                        hint = pageResources.getString(R.string.i18n_pages_search_by_app_name_or_id),
                        modifier = if (firstShowSearchBar) Modifier else Modifier.autoFocus(),
                    )
                } else {
                    TowLineText(
                        title = useSubs(subsItemId)?.name ?: subsItemId.toString(),
                        subtitle = pageResources.getString(R.string.i18n_pages_app_rules_da6a6d),
                        modifier = Modifier.noRippleClickable {
                            vm.resetKey.intValue++
                        }
                    )
                }
            }, actions = {
                AnimatedIconButton(
                    onClick = {
                        if (showSearchBar) {
                            if (vm.searchStrFlow.value.isEmpty()) {
                                showSearchBar = false
                            } else {
                                vm.searchStrFlow.value = ""
                            }
                        } else {
                            showSearchBar = true
                        }
                    },
                    id = R.drawable.ic_anim_search_close,
                    atEnd = showSearchBar,
                )
                PerfIconButton(
                    imageVector = PerfIcon.Sort,
                    onClick = {
                        expanded = true
                    },
                )
                Box(
                    modifier = Modifier.wrapContentSize(Alignment.TopStart)
                ) {
                    LiquidGlassDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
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
        },
        floatingActionButton = {
            if (LOCAL_SUBS_IDS.contains(subsItemId)) {
                FloatingActionButton(onClick = throttle {
                    mainVm.navigatePage(
                        UpsertRuleGroupRoute(
                            subsId = subsItemId,
                            groupKey = null,
                            appId = "",
                            forward = true,
                        )
                    )
                }) {
                    PerfIcon(
                        imageVector = PerfIcon.Add,
                    )
                }
            }
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(contentPadding),
            state = listState
        ) {
            items(appTripleList, { it.id }) { a ->
                val isLocked = remember(a.id, subsItemId, constraints) {
                    io.github.wskeei.swipegap.util.FocusLockUtils.isAppLocked(subsItemId, a.id)
                }
                SubsAppCard(
                    data = a,
                    isLocked = isLocked,
                    onClick = throttle {
                        context.justHideSoftInput()
                        mainVm.navigatePage(SubsAppGroupListRoute(subsItemId, a.id))
                    },
                    onValueChange = vm.viewModelScope.launchAsFn { enable ->
                        val newItem = a.appConfig?.copy(
                            enable = enable
                        ) ?: AppConfig(
                            enable = enable,
                            subsId = subsItemId,
                            appId = a.id,
                        )
                        DbSet.appConfigDao.insert(newItem)
                    },
                )
            }
            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                Spacer(modifier = Modifier.height(EmptyHeight))
                val firstLoading by vm.firstLoadingFlow.collectAsState()
                if (appTripleList.isEmpty() && !firstLoading) {
                    EmptyText(
                        text = if (searchStr.isNotEmpty()) {
                            if (vm.showAllAppFlow.collectAsState().value) pageResources.getString(R.string.i18n_pages_no_results) else pageResources.getString(R.string.i18n_pages_no_matches_try_different_filters)
                        } else {
                            pageResources.getString(R.string.i18n_pages_no_rules)
                        }
                    )
                    Spacer(modifier = Modifier.height(EmptyHeight / 2))
                }
            }
        }
    }
}
