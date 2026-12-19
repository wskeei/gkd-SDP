package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.data.ActivityLog
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.component.AppNameText
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.FixedTimeText
import io.github.wskeei.swipegap.ui.component.LocalNumberCharWidth
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.measureNumberTextWidth
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.iconTextSize
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast

@Serializable
data object ActivityLogRoute : NavKey

@Composable
fun ActivityLogPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalActivity.current as MainActivity
    val mainVm = context.mainVm
    val vm = viewModel<ActivityLogVm>()

    val logCount by vm.logCountFlow.collectAsState()
    val list = vm.pagingDataFlow.collectAsLazyPagingItems()
    val resetKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, listState) = useListScrollState(resetKey, list.itemCount > 0)
    val timeTextWidth = measureNumberTextWidth(MaterialTheme.typography.bodySmall)

    LiquidGlassScaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection), topBar = {
        PerfTopAppBar(
            scrollBehavior = scrollBehavior,
            navigationIcon = {
                PerfIconButton(imageVector = PerfIcon.ArrowBack, onClick = {
                    mainVm.popPage()
                })
            },
            title = {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_screen_log),
                    modifier = Modifier.noRippleClickable { resetKey.intValue++ },
                )
            },
            actions = {
                if (logCount > 0) {
                    PerfIconButton(
                        imageVector = PerfIcon.Delete,
                        onClick = throttle(fn = vm.viewModelScope.launchAsFn {
                            mainVm.dialogFlow.waitResult(
                                title = pageResources.getString(R.string.i18n_pages_delete_log),
                                text = pageResources.getString(R.string.i18n_pages_delete_all_screen_logs),
                                error = true,
                            )
                            DbSet.activityLogDao.deleteAll()
                            toast(pageResources.getString(R.string.i18n_pages_deleted))
                        })
                    )
                }
            }
        )
    }) { contentPadding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(contentPadding),
            state = listState,
        ) {
            items(
                count = list.itemCount,
                key = list.itemKey { it.id }
            ) { i ->
                val actionLog = list[i] ?: return@items
                val lastActionLog = if (i > 0) list[i - 1] else null
                CompositionLocalProvider(
                    LocalNumberCharWidth provides timeTextWidth
                ) {
                    ActivityLogCard(i = i, activityLog = actionLog, lastActivityLog = lastActionLog)
                }
            }
            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                Spacer(modifier = Modifier.height(EmptyHeight))
                if (logCount == 0 && list.loadState.refresh !is LoadState.Loading) {
                    EmptyText(text = pageResources.getString(R.string.i18n_pages_no_data_yet))
                }
            }
        }
    }
}

@Composable
private fun ActivityLogCard(
    i: Int,
    activityLog: ActivityLog,
    lastActivityLog: ActivityLog?,
) {
    val mainVm = LocalMainViewModel.current
    val isDiffApp = activityLog.appId != lastActivityLog?.appId
    val verticalPadding = if (i == 0) 0.dp else if (isDiffApp) 12.dp else 8.dp
    val showActivityId = activityLog.showActivityId
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = itemHorizontalPadding / 2,
                end = itemHorizontalPadding / 2,
                top = verticalPadding
            )
    ) {
        if (isDiffApp) {
            Row(
                modifier = Modifier
                    .padding(start = itemHorizontalPadding / 4)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .clickable(onClick = throttle {
                        mainVm.navigatePage(
                            AppConfigRoute(
                                appId = activityLog.appId,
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
                    AppNameText(appId = activityLog.appId, modifier = Modifier.weight(1f))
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
                .clickable(onClick = {
                    mainVm.textFlow.value = listOfNotNull(
                        appInfoMapFlow.value[activityLog.appId]?.name,
                        activityLog.appId,
                        activityLog.showActivityId,
                    ).joinToString("\n")
                })
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(start = itemHorizontalPadding / 4)
        ) {
            Spacer(modifier = Modifier.width(2.dp))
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
                    text = activityLog.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium) {
                    if (showActivityId != null) {
                        Text(
                            text = showActivityId,
                            softWrap = false,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                    } else {
                        Text(
                            text = androidx.compose.ui.res.stringResource(R.string.i18n_pages_not_available),
                            color = LocalContentColor.current.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}