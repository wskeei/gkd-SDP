package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottomAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStartAxis
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.data.ActionLog
import io.github.wskeei.swipegap.data.ExcludeData
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.component.AppNameText
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.FixedTimeText
import io.github.wskeei.swipegap.ui.component.GroupNameText
import io.github.wskeei.swipegap.ui.component.LocalNumberCharWidth
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.TowLineText
import io.github.wskeei.swipegap.ui.component.animateListItem
import io.github.wskeei.swipegap.ui.component.measureNumberTextWidth
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.useSubs
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.iconTextSize
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.mapState
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast

@Serializable
data class ActionLogRoute(
    val subsId: Long? = null,
    val appId: String? = null,
) : NavKey

@Composable
fun ActionLogPage(route: ActionLogRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val subsId = route.subsId
    val appId = route.appId
    val mainVm = LocalMainViewModel.current
    val vm = viewModel { ActionLogVm(route) }


    val resetKey = rememberSaveable { mutableIntStateOf(0) }
    val list = vm.pagingDataFlow.collectAsLazyPagingItems()
    val (scrollBehavior, listState) = useListScrollState(resetKey, list.itemCount > 0)
    val timeTextWidth = measureNumberTextWidth(MaterialTheme.typography.bodySmall)

    LiquidGlassScaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection), topBar = {
        PerfTopAppBar(
            scrollBehavior = scrollBehavior,
            navigationIcon = {
                PerfIconButton(
                    imageVector = PerfIcon.ArrowBack,
                    onClick = {
                        mainVm.popPage()
                    },
                )
            },
            title = {
                val title = pageResources.getString(R.string.i18n_pages_rule_activity)
                val titleModifier = Modifier.noRippleClickable {
                    resetKey.intValue++
                }
                if (subsId != null) {
                    TowLineText(
                        title = title,
                        subtitle = useSubs(subsId)?.displayName ?: subsId.toString(),
                        modifier = titleModifier,
                    )
                } else if (appId != null) {
                    TowLineText(
                        title = title,
                        subtitle = appId,
                        showApp = true,
                        modifier = titleModifier,
                    )
                } else {
                    Text(
                        text = title,
                        modifier = titleModifier,
                    )
                }
            },
            actions = {
                if (list.itemCount > 0) {
                    PerfIconButton(
                        imageVector = PerfIcon.Delete,
                        onClick = throttle(fn = mainVm.viewModelScope.launchAsFn {
                            val text = if (subsId != null) {
                                pageResources.getString(R.string.i18n_pages_delete_all_rule_activity_for_this)
                            } else if (appId != null) {
                                pageResources.getString(R.string.i18n_pages_delete_all_rule_activity_for_this_c3a7a4)
                            } else {
                                pageResources.getString(R.string.i18n_pages_delete_all_rule_activity)
                            }
                            mainVm.dialogFlow.waitResult(
                                title = pageResources.getString(R.string.i18n_pages_delete_activity),
                                text = text,
                                error = true,
                            )
                            if (subsId != null) {
                                DbSet.actionLogDao.deleteSubsAll(subsId)
                            } else if (appId != null) {
                                DbSet.actionLogDao.deleteAppAll(appId)
                            } else {
                                DbSet.actionLogDao.deleteAll()
                            }
                            toast(pageResources.getString(R.string.i18n_pages_deleted))
                        })
                    )
                }
            })
    }, content = { contentPadding ->
        Column(modifier = Modifier.scaffoldPadding(contentPadding)) {
            val selectedTab by vm.selectedTabIndex.collectAsState()
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                divider = {}
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { vm.selectedTabIndex.value = 0 },
                    text = { Text(pageResources.getString(R.string.i18n_pages_activity_list)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { vm.selectedTabIndex.value = 1 },
                    text = { Text(pageResources.getString(R.string.i18n_pages_charts)) }
                )
            }

            if (selectedTab == 0) {
                CompositionLocalProvider(
                    LocalNumberCharWidth provides timeTextWidth
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                    ) {
                        items(
                            count = list.itemCount,
                            key = list.itemKey { c -> c.first.id }
                        ) { i ->
                            val item = list[i] ?: return@items
                            val lastItem = if (i > 0) list[i - 1] else null
                            ActionLogCard(
                                modifier = Modifier.animateListItem(),
                                i = i,
                                item = item,
                                lastItem = lastItem,
                                onClick = {
                                    vm.showActionLogFlow.value = item.first
                                },
                                subsId = subsId,
                                appId = appId,
                            )
                        }
                        item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                            Spacer(modifier = Modifier.height(EmptyHeight))
                            if (list.itemCount == 0 && list.loadState.refresh !is LoadState.Loading) {
                                EmptyText(text = pageResources.getString(R.string.i18n_pages_no_data_yet))
                            }
                        }
                    }
                }
            } else {
                ActionLogStatsView(vm)
            }
        }
    })

    vm.showActionLogFlow.collectAsState().value?.let {
        ActionLogDialog(
            vm = vm,
            actionLog = it,
            onDismissRequest = {
                vm.showActionLogFlow.value = null
            }
        )
    }
}

@Composable
private fun ActionLogStatsView(vm: ActionLogVm) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val statsUiState by vm.statsUiStateFlow.collectAsState()
    if (!statsUiState.hasAnyStats) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyText(text = pageResources.getString(R.string.i18n_pages_no_statistics_yet))
        }
        return
    }
    val stats = statsUiState.stats

    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(stats) {
        modelProducer.runTransaction {
            columnSeries {
                series(stats.map { it.count })
            }
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_rule_activity_over_the_last_14),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    CartesianChartHost(
                        chart = rememberCartesianChart(
                            rememberColumnCartesianLayer(
                                columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                    rememberLineComponent(
                                        color = MaterialTheme.colorScheme.primary,
                                        thickness = 12.dp,
                                    )
                                )
                            ),
                            startAxis = rememberStartAxis(),
                            bottomAxis = rememberBottomAxis(
                                valueFormatter = { x, _, _ ->
                                    stats.getOrNull(x.toInt())?.date?.substring(5) ?: ""
                                }
                            ),
                        ),
                        modelProducer = modelProducer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )
                }
            }
        }
        
        item {
            Text(
                text = pageResources.getString(R.string.i18n_pages_details),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleSmall
            )
        }
        
        items(stats.reversed()) { stat ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = stat.date, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = pageResources.getString(R.string.i18n_pages_triggers, stat.count.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
        }
        
        item {
            Spacer(modifier = Modifier.height(EmptyHeight))
        }
    }
}


@Composable
private fun ActionLogCard(
    modifier: Modifier = Modifier,
    i: Int,
    item: Triple<ActionLog, RawSubscription.RawGroupProps?, RawSubscription.RawRuleProps?>,
    lastItem: Triple<ActionLog, RawSubscription.RawGroupProps?, RawSubscription.RawRuleProps?>?,
    onClick: () -> Unit,
    subsId: Long?,
    appId: String?,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val (actionLog, group, rule) = item
    val lastActionLog = lastItem?.first
    val isDiffApp = actionLog.appId != lastActionLog?.appId
    val verticalPadding = if (i == 0) 0.dp else if (isDiffApp) 12.dp else 8.dp
    val subsIdToRaw by subsMapFlow.collectAsState()
    val subscription = subsIdToRaw[actionLog.subsId]
    val preset = builtInRulePreset(actionLog.subsId, actionLog.appId, group)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = itemHorizontalPadding / 2,
                end = itemHorizontalPadding / 2,
                top = verticalPadding
            )
    ) {
        if (isDiffApp && appId == null) {
            Row(
                modifier = Modifier
                    .padding(start = itemHorizontalPadding / 4)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .clickable(onClick = throttle {
                        mainVm.navigatePage(
                            AppConfigRoute(
                                appId = actionLog.appId,
                            )
                        )
                    })
                    .fillMaxWidth()
                    .padding(start = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                    Spacer(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary)
                            .size(4.dp)
                    )
                    AppNameText(appId = actionLog.appId, modifier = Modifier.weight(1f))
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        modifier = Modifier
                            .iconTextSize()
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .padding(start = itemHorizontalPadding / 4)
                .clickable(onClick = onClick)
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(start = itemHorizontalPadding / 4)
        ) {
            if (appId == null) {
                Spacer(modifier = Modifier.width(2.dp))
            }
            Spacer(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                FixedTimeText(
                    text = actionLog.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                val outcomePresentation = ActionLogPresentation.from(actionLog, pageResources::getString)
                Text(
                    text = "${outcomePresentation.outcomeTitle} · ${outcomePresentation.outcomeDescription}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (actionLog.outcome == ActionLog.OUTCOME_INTERCEPTED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.padding(top = 2.dp),
                )
                CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium) {
                    val showActivityId = actionLog.showActivityId
                    if (showActivityId != null) {
                        Text(
                            text = showActivityId,
                            softWrap = false,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                    } else {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_not_available),
                            color = LocalContentColor.current.copy(alpha = 0.5f),
                        )
                    }
                    if (subsId == null) {
                        Row(
                            modifier = Modifier.clickable(onClick = throttle {
                                if (subsItemsFlow.value.any { it.id == actionLog.subsId }) {
                                    mainVm.sheetSubsIdFlow.value = actionLog.subsId
                                } else {
                                    toast(pageResources.getString(R.string.i18n_pages_subscription_not_found))
                                }
                            })
                        ) {
                            Text(
                                text = actionLog.subsNameSnapshot?.takeUnless { it == subscription?.name }
                                    ?: subscription?.displayName
                                    ?: pageResources.getString(R.string.i18n_pages_id_value, actionLog.subsId.toString())
                            )
                            val lineHeightDp = LocalDensity.current.run {
                                LocalTextStyle.current.lineHeight.toDp()
                            }
                            Row(
                                modifier = Modifier
                                    .height(lineHeightDp)
                                    .padding(start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "v${item.first.subsVersion}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                                        .padding(horizontal = 2.dp),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val groupDesc = actionLog.groupNameSnapshot?.takeUnless { it == group?.name }
                            ?: preset?.displayGroupName
                            ?: group?.name
                            ?: pageResources.getString(R.string.i18n_pages_rule_group, actionLog.groupKey.toString())
                        val textColor = LocalContentColor.current.let {
                            if (group == null && actionLog.groupNameSnapshot == null) it.copy(alpha = 0.5f) else it
                        }
                        GroupNameText(
                            isGlobal = actionLog.groupType == SubsConfig.GlobalGroupType,
                            text = groupDesc,
                            color = textColor,
                        )
                        val ruleDesc = actionLog.ruleNameSnapshot?.takeUnless { it == rule?.name }
                            ?: rule?.let { preset?.displayRuleName(it) }
                            ?: rule?.name
                            ?: (if ((group?.rules?.size ?: 0) > 1) {
                            val keyDesc = actionLog.ruleKey?.let { "key=$it, " } ?: ""
                            "${keyDesc}index=${actionLog.ruleIndex + 1}"
                        } else {
                            null
                        })
                        if (ruleDesc != null) {
                            Text(
                                text = ruleDesc,
                                modifier = Modifier.padding(start = 8.dp),
                                color = LocalContentColor.current.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionLogDialog(
    vm: ViewModel,
    actionLog: ActionLog,
    onDismissRequest: () -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val scope = rememberCoroutineScope()
    val subsConfig = remember(actionLog) {
        (if (actionLog.groupType == SubsConfig.AppGroupType) {
            DbSet.subsConfigDao.queryAppGroupTypeConfig(
                actionLog.subsId, actionLog.appId, actionLog.groupKey
            )
        } else {
            DbSet.subsConfigDao.queryGlobalGroupTypeConfig(actionLog.subsId, actionLog.groupKey)
        }).stateIn(vm.viewModelScope, SharingStarted.Eagerly, null)
    }.collectAsState().value

    val oldExclude = remember(subsConfig?.exclude) {
        ExcludeData.parse(subsConfig?.exclude)
    }
    val subscriptionMap by subsMapFlow.collectAsState()
    val currentSubscription = subscriptionMap[actionLog.subsId]
    val currentGroup = currentSubscription?.let { subscription ->
        if (actionLog.groupType == SubsConfig.AppGroupType) {
            subscription.apps
                .find { app -> app.id == actionLog.appId }
                ?.groups
                ?.find { group -> group.key == actionLog.groupKey }
        } else if (actionLog.groupType == SubsConfig.GlobalGroupType) {
            subscription.globalGroups.find { group -> group.key == actionLog.groupKey }
        } else {
            null
        }
    }
    val currentRule = currentGroup?.rules?.let { rules ->
        if (actionLog.ruleKey != null) {
            rules.find { rule -> rule.key == actionLog.ruleKey }
        } else {
            rules.getOrNull(actionLog.ruleIndex)
        }
    }
    val preset = builtInRulePreset(actionLog.subsId, actionLog.appId, currentGroup)
    val displaySubscriptionName = presentationName(
        snapshot = actionLog.subsNameSnapshot?.takeUnless { it == currentSubscription?.name },
        current = currentSubscription?.displayName,
        fallback = pageResources.getString(R.string.i18n_pages_id_value, actionLog.subsId.toString()),
    )
    val displayGroupName = presentationName(
        snapshot = actionLog.groupNameSnapshot?.takeUnless { it == currentGroup?.name },
        current = preset?.displayGroupName ?: currentGroup?.name,
        fallback = pageResources.getString(R.string.i18n_pages_rule_group, actionLog.groupKey.toString()),
    )
    val displayRuleName = presentationName(
        snapshot = actionLog.ruleNameSnapshot?.takeUnless { it == currentRule?.name },
        current = currentRule?.let { preset?.displayRuleName(it) ?: it.name },
        fallback = actionLog.ruleKey?.let { "key=$it" } ?: "index=${actionLog.ruleIndex + 1}",
    )

    Dialog(onDismissRequest = onDismissRequest) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            ItemText(
                text = pageResources.getString(R.string.i18n_pages_view_rule_group),
                onClick = {
                    onDismissRequest()
                    if (actionLog.groupType == SubsConfig.AppGroupType) {
                        mainVm.navigatePage(
                            SubsAppGroupListRoute(
                                actionLog.subsId, actionLog.appId, actionLog.groupKey
                            )
                        )
                    } else if (actionLog.groupType == SubsConfig.GlobalGroupType) {
                        mainVm.navigatePage(
                            SubsGlobalGroupListRoute(
                                actionLog.subsId, actionLog.groupKey
                            )
                        )
                    }
                }
            )
            HorizontalDivider()

            val presentation = ActionLogPresentation.from(actionLog, pageResources::getString)
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = presentation.outcomeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (actionLog.outcome == ActionLog.OUTCOME_INTERCEPTED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Text(
                    text = presentation.outcomeDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_rule, displayRuleName),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_subscription_v, displaySubscriptionName, actionLog.subsVersion.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_rule_group_18df9c, displayGroupName),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_rule_id_grouptype_groupkey, actionLog.groupType.toString(), actionLog.groupKey.toString()) +
                        "index=${actionLog.ruleIndex}, ${actionLog.ruleKey?.let { "key=$it" } ?: pageResources.getString(R.string.i18n_pages_no_key_set)}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            HorizontalDivider()

            if (actionLog.groupType == SubsConfig.GlobalGroupType) {
                val subs = remember(actionLog.subsId) {
                    subsMapFlow.mapState(scope) { it[actionLog.subsId] }
                }.collectAsState().value
                val group = subs?.globalGroups?.find { g -> g.key == actionLog.groupKey }
                val appChecked = if (group != null) {
                    getGlobalGroupChecked(
                        subs,
                        oldExclude,
                        group,
                        actionLog.appId,
                    )
                } else {
                    null
                }
                if (appChecked != null) {
                    ItemText(
                        text = if (appChecked) pageResources.getString(R.string.i18n_pages_disable_in_this_app) else pageResources.getString(R.string.i18n_pages_undo_disable_in_this_app),
                        onClick = vm.viewModelScope.launchAsFn {
                            val subsConfig = subsConfig ?: SubsConfig(
                                type = SubsConfig.GlobalGroupType,
                                subsId = actionLog.subsId,
                                groupKey = actionLog.groupKey,
                            )
                            val newSubsConfig = subsConfig.copy(
                                exclude = oldExclude
                                    .copy(
                                        appIds = oldExclude.appIds
                                            .toMutableMap()
                                            .apply {
                                                set(actionLog.appId, appChecked)
                                            })
                                    .stringify()
                            )
                            DbSet.subsConfigDao.insert(newSubsConfig)
                            toast(pageResources.getString(R.string.i18n_pages_updated))
                        }
                    )
                    HorizontalDivider()
                }
            }

            if (actionLog.activityId != null) {
                val disabled =
                    oldExclude.activityIds.contains(actionLog.appId to actionLog.activityId)
                ItemText(
                    text = if (disabled) pageResources.getString(R.string.i18n_pages_undo_disable_on_this_screen) else pageResources.getString(R.string.i18n_pages_disable_on_this_screen),
                    onClick = vm.viewModelScope.launchAsFn {
                        val subsConfig = if (actionLog.groupType == SubsConfig.AppGroupType) {
                            subsConfig ?: SubsConfig(
                                type = SubsConfig.AppGroupType,
                                subsId = actionLog.subsId,
                                appId = actionLog.appId,
                                groupKey = actionLog.groupKey,
                            )
                        } else {
                            subsConfig ?: SubsConfig(
                                type = SubsConfig.GlobalGroupType,
                                subsId = actionLog.subsId,
                                groupKey = actionLog.groupKey,
                            )
                        }
                        val newSubsConfig = subsConfig.copy(
                            exclude = oldExclude
                                .switch(
                                    actionLog.appId,
                                    actionLog.activityId
                                )
                                .stringify()
                        )
                        DbSet.subsConfigDao.insert(newSubsConfig)
                        toast(pageResources.getString(R.string.i18n_pages_updated))
                    }
                )
                HorizontalDivider()
            }
        }
    }
}

private fun presentationName(
    snapshot: String?,
    current: String?,
    fallback: String,
): String = snapshot?.trim().takeUnless { it.isNullOrEmpty() }
    ?: current?.trim().takeUnless { it.isNullOrEmpty() }
    ?: fallback

@Composable
fun ItemText(
    text: String,
    color: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    val modifier = Modifier
        .clickable(onClick = throttle(onClick))
        .fillMaxWidth()
        .padding(16.dp)
    Text(
        modifier = modifier,
        text = text,
        color = color,
    )
}
