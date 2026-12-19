package io.github.wskeei.swipegap.ui.home

import androidx.compose.ui.platform.LocalResources
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.update
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.Value
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.store.switchStoreEnableMatch
import io.github.wskeei.swipegap.ui.rememberPauseControls
import io.github.wskeei.swipegap.ui.SlowGroupRoute
import io.github.wskeei.swipegap.ui.UpsertRuleGroupRoute
import io.github.wskeei.swipegap.ui.component.AnimationFloatingActionButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassPullToRefreshBox
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.ScaffoldDialog
import io.github.wskeei.swipegap.ui.component.SubsItemCard
import io.github.wskeei.swipegap.ui.component.TextMenu
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.usePinnedScrollBehaviorState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.ui.component.rememberProtectedSubscriptions
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.UpdateTimeOption
import io.github.wskeei.swipegap.util.checkSubsUpdate
import io.github.wskeei.swipegap.util.deleteSubscription
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.getUpDownTransform
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.mapState
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubsMutex
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun useSubsManagePage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current

    val vm = viewModel<HomeVm>()
    val subItems by subsItemsFlow.collectAsState()
    val subsIdToRaw by subsMapFlow.collectAsState()

    var orderSubItems by remember {
        mutableStateOf(subItems)
    }
    LaunchedEffect(subItems) {
        orderSubItems = subItems
    }

    val refreshing by updateSubsMutex.state.collectAsState()
    val pullToRefreshState = rememberPullToRefreshState()
    var isSelectedMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    val draggedFlag = remember { Value(false) }
    LaunchedEffect(key1 = isSelectedMode) {
        if (!isSelectedMode && selectedIds.isNotEmpty()) {
            selectedIds = emptySet()
        }
    }
    BackHandler(isSelectedMode) {
        isSelectedMode = false
    }
    LaunchedEffect(key1 = subItems.size) {
        if (subItems.size <= 1) {
            isSelectedMode = false
        }
    }

    var showSettingsDlg by remember { mutableStateOf(false) }
    if (showSettingsDlg) {
        ScaffoldDialog(
            onClose = { showSettingsDlg = false },
            title = homeResources.getString(R.string.i18n_home_subscription_settings),
            content = {
                val store by storeFlow.collectAsState()
                TextMenu(
                    title = homeResources.getString(R.string.i18n_home_update_subscriptions),
                    option = UpdateTimeOption.objects.findOption(store.updateSubsInterval)
                ) {
                    storeFlow.update { s -> s.copy(updateSubsInterval = it.value) }
                }
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_battery_warning),
                    subtitle = homeResources.getString(R.string.i18n_home_ask_before_enabling_multiple_subscriptions),
                    checked = store.subsPowerWarn,
                    onCheckedChange = throttle<Boolean> {
                        storeFlow.update { s -> s.copy(subsPowerWarn = it) }
                    }
                )
            }
        )
    }

    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, lazyListState) = usePinnedScrollBehaviorState(scrollKey)
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val largeTitleCollapse by rememberHomeTitleCollapse { rangePx ->
        if (lazyListState.firstVisibleItemIndex > 0) rangePx else lazyListState.firstVisibleItemScrollOffset.toFloat()
    }
    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.SubsManage) {
                scrollKey.intValue++
            }
        }
    }
    return ScaffoldExt(
        navItem = BottomNavItem.SubsManage,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            val view = LocalView.current
            LaunchedEffect(isSelectedMode) {
                if (isSelectedMode) {
                    LiquidGlassHaptics.confirm(view)
                }
            }
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { if (isSelectedMode) 1f else largeTitleCollapse },
                navigationIcon = {
                AnimatedContent(
                    targetState = isSelectedMode,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(LiquidGlassMotion.colorTween(true)) togetherWith
                                fadeOut(LiquidGlassMotion.colorTween(true))
                        } else {
                            (fadeIn(LiquidGlassMotion.colorTween(false, 160)) +
                                scaleIn(
                                    initialScale = 0.85f,
                                    animationSpec = LiquidGlassMotion.snappySpring(false),
                                )) togetherWith fadeOut(LiquidGlassMotion.colorTween(false, 120))
                        }
                    },
                    label = "subs_nav_morph",
                ) { selecting ->
                    if (selecting) {
                        PerfIconButton(
                            imageVector = PerfIcon.Close,
                            contentDescription = homeResources.getString(R.string.i18n_home_clear_selection),
                            onClick = { isSelectedMode = false },
                        )
                    }
                }
            }, title = {
                AnimatedContent(
                    targetState = isSelectedMode to selectedIds.size,
                    transitionSpec = {
                        fadeIn(LiquidGlassMotion.colorTween(reduceMotion, 160)) togetherWith
                            fadeOut(LiquidGlassMotion.colorTween(reduceMotion, 120))
                    },
                    label = "subs_title_morph",
                ) { (selecting, count) ->
                    if (selecting) {
                        Text(
                            text = if (count > 0) homeResources.getString(R.string.i18n_home_selected_alt_alt, count.toString()) else homeResources.getString(R.string.i18n_home_select_subscriptions),
                        )
                    } else {
                        Text(
                            text = BottomNavItem.SubsManage.label,
                        )
                    }
                }
            }, actions = {
                var expanded by remember { mutableStateOf(false) }
                AnimatedContent(
                    targetState = isSelectedMode,
                    transitionSpec = { getUpDownTransform() },
                    contentAlignment = Alignment.TopEnd,
                ) {
                    Row {
                        if (it) {
                            val lockedIds by rememberProtectedSubscriptions()
                            val protectedIds = lockedIds + LOCAL_SUBS_ID
                            val canDeleteIds = selectedIds - protectedIds
                            if (canDeleteIds.isNotEmpty()) {
                                val text = homeResources.getString(R.string.i18n_home_delete_the_selected_subscriptions, canDeleteIds.size.toString()).let { s ->
                                    if (canDeleteIds.size < selectedIds.size) s + "\n\n" +
                                        homeResources.getString(R.string.pause_protected_subscriptions_kept) else s
                                }
                                PerfIconButton(
                                    imageVector = PerfIcon.Delete,
                                    contentDescription = homeResources.getString(R.string.i18n_home_delete_selected_subscriptions),
                                    onClick = vm.viewModelScope.launchAsFn {
                                        mainVm.dialogFlow.waitResult(
                                            title = homeResources.getString(R.string.i18n_home_delete_subscriptions),
                                            text = text,
                                            error = true,
                                        )
                                        deleteSubscription(*canDeleteIds.toLongArray())
                                        selectedIds = selectedIds - canDeleteIds
                                        if (selectedIds.isEmpty()) {
                                            isSelectedMode = false
                                        }
                                    },
                                )
                            }
                        } else {
                            val ruleSummary by ruleSummaryFlow.collectAsState()
                            AnimatedVisibility(
                                visible = ruleSummary.slowGroupCount > 0,
                                enter = scaleIn(),
                                exit = scaleOut(),
                            ) {
                                PerfIconButton(
                                    imageVector = PerfIcon.Eco,
                                    contentDescription = homeResources.getString(R.string.i18n_home_slow_rules),
                                    onClickLabel = homeResources.getString(R.string.i18n_home_view_list),
                                    onClick = throttle {
                                        mainVm.navigatePage(SlowGroupRoute)
                                    })
                            }
                            val scope = rememberCoroutineScope()
                            val enableMatch by remember {
                                storeFlow.mapState(scope) { s -> s.enableMatch }
                            }.collectAsState()
                            LiquidGlassActionCluster {
                                PerfIconButton(
                                    id = if (enableMatch) R.drawable.ic_flash_on else R.drawable.ic_flash_off,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        contentColor = if (!enableMatch) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            LocalContentColor.current
                                        }
                                    ),
                                    contentDescription = homeResources.getString(R.string.i18n_home_rule_matching) + if (enableMatch) homeResources.getString(R.string.i18n_home_enabled) else homeResources.getString(R.string.i18n_home_disabled),
                                    onClickLabel = homeResources.getString(R.string.i18n_home_toggle_setting),
                                    onClick = throttle { switchStoreEnableMatch() },
                                )
                                PerfIconButton(
                                    id = R.drawable.ic_page_info,
                                    contentDescription = homeResources.getString(R.string.i18n_home_subscription_settings),
                                    onClickLabel = homeResources.getString(R.string.i18n_home_open_settings_dialog),
                                    onClick = {
                                        showSettingsDlg = true
                                    })
                            }
                        }
                    }
                }
                PerfIconButton(
                    imageVector = PerfIcon.MoreVert,
                    contentDescription = homeResources.getString(R.string.i18n_home_more_actions),
                    onClick = {
                        if (updateSubsMutex.mutex.isLocked) {
                            toast(homeResources.getString(R.string.i18n_home_refreshing_subscriptions_try_again_shortly))
                        } else {
                            expanded = true
                        }
                    })
                Box(
                    modifier = Modifier.wrapContentSize(Alignment.TopStart)
                ) {
                    key(isSelectedMode) {
                        LiquidGlassDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                        ) {
                            if (isSelectedMode) {
                                DropdownMenuItem(
                                    text = {
                                        Text(text = homeResources.getString(R.string.i18n_home_select_all))
                                    },
                                    onClick = {
                                        expanded = false
                                        selectedIds = subItems.map { it.id }.toSet()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(text = homeResources.getString(R.string.i18n_home_invert_selection))
                                    },
                                    onClick = {
                                        expanded = false
                                        val newSelectedIds =
                                            subItems.map { it.id }.toSet() - selectedIds
                                        if (newSelectedIds.isEmpty()) {
                                            isSelectedMode = false
                                        }
                                        selectedIds = newSelectedIds
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(text = homeResources.getString(R.string.i18n_home_add_app_rule)) },
                                    onClick = throttle {
                                        expanded = false
                                        mainVm.navigatePage(
                                            UpsertRuleGroupRoute(
                                                subsId = LOCAL_SUBS_ID,
                                                groupKey = null,
                                                appId = "",
                                                forward = true,
                                            )
                                        )
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = homeResources.getString(R.string.i18n_home_add_global_rule)) },
                                    onClick = throttle {
                                        expanded = false
                                        mainVm.navigatePage(
                                            UpsertRuleGroupRoute(
                                                subsId = LOCAL_SUBS_ID,
                                                groupKey = null,
                                                appId = null,
                                                forward = true,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            })
        },
        floatingActionButton = {
            AnimationFloatingActionButton(
                contentDescription = homeResources.getString(R.string.i18n_home_add_subscription),
                onClickLabel = homeResources.getString(R.string.i18n_home_open_add_subscription_dialog),
                visible = !isSelectedMode,
                onClick = {
                    if (updateSubsMutex.mutex.isLocked) {
                        toast(homeResources.getString(R.string.i18n_home_refreshing_subscriptions_try_again_shortly_alt))
                    } else {
                        mainVm.viewModelScope.launchTry {
                            val url = mainVm.inputSubsLinkOption.getResult() ?: return@launchTry
                            mainVm.addOrModifySubs(url)
                        }
                    }
                },
                imageVector = PerfIcon.Add,
            )
        },
    ) { contentPadding ->
        val pauseControls = rememberPauseControls()
        val lockedIds by rememberProtectedSubscriptions()
        val reorderableLazyColumnState =
            rememberReorderableLazyListState(lazyListState) { from, to ->
                // Only subscription rows carry Long keys. Ignore section headers and feature cards.
                val fromId = from.key as? Long ?: return@rememberReorderableLazyListState
                val toId = to.key as? Long ?: return@rememberReorderableLazyListState
                val fromIdx = orderSubItems.indexOfFirst { it.id == fromId }
                val toIdx = orderSubItems.indexOfFirst { it.id == toId }
                if (fromIdx !in orderSubItems.indices || toIdx !in orderSubItems.indices) {
                    return@rememberReorderableLazyListState
                }
                orderSubItems = orderSubItems.toMutableList().apply {
                    add(toIdx, removeAt(fromIdx))
                    forEachIndexed { index, subsItem ->
                        if (subsItem.order != index) {
                            this[index] = subsItem.copy(order = index)
                        }
                    }
                }
                draggedFlag.value = true
            }
        LiquidGlassPullToRefreshBox(
            modifier = Modifier.padding(top = contentPadding.calculateTopPadding()),
            state = pullToRefreshState,
            isRefreshing = refreshing,
            onRefresh = { checkSubsUpdate(true) },
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .liquidGlassContentWidth()
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                ) {
                    item(key = "large_title", contentType = "large_title") {
                        LiquidGlassLargeTitle(
                            title = BottomNavItem.SubsManage.label,
                            collapseFraction = { if (isSelectedMode) 1f else largeTitleCollapse },
                            modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                        )
                    }
                    item(key = "pause_intro") {
                        Text(
                            text = homeResources.getString(R.string.pause_hub_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = itemHorizontalPadding, vertical = 8.dp),
                        )
                    }
                    pauseControls.primary(this)
                    item(key = "subscriptions_heading") {
                        LiquidGlassSectionHeader(title = homeResources.getString(R.string.i18n_home_subscriptions))
                    }
                    itemsIndexed(orderSubItems, { _, subItem -> subItem.id }) { index, subItem ->
                        val canDrag = !refreshing && orderSubItems.size > 1
                        val isLocked = subItem.id in lockedIds
                        ReorderableItem(
                            state = reorderableLazyColumnState,
                            key = subItem.id,
                            enabled = canDrag,
                        ) {
                            val interactionSource = remember { MutableInteractionSource() }
                            SubsItemCard(
                                modifier = Modifier.longPressDraggableHandle(
                                    enabled = canDrag,
                                    interactionSource = interactionSource,
                                    onDragStarted = {
                                        if (orderSubItems.size > 1 && !isSelectedMode) {
                                            isSelectedMode = true
                                            selectedIds = setOf(subItem.id)
                                        }
                                    },
                                    onDragStopped = {
                                        if (draggedFlag.value) {
                                            draggedFlag.value = false
                                            isSelectedMode = false
                                            selectedIds = emptySet()
                                        }
                                        val changeItems = orderSubItems.filter { newItem ->
                                            subItems.find { oldItem -> oldItem.id == newItem.id }?.order != newItem.order
                                        }
                                        if (changeItems.isNotEmpty()) {
                                            vm.viewModelScope.launchTry {
                                                DbSet.subsItemDao.batchUpdateOrder(changeItems)
                                            }
                                        }
                                    },
                                ),
                                interactionSource = interactionSource,
                                subsItem = subItem,
                                subscription = subsIdToRaw[subItem.id],
                                index = index + 1,
                                isSelectedMode = isSelectedMode,
                                isSelected = selectedIds.contains(subItem.id),
                                isLocked = isLocked,
                                onCheckedChange = mainVm.viewModelScope.launchAsFn { checked ->
                                    if (checked && storeFlow.value.subsPowerWarn && !subItem.isLocal && usedSubsEntriesFlow.value.any { !it.subsItem.isLocal }) {
                                        mainVm.dialogFlow.waitResult(
                                            title = homeResources.getString(R.string.i18n_home_battery_warning),
                                            textContent = {
                                                Column {
                                                    Text(text = homeResources.getString(R.string.i18n_home_multiple_remote_subscriptions_may_run_duplicate_rules))
                                                    Text(
                                                        text = homeResources.getString(R.string.i18n_home_read_about_battery_use),
                                                        modifier = Modifier.clickable(onClick = throttle {
                                                            mainVm.dialogFlow.value = null
                                                            mainVm.openUrl(ProjectLinks.PERFORMANCE)
                                                        }),
                                                        textDecoration = TextDecoration.Underline,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            },
                                            confirmText = homeResources.getString(R.string.i18n_home_enable_anyway),
                                            error = true
                                        )
                                    }
                                    if (checked) {
                                        DbSet.subsItemDao.updateEnable(subItem.id, true)
                                    } else {
                                        // Recheck after the gesture. A newly locked child must stay active,
                                        // and a stale or denied request must not consume the daily allowance.
                                        val warning = DbSet.withTransaction {
                                            if (!DbSet.subsItemDao.canTurnOff(subItem.id, System.currentTimeMillis())) {
                                                return@withTransaction homeResources.getString(R.string.pause_cannot_turn_off)
                                            }
                                            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
                                            if (!attempt.allowed) {
                                                return@withTransaction homeResources.getString(
                                                    R.string.i18n_home_daily_disable_limit_reached_it_resets_at,
                                                    attempt.limit.toString(),
                                                )
                                            }
                                            DbSet.subsItemDao.updateEnable(subItem.id, false)
                                            null
                                        }
                                        if (warning != null) toast(warning)
                                    }
                                },
                                ruleProtection = { pauseControls.ruleProtection(subItem.id) },
                                onSelectedChange = {
                                    val newSelectedIds = if (selectedIds.contains(subItem.id)) {
                                        selectedIds.toMutableSet().apply {
                                            remove(subItem.id)
                                        }
                                    } else {
                                        selectedIds + subItem.id
                                    }
                                    selectedIds = newSelectedIds
                                    if (newSelectedIds.isEmpty()) {
                                        isSelectedMode = false
                                    }
                                },
                            )
                        }
                    }
                    item(key = "protection_heading") {
                        LiquidGlassSectionHeader(title = homeResources.getString(R.string.i18n_home_locks_and_protection))
                    }
                    pauseControls.other(this)
                    item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                        Spacer(modifier = Modifier.height(EmptyHeight))
                    }
                }
            }
        }
    }
}
