package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.throttle

@Composable
fun useAnalyticsPage(): ScaffoldExt {
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)

    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Analytics) {
                scrollKey.intValue++
            }
        }
    }

    val density = LocalDensity.current
    val collapseRangePx = with(density) { 44.dp.toPx() }
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val largeTitleCollapse = LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
        scrollOffsetPx = scrollState.value.toFloat(),
        collapseRangePx = collapseRangePx,
        reduceMotion = reduceMotion,
    )

    return ScaffoldExt(
        navItem = BottomNavItem.Analytics,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = largeTitleCollapse,
                title = { Text(text = BottomNavItem.Analytics.label) },
                actions = {
                    LiquidGlassContainer(
                        modifier = Modifier
                            .height(36.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "进入完整复盘页面",
                                onClick = throttle { mainVm.navigatePage(UsageGuardReviewRoute) },
                            ),
                        shape = CircleShape,
                        variant = LiquidGlassPolicy.GlassVariant.Regular,
                        elevation = 6.dp,
                    ) {
                        Text(
                            text = "完整复盘",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        val selectedRange by vm.dashboardRangeFlow.collectAsState()
        val selectedTrendMetric by vm.dashboardTrendMetricFlow.collectAsState()
        val selectedBreakdownTab by vm.dashboardBreakdownTabFlow.collectAsState()
        val snapshot by vm.dashboardSnapshotFlow.collectAsState()
        val palette = rememberAnalyticsPalette()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(
                    top = contentPadding.calculateTopPadding() + 4.dp,
                    start = itemHorizontalPadding,
                    end = itemHorizontalPadding,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidGlassLargeTitle(
                    title = BottomNavItem.Analytics.label,
                    collapseFraction = largeTitleCollapse,
                )
            // Time Range Selector (Apple iOS 26 Liquid Glass Segmented Control)
            val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
            LiquidGlassSegmentedControl(
                items = ranges,
                selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                labelProvider = { it.label },
                onSelect = { _, range -> vm.updateDashboardRange(range) },
            )

            // 1. Primary 2x2 KPI Overview
            val m = snapshot.heroMetrics
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnalyticsKpiCard(
                        title = "拦截阻断",
                        value = "${m.interceptCount}",
                        unit = "次",
                        supporting = if (m.autoActionCount > 0) {
                            "自动规则执行 ${m.autoActionCount} 次"
                        } else {
                            "有效间隔 ${m.validInterceptIntervals} 条"
                        },
                        accent = palette.intercept,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = "主动劝退",
                        value = "${m.resistedCount}",
                        unit = "次",
                        supporting = if (m.resistRateText != "—") {
                            "放弃打开占比 ${m.resistRateText}"
                        } else {
                            "申请前选择放弃"
                        },
                        accent = palette.resist,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnalyticsKpiCard(
                        title = "使用申请",
                        value = "${m.requestCount}",
                        unit = "次",
                        supporting = "累计申请 ${m.totalRequestedMinutes} 分钟",
                        accent = palette.request,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = "平均间用比",
                        value = m.averageRatioText,
                        unit = null,
                        supporting = if (m.ratioDeltaText != "—") {
                            "较上一周期 ${m.ratioDeltaText}"
                        } else {
                            "未使用间隔 ÷ 申请时长"
                        },
                        accent = palette.ratio,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            // 2. Rhythm Grouped Bar Chart
            AnalyticsSectionCard(
                title = "节律分布",
                subtitle = when (selectedRange) {
                    DigitalSelfDisciplineReviewPolicy.Range.Today -> "今日 6 个时段的拦截与申请对比"
                    DigitalSelfDisciplineReviewPolicy.Range.SevenDays -> "近 7 天逐日拦截与申请对比"
                    DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays -> "近 30 天每 5 日聚合对比"
                },
            ) {
                RhythmGroupedBarChart(
                    columns = snapshot.barColumns,
                    semanticSummary = snapshot.barSemanticSummary,
                    textRows = snapshot.barTextRows,
                    palette = palette,
                )
            }

            // 3. Secondary Depth Metrics (2x2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnalyticsKpiCard(
                        title = "平均未使用间隔",
                        value = m.averageGapText,
                        unit = null,
                        supporting = if (m.longestCalmGapText != "—") {
                            "最长冷静 ${m.longestCalmGapText}"
                        } else if (m.gapDeltaText != "—") {
                            "较上期 ${m.gapDeltaText}"
                        } else {
                            "相邻申请的冷静间隔"
                        },
                        accent = palette.resist,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = "提前结束克制率",
                        value = m.earlyExitRateText,
                        unit = null,
                        supporting = "实际使用 ${m.totalUsedDurationText}",
                        accent = palette.intercept,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnalyticsKpiCard(
                        title = "平均拦截间隔",
                        value = m.averageInterceptIntervalText,
                        unit = null,
                        supporting = if (m.interceptDeltaText != "—") {
                            "较上一周期 ${m.interceptDeltaText}"
                        } else {
                            "有效样本 ${m.validInterceptIntervals} 条"
                        },
                        accent = palette.request,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = "集中高发时段",
                        value = m.peakPeriodLabel,
                        unit = if (m.peakPeriodCount > 0) "${m.peakPeriodCount} 次" else null,
                        supporting = m.peakHintText,
                        accent = palette.warning,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            // 4. Rhythm Trend Line Chart
            AnalyticsSectionCard(
                title = "节律趋势",
                subtitle = "本期与上一周期保持同一统计口径",
            ) {
                val metrics = listOf(
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO to "间用比",
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP to "未使用间隔",
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL to "拦截间隔",
                )
                LiquidGlassSegmentedControl(
                    items = metrics,
                    selectedIndex = metrics.indexOfFirst { it.first == selectedTrendMetric }.coerceAtLeast(0),
                    labelProvider = { it.second },
                    onSelect = { _, (metric, _) -> vm.updateDashboardTrendMetric(metric) },
                )
                val accent = when (selectedTrendMetric) {
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> palette.ratio
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP -> palette.resist
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> palette.intercept
                }
                RhythmLineTrendChart(
                    presentation = snapshot.trendFor(selectedTrendMetric),
                    accentColor = accent,
                    palette = palette,
                )
            }

            // 5. Breakdown Donut + Ranked Bars
            AnalyticsSectionCard(
                title = "构成透视",
                subtitle = "按来源、高频应用与申请标签查看占比",
            ) {
                val tabs = HomeDashboardPolicy.BreakdownTab.entries
                LiquidGlassSegmentedControl(
                    items = tabs,
                    selectedIndex = tabs.indexOf(selectedBreakdownTab).coerceAtLeast(0),
                    labelProvider = { it.label },
                    onSelect = { _, tab -> vm.updateDashboardBreakdownTab(tab) },
                )
                BreakdownDonutSection(
                    slices = snapshot.slicesFor(selectedBreakdownTab),
                    semanticSummary = snapshot.breakdownSemanticSummary(selectedBreakdownTab),
                    emptyText = when (selectedBreakdownTab) {
                        HomeDashboardPolicy.BreakdownTab.InterceptSources -> "${selectedRange.label}暂无拦截记录"
                        HomeDashboardPolicy.BreakdownTab.TopApps -> "${selectedRange.label}暂无高频应用记录"
                        HomeDashboardPolicy.BreakdownTab.RequestTags -> "${selectedRange.label}暂无申请标签记录"
                    },
                    palette = palette,
                )
            }

            Text(
                text = "统计仅在本机生成，复盘不是打分，只呈现真实使用节律。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }
    }
}

@Composable
internal fun AnalyticsKpiCard(
    title: String,
    value: String,
    unit: String?,
    supporting: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = LiquidGlassShapes.Tile,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!unit.isNullOrBlank()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AnalyticsSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}
