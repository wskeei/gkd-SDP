package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy.BreakdownTab
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy.HomeDashboardSnapshot
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.ReviewMetric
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

    return ScaffoldExt(
        navItem = BottomNavItem.Analytics,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                title = { Text(text = BottomNavItem.Analytics.label) },
                actions = {
                    TextButton(
                        onClick = throttle { mainVm.navigatePage(UsageGuardReviewRoute) },
                    ) {
                        Text("完整复盘")
                    }
                },
            )
        },
    ) { contentPadding ->
        val selectedRange by vm.dashboardRangeFlow.collectAsState()
        val selectedTrendMetric by vm.dashboardTrendMetricFlow.collectAsState()
        val selectedBreakdownTab by vm.dashboardBreakdownTabFlow.collectAsState()
        val snapshot by vm.dashboardSnapshotFlow.collectAsState()
        AnalyticsDashboard(
            snapshot = snapshot,
            range = selectedRange,
            trend = selectedTrendMetric,
            breakdown = selectedBreakdownTab,
            onRange = vm::updateDashboardRange,
            onTrend = vm::updateDashboardTrendMetric,
            onBreakdown = vm::updateDashboardBreakdownTab,
            modifier = Modifier
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = itemHorizontalPadding),
        )
    }
}

@Composable
internal fun AnalyticsDashboard(
    snapshot: HomeDashboardSnapshot,
    range: Range,
    trend: ReviewMetric,
    breakdown: BreakdownTab,
    onRange: (Range) -> Unit,
    onTrend: (ReviewMetric) -> Unit,
    onBreakdown: (BreakdownTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberAnalyticsPalette(rhythm = true)
    var heroMetric by rememberSaveable { mutableStateOf<ReviewMetric?>(null) }
    fun selectMetric(metric: ReviewMetric) {
        heroMetric = metric
        onTrend(metric)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AnalyticsPicker(Range.entries, range, { it.label }, onRange)
        // The filter and database result arrive on separate flows. Never relabel stale data.
        val current = snapshot.takeIf { it.range == range }
        RhythmHero(range, current, heroMetric, ::selectMetric)
        if (current?.isEmpty == true) AnalyticsExampleEntry()
        if (current != null && !current.isEmpty) {
            val m = current.heroMetrics
            if (m.requestCount > 0 || m.interceptCount > 0) {
                AnalyticsSectionCard(
                    title = current.peakDescription(),
                    subtitle = when (range) {
                        Range.Today -> "按时段统计次数，时段长度不同"
                        Range.SevenDays -> "每天的拦截与申请，含今日截至目前的记录"
                        Range.ThirtyDays -> "每 5 天一组，横轴标注各组起始日"
                    },
                ) {
                    RhythmGroupedBarChart(
                        columns = current.barColumns,
                        semanticSummary = current.barSemanticSummary,
                        textRows = current.barTextRows,
                        palette = palette,
                    )
                }
                AnalyticsSectionCard(
                    title = "节律变化",
                    subtitle = when (trend) {
                        ReviewMetric.USAGE_RATIO -> "每次申请前的未使用间隔 ÷ 申请时长，再取平均"
                        ReviewMetric.USAGE_GAP -> "从上次使用结束到再次申请的间隔"
                        ReviewMetric.INTERCEPT_INTERVAL -> "同一目标两次拦截之间的间隔"
                    },
                ) {
                    AnalyticsPicker(ReviewMetric.entries, trend, {
                        when (it) {
                            ReviewMetric.USAGE_RATIO -> "间用比"
                            ReviewMetric.USAGE_GAP -> "未使用间隔"
                            ReviewMetric.INTERCEPT_INTERVAL -> "拦截间隔"
                        }
                    }, ::selectMetric)
                    RhythmLineTrendChart(
                        presentation = current.trendFor(trend),
                        accentColor = when (trend) {
                            ReviewMetric.USAGE_RATIO -> palette.ratio
                            ReviewMetric.USAGE_GAP -> palette.resist
                            ReviewMetric.INTERCEPT_INTERVAL -> palette.intercept
                        },
                        palette = palette,
                    )
                }
                AnalyticsSectionCard(
                    title = "记录构成",
                    subtitle = when (breakdown) {
                        BreakdownTab.InterceptSources -> "只统计拦截，不含使用申请"
                        BreakdownTab.TopApps -> "合并统计拦截与申请，最多列出前五个目标"
                        BreakdownTab.RequestTags -> "按标签出现次数计算，一次申请可有多个标签"
                    },
                ) {
                    AnalyticsPicker(BreakdownTab.entries, breakdown, { it.label }, onBreakdown)
                    BreakdownDonutSection(
                        slices = current.slicesFor(breakdown),
                        semanticSummary = current.breakdownSemanticSummary(breakdown),
                        emptyText = "${range.label}暂无${breakdown.label}记录",
                        palette = palette,
                    )
                }
            }
            AnalyticsSectionCard(
                title = "使用明细",
                subtitle = "使用时长仅指申请后的记录，不代表整机亮屏时间",
            ) {
                MetricLine("自动规则执行", "${m.autoActionCount} 次")
                MetricLine("申请前放弃占比", m.resistRateText)
                MetricLine("累计申请", "${m.totalRequestedMinutes} 分钟")
                MetricLine("实际使用", m.totalUsedDurationText)
                MetricLine("已结束记录中提前结束", m.earlyExitRateText)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MetricLine("平均间用比", m.averageRatioText, m.ratioDeltaText)
                MetricLine("平均未使用间隔", m.averageGapText, m.gapDeltaText)
                MetricLine("平均拦截间隔", m.averageInterceptIntervalText, m.interceptDeltaText)
                MetricLine("有效拦截间隔", "${m.validInterceptIntervals} 条")
                MetricLine("两类记录中最长间隔", m.longestCalmGapText)
                if (m.peakPeriodCount > 0) {
                    MetricLine(
                        if (m.requestCount > 0) "申请高发时段" else "拦截高发区间",
                        "${m.peakPeriodLabel} · ${m.peakPeriodCount} 次",
                    )
                    Text(
                        text = m.peakHintText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = "统计仅在本机生成。缺失的间隔不计作 0。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(EmptyHeight))
    }
}

@Composable
private fun RhythmHero(
    range: Range,
    snapshot: HomeDashboardSnapshot?,
    metric: ReviewMetric?,
    onMetric: (ReviewMetric) -> Unit,
) {
    val options = remember(snapshot, range) {
        snapshot?.focusOptions() ?: listOf(
            AnalyticsFocus("${range.label} · 节律观察", "读取中", "正在更新本机记录"),
        )
    }
    val selected = options.indexOfFirst { it.metric == metric }.coerceAtLeast(0)
    val focus = options[selected]
    val next = if (options.size > 1) options[(selected + 1) % options.size] else null
    val dark = LocalDarkTheme.current
    val muted = Color(0xFFC3DDD9)
    val mint = Color(0xFF89F6D3)
    val base = if (dark) Color(0xFF0B2328) else Color(0xFF0B2C33)
    val gradient = remember(base) {
        Brush.linearGradient(listOf(base, Color(0xFF0A353A), Color(0xFF0A212C)))
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(gradient),
    ) {
        val largeText = LocalDensity.current.fontScale > 1.3f || maxWidth < 290.dp
        val orbitSize = if (largeText) 0.dp else (maxWidth * 0.40f).coerceAtMost(166.dp)
        val rotate = if (next?.metric != null) {
            Modifier.clickable(
                role = Role.Button,
                onClickLabel = "改看${next.label}",
                onClick = { onMetric(next.metric) },
            )
        } else {
            Modifier.semantics(mergeDescendants = true) {}
        }
        Column {
            Box(modifier = Modifier.fillMaxWidth().then(rotate)) {
                if (!largeText) {
                    AnalyticsOrbit(
                        range = range,
                        metric = focus.metric,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .size(orbitSize),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = orbitSize + 12.dp)
                        .heightIn(min = (orbitSize + 16.dp).coerceAtLeast(144.dp))
                        .padding(vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    Text(focus.label, style = MaterialTheme.typography.labelLarge, color = muted)
                    Text(
                        text = buildAnnotatedString {
                            val numeric = focus.value.any(Char::isDigit)
                            for (c in focus.value) {
                                if (!numeric || c.isDigit() || c == '.') append(c)
                                else withStyle(SpanStyle(fontSize = 16.sp)) { append(c) }
                            }
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(focus.context, style = MaterialTheme.typography.bodyMedium, color = mint)
                    if (next != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            options.indices.forEach { i ->
                                Spacer(
                                    modifier = Modifier
                                        .size(width = if (i == selected) 16.dp else 5.dp, height = 5.dp)
                                        .background(if (i == selected) mint else Color(0xFF62928D), CircleShape),
                                )
                            }
                            Text("点按切换", style = MaterialTheme.typography.labelSmall, color = muted)
                        }
                    }
                }
            }
            if (snapshot != null && !snapshot.isEmpty) {
                val m = snapshot.heroMetrics
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = Color(0x3349ECCA),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    listOf(
                        "拦截" to m.interceptCount,
                        "申请" to m.requestCount,
                        "放弃" to m.resistedCount,
                    ).forEach { (label, count) ->
                        Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = muted)
                            Text(
                                text = "$count 次",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
                snapshot.topTargetDescription()?.let { summary ->
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = mint,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> AnalyticsPicker(
    choices: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val compact = LocalDensity.current.fontScale > 1.3f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .background(colors.surfaceContainerHighest, shape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        choices.forEach { choice ->
            val active = selected == choice
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) colors.surface else Color.Transparent)
                    .selectable(active, role = Role.Tab, onClick = { onSelect(choice) })
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (compact) label(choice).replace(" ", "") else label(choice),
                    color = if (active) colors.onSurface else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MetricLine(label: String, value: String, delta: String = "—") {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
            )
            if (delta != "—") {
                Text(
                    text = "较上期 $delta",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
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
        shape = RoundedCornerShape(18.dp),
        colors = surfaceCardColors,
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
        shape = RoundedCornerShape(20.dp),
        colors = surfaceCardColors,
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
                    modifier = Modifier.semantics { heading() },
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
