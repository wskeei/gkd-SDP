package io.github.wskeei.swipegap.ui.home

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
import androidx.compose.ui.platform.LocalDensity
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
import io.github.wskeei.swipegap.ui.SlowGroupRoute
import io.github.wskeei.swipegap.ui.UpsertRuleGroupRoute
import io.github.wskeei.swipegap.ui.component.AnimationFloatingActionButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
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
import io.github.wskeei.swipegap.util.FocusLockUtils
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
    val mainVm = LocalMainViewModel.current

    val vm = viewModel<HomeVm>()
    val subItems by subsItemsFlow.collectAsState()
    val subsIdToRaw by subsMapFlow.collectAsState()
    val constraints by FocusLockUtils.allConstraintsFlow.collectAsState()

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
            title = "订阅设置",
            content = {
                val store by storeFlow.collectAsState()
                TextMenu(
                    title = "更新订阅",
                    option = UpdateTimeOption.objects.findOption(store.updateSubsInterval)
                ) {
                    storeFlow.update { s -> s.copy(updateSubsInterval = it.value) }
                }
                TextSwitch(
                    title = "耗电警告",
                    subtitle = "启用多条订阅时弹窗确认",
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
    val density = LocalDensity.current
    val collapseRangePx = with(density) { 44.dp.toPx() }
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val largeTitleScrollOffsetPx = if (lazyListState.firstVisibleItemIndex > 0) {
        collapseRangePx
    } else {
        lazyListState.firstVisibleItemScrollOffset.toFloat()
    }
    val largeTitleCollapse = LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
        scrollOffsetPx = largeTitleScrollOffsetPx,
        collapseRangePx = collapseRangePx,
        reduceMotion = reduceMotion,
    )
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
                inlineTitleAlpha = if (isSelectedMode) 1f else largeTitleCollapse,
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
                            contentDescription = "取消选择",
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
                            text = if (count > 0) "已选 $count 项" else "选择订阅",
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
                            val canDeleteIds = if (selectedIds.contains(LOCAL_SUBS_ID)) {
                                selectedIds - LOCAL_SUBS_ID
                            } else {
                                selectedIds
                            }
                            if (canDeleteIds.isNotEmpty()) {
                                val text = "确定删除所选 ${canDeleteIds.size} 个订阅?".let { s ->
                                    if (selectedIds.contains(LOCAL_SUBS_ID)) "$s\n\n注: 不包含本地订阅" else s
                                }
                                PerfIconButton(
                                    imageVector = PerfIcon.Delete,
                                    contentDescription = "删除选中订阅",
                                    onClick = vm.viewModelScope.launchAsFn {
                                        mainVm.dialogFlow.waitResult(
                                            title = "删除订阅",
                                            text = text,
                                            error = true,
                                        )
                                        deleteSubscription(*canDeleteIds.toLongArray())
                                        selectedIds = selectedIds - canDeleteIds
                                        if (selectedIds.size == canDeleteIds.size) {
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
                                    contentDescription = "缓慢查询规则列表",
                                    onClickLabel = "查看列表",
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
                                    contentDescription = "规则匹配" + if (enableMatch) "已启用" else "已禁用",
                                    onClickLabel = "切换开关",
                                    onClick = throttle { switchStoreEnableMatch() },
                                )
                                PerfIconButton(
                                    id = R.drawable.ic_page_info,
                                    contentDescription = "订阅设置",
                                    onClickLabel = "打开设置弹窗",
                                    onClick = {
                                        showSettingsDlg = true
                                    })
                            }
                        }
                    }
                }
                PerfIconButton(
                    imageVector = PerfIcon.MoreVert,
                    contentDescription = "更多操作",
                    onClick = {
                        if (updateSubsMutex.mutex.isLocked) {
                            toast("正在刷新订阅，请稍后操作")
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
                                        Text(text = "全选")
                                    },
                                    onClick = {
                                        expanded = false
                                        selectedIds = subItems.map { it.id }.toSet()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(text = "反选")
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
                                    text = { Text(text = "添加应用规则") },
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
                                    text = { Text(text = "添加全局规则") },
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
                contentDescription = "添加订阅",
                onClickLabel = "打开添加订阅弹窗",
                visible = !isSelectedMode,
                onClick = {
                    if (updateSubsMutex.mutex.isLocked) {
                        toast("正在刷新订阅,请稍后操作")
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
        val headerOffset = 1 // index 0 is the non-reorderable LiquidGlassLargeTitle item
        val reorderableLazyColumnState =
            rememberReorderableLazyListState(lazyListState) { from, to ->
                val fromIdx = from.index - headerOffset
                val toIdx = to.index - headerOffset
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
                            collapseFraction = if (isSelectedMode) 1f else largeTitleCollapse,
                            modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                        )
                    }
                    itemsIndexed(orderSubItems, { _, subItem -> subItem.id }) { index, subItem ->
                    val canDrag = !refreshing && orderSubItems.size > 1
                    val isLocked = remember(subItem.id, constraints) {
                        FocusLockUtils.isSubscriptionLocked(subItem.id)
                    }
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
                                        title = "耗电警告",
                                        textContent = {
                                            Column {
                                                Text(text = "启用多个远程订阅可能导致执行大量重复规则, 这可能造成规则执行卡顿以及多余耗电\n\n请认真考虑后再确认开启！！！\n")
                                                Text(
                                                    text = "查看耗电说明",
                                                    modifier = Modifier.clickable(onClick = throttle {
                                                        mainVm.dialogFlow.value = null
                                                        mainVm.openUrl(ProjectLinks.PERFORMANCE)
                                                    }),
                                                    textDecoration = TextDecoration.Underline,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        },
                                        confirmText = "仍然启用",
                                        error = true
                                    )
                                }
                                if (subItem.enable && !checked) {
                                    val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
                                    if (!attempt.allowed) {
                                        toast("今日关闭次数已用完（${attempt.limit} 次），将于明日 00:00 重置")
                                        return@launchAsFn
                                    }
                                }
                                DbSet.subsItemDao.updateEnable(subItem.id, checked)
                            },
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
                    item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                        Spacer(modifier = Modifier.height(EmptyHeight))
                    }
                }
            }
        }
    }
}
