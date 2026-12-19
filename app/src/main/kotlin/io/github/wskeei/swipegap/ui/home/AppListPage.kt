package io.github.wskeei.swipegap.ui.home

import androidx.compose.ui.platform.LocalResources
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.permission.canQueryPkgState
import io.github.wskeei.swipegap.store.blockMatchAppListFlow
import io.github.wskeei.swipegap.ui.AppConfigRoute
import io.github.wskeei.swipegap.ui.EditBlockAppListRoute
import io.github.wskeei.swipegap.ui.component.AnimatedIconButton
import io.github.wskeei.swipegap.ui.component.AnimationFloatingActionButton
import io.github.wskeei.swipegap.ui.component.AppBarTextField
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.AppNameText
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassPullToRefreshBox
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.MenuGroupCard
import io.github.wskeei.swipegap.ui.component.MenuItemCheckbox
import io.github.wskeei.swipegap.ui.component.MenuItemRadioButton
import io.github.wskeei.swipegap.ui.component.PerfCheckbox
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.QueryPkgAuthCard
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.updateDialogOptions
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.appItemPadding
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AppGroupOption
import io.github.wskeei.swipegap.util.AppSortOption
import io.github.wskeei.swipegap.util.appListAuthAbnormalFlow
import io.github.wskeei.swipegap.util.getUpDownTransform
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.switchItem
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.updateAllAppInfo
import io.github.wskeei.swipegap.util.updateAppMutex

internal val APP_LIST_TITLE: String
    @Composable get() = androidx.compose.ui.res.stringResource(R.string.i18n_home_app_list)

@Serializable
data object AppListRoute : NavKey

@Composable
fun AppListPage() {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity

    val vm = viewModel<AppListVm>()
    val appInfos by vm.appInfosFlow.collectAsState()
    val searchStr by vm.searchStrFlow.collectAsState()
    val ruleSummary by ruleSummaryFlow.collectAsState()

    val globalDesc = if (ruleSummary.globalGroups.isNotEmpty()) {
        homeResources.getString(R.string.i18n_home_global, ruleSummary.globalGroups.size.toString())
    } else {
        null
    }
    val showSearchBar by vm.showSearchBarFlow.collectAsState()
    val refreshing by updateAppMutex.state.collectAsState()
    val pullToRefreshState = rememberPullToRefreshState()
    val editWhiteListMode by vm.editWhiteListModeFlow.collectAsState()
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, listState) = useListScrollState(scrollKey)
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val largeTitleCollapse by rememberHomeTitleCollapse { rangePx ->
        if (listState.firstVisibleItemIndex > 0) rangePx else listState.firstVisibleItemScrollOffset.toFloat()
    }
    LaunchedEffect(null) {
        listOf(
            canQueryPkgState.stateFlow,
            vm.appInfosFlow,
        ).forEach {
            launch {
                it.drop(1).collect {
                    scrollKey.intValue++
                }
            }
        }
    }

    fun goBack() {
        if (showSearchBar) {
            if (!context.justHideSoftInput()) {
                vm.showSearchBarFlow.value = false
            }
        } else if (editWhiteListMode) {
            vm.editWhiteListModeFlow.value = false
        } else {
            mainVm.popPage()
        }
    }

    // Outside search/edit let NavDisplay handle normal (including predictive) system back.
    BackHandler(enabled = showSearchBar || editWhiteListMode, onBack = ::goBack)
    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            DisposableEffect(null) {
                onDispose {
                    if (vm.searchStrFlow.value.isEmpty()) {
                        vm.showSearchBarFlow.value = false
                    }
                    vm.editWhiteListModeFlow.value = false
                }
            }
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        contentDescription = homeResources.getString(R.string.i18n_home_back),
                        onClick = ::goBack,
                    )
                },
                inlineTitleAlpha = { if (showSearchBar || editWhiteListMode) 1f else largeTitleCollapse },
                title = {
                val firstShowSearchBar = remember { showSearchBar }
                AnimatedContent(
                    targetState = showSearchBar,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(LiquidGlassMotion.colorTween(true)) togetherWith
                                fadeOut(LiquidGlassMotion.colorTween(true))
                        } else {
                            (fadeIn(LiquidGlassMotion.colorTween(false, 180)) +
                                scaleIn(
                                    initialScale = 0.94f,
                                    animationSpec = LiquidGlassMotion.snappySpring(false),
                                )) togetherWith fadeOut(LiquidGlassMotion.colorTween(false, 120))
                        }
                    },
                    label = "applist_search_morph",
                ) { searching ->
                    if (searching) {
                        AppBarTextField(
                            value = searchStr,
                            onValueChange = { newValue -> vm.searchStrFlow.value = newValue.trim() },
                            hint = homeResources.getString(R.string.i18n_home_search_by_app_name_or_id),
                            modifier = if (firstShowSearchBar) Modifier else Modifier.autoFocus(),
                        )
                    } else {
                        val titleModifier = Modifier
                            .noRippleClickable(
                                onClick = throttle {
                                    scrollKey.intValue++
                                }
                            )
                        AnimatedContent(
                            targetState = editWhiteListMode,
                            transitionSpec = { getUpDownTransform() },
                        ) { localEditWhiteListMode ->
                            if (localEditWhiteListMode) {
                                Text(
                                    modifier = titleModifier,
                                    text = homeResources.getString(R.string.i18n_home_app_allowlist),
                                )
                            } else {
                                Text(
                                    modifier = titleModifier,
                                    text = APP_LIST_TITLE,
                                )
                            }
                        }
                    }
                }
            }, actions = {
                if (appListAuthAbnormalFlow.collectAsState().value) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.error) {
                        PerfIconButton(
                            imageVector = PerfIcon.WarningAmber,
                            contentDescription = canQueryPkgState.name + homeResources.getString(R.string.i18n_home_unavailable),
                            onClick = throttle {
                                mainVm.dialogFlow.updateDialogOptions(
                                    title = homeResources.getString(R.string.i18n_home_permission_issue),
                                    text = homeResources.getString(R.string.i18n_home_is_granted_but_android_returned_very_few, canQueryPkgState.name)
                                )
                            },
                        )
                    }
                }
                var expanded by remember { mutableStateOf(false) }
                LiquidGlassActionCluster {
                    PerfIconButton(
                        imageVector = PerfIcon.Block,
                        contentDescription = homeResources.getString(R.string.i18n_home_toggle_allowlist_editing),
                        onClickLabel = if (editWhiteListMode) homeResources.getString(R.string.i18n_home_finish_editing) else homeResources.getString(R.string.i18n_home_edit),
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = if (editWhiteListMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                LocalContentColor.current
                            }
                        ),
                        onClick = throttle {
                            vm.editWhiteListModeFlow.update { !it }
                        },
                    )
                    AnimatedIconButton(
                        onClick = throttle {
                            if (showSearchBar) {
                                if (vm.searchStrFlow.value.isEmpty()) {
                                    vm.showSearchBarFlow.value = false
                                } else {
                                    vm.searchStrFlow.value = ""
                                }
                            } else {
                                vm.showSearchBarFlow.value = true
                            }
                        },
                        id = R.drawable.ic_anim_search_close,
                        atEnd = showSearchBar,
                        contentDescription = if (showSearchBar) homeResources.getString(R.string.i18n_home_close_search) else homeResources.getString(R.string.i18n_home_search_apps),
                    )
                    PerfIconButton(
                        imageVector = PerfIcon.Sort,
                        contentDescription = homeResources.getString(R.string.i18n_home_sort_and_filter),
                        onClick = {
                            expanded = true
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .wrapContentSize(Alignment.TopStart)
                ) {
                    LiquidGlassDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        MenuGroupCard(inTop = true, title = homeResources.getString(R.string.i18n_home_sort)) {
                            var sortType by vm.sortTypeFlow.asMutableState()
                            AppSortOption.objects.forEach { option ->
                                MenuItemRadioButton(
                                    text = option.label,
                                    selected = sortType == option,
                                    onClick = { sortType = option },
                                )
                            }
                        }
                        MenuGroupCard(title = homeResources.getString(R.string.i18n_home_group)) {
                            var appGroupType by vm.appGroupTypeFlow.asMutableState()
                            AppGroupOption.normalObjects.forEach { option ->
                                val newValue = option.invert(appGroupType)
                                MenuItemCheckbox(
                                    enabled = newValue != 0,
                                    text = option.label,
                                    checked = option.include(appGroupType),
                                    onClick = { appGroupType = newValue },
                                )
                            }
                        }
                        MenuGroupCard(title = homeResources.getString(R.string.i18n_home_filter)) {
                            MenuItemCheckbox(
                                text = homeResources.getString(R.string.i18n_home_allowlist),
                                stateFlow = vm.showBlockAppFlow,
                            )
                        }
                    }
                }
            })
        },
        floatingActionButton = {
            AnimationFloatingActionButton(
                visible = editWhiteListMode,
                contentDescription = homeResources.getString(R.string.i18n_home_edit_allowlist),
                onClick = {
                    mainVm.navigatePage(EditBlockAppListRoute)
                },
                imageVector = PerfIcon.Edit,
            )
        }
    ) { contentPadding ->
        val canQueryPkg by canQueryPkgState.stateFlow.collectAsState()
        LiquidGlassPullToRefreshBox(
            modifier = Modifier.padding(top = contentPadding.calculateTopPadding()),
            state = pullToRefreshState,
            isRefreshing = refreshing,
            onRefresh = { updateAllAppInfo() },
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .liquidGlassContentWidth()
                        .fillMaxHeight(),
                    state = listState,
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                ) {
                    if (!showSearchBar && !editWhiteListMode) {
                        item(key = "large_title", contentType = "large_title") {
                            LiquidGlassLargeTitle(
                                title = APP_LIST_TITLE,
                                collapseFraction = { largeTitleCollapse },
                                modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                            )
                        }
                    }
                    if (!canQueryPkg) {
                    item(key = 1, contentType = 1) {
                        QueryPkgAuthCard()
                    }
                }
                items(appInfos, { it.id }) { appInfo ->
                    val desc = run {
                        if (editWhiteListMode) return@run null
                        val appGroups = ruleSummary.appIdToAllGroups[appInfo.id] ?: emptyList()
                        val appDesc = if (appGroups.isNotEmpty()) {
                            when (val disabledCount = appGroups.count { g -> !g.enable }) {
                                0 -> homeResources.getString(R.string.i18n_home_rule_groups, appGroups.size.toString())
                                appGroups.size -> homeResources.getString(R.string.i18n_home_rule_groups_off, appGroups.size.toString(), disabledCount.toString())
                                else -> {
                                    homeResources.getString(R.string.i18n_home_rule_groups_on_off, appGroups.size.toString(), (appGroups.size - disabledCount).toString(), disabledCount.toString())
                                }
                            }
                        } else {
                            null
                        }
                        if (globalDesc != null) {
                            if (appDesc != null) {
                                "$globalDesc/$appDesc"
                            } else {
                                globalDesc
                            }
                        } else {
                            appDesc
                        }
                    }
                    AppItemCard(
                        appInfo = appInfo,
                        desc = desc,
                    )
                }
                    item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                        Spacer(modifier = Modifier.height(EmptyHeight))
                        if (appInfos.isEmpty() && searchStr.isNotEmpty()) {
                            EmptyText(text = if (vm.appFilter.showAllAppFlow.collectAsState().value) homeResources.getString(R.string.i18n_home_no_results) else homeResources.getString(R.string.i18n_home_no_results_try_changing_the_filters))
                            Spacer(modifier = Modifier.height(EmptyHeight / 2))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppItemCard(
    appInfo: AppInfo,
    desc: String?,
) {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity
    val vm = viewModel<AppListVm>()
    val editWhiteListMode = vm.editWhiteListModeFlow.collectAsState().value
    val inWhiteList = blockMatchAppListFlow.collectAsState().value.contains(appInfo.id)
    Row(
        modifier = Modifier
            .clickable(
                onClick = throttle {
                    if (vm.editWhiteListModeFlow.value) {
                        blockMatchAppListFlow.update { it.switchItem(appInfo.id) }
                    } else {
                        context.justHideSoftInput()
                        mainVm.navigatePage(AppConfigRoute(appInfo.id))
                    }
                })
            .clearAndSetSemantics {
                contentDescription = if (editWhiteListMode) {
                    appInfo.name
                } else {
                    homeResources.getString(R.string.i18n_home_app, appInfo.name, desc ?: appInfo.id)
                }
                if (inWhiteList) {
                    stateDescription = homeResources.getString(R.string.i18n_home_on_the_allowlist)
                } else if (editWhiteListMode) {
                    stateDescription = homeResources.getString(R.string.i18n_home_not_on_the_allowlist)
                }
                onClick(
                    label = if (editWhiteListMode) if (inWhiteList) homeResources.getString(R.string.i18n_home_remove_from_allowlist) else homeResources.getString(R.string.i18n_home_add_to_allowlist) else homeResources.getString(R.string.i18n_home_open_rule_summary),
                    action = null
                )
            }
            .appItemPadding(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(appId = appInfo.id)
        Column(
            modifier = Modifier
                .weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            AppNameText(appInfo = appInfo)
            Text(
                text = desc ?: appInfo.id,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
        if (editWhiteListMode) {
            PerfCheckbox(
                key = appInfo.id,
                checked = inWhiteList,
            )
        } else if (inWhiteList) {
            PerfIcon(
                modifier = Modifier
                    .padding(2.dp)
                    .size(20.dp),
                imageVector = PerfIcon.Block,
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
