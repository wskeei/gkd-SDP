package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.ActionLogRoute
import io.github.wskeei.swipegap.ui.ReviewMetric
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.rankingRoute
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.throttle

@Composable
fun useAnalyticsPage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    val languageTags = homeResources.configuration.locales.toLanguageTags()
    LaunchedEffect(languageTags, vm) { vm.onLanguageChanged(languageTags) }
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)

    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Analytics) {
                scrollKey.intValue++
            }
        }
    }

    val largeTitleCollapse by rememberHomeTitleCollapse { scrollState.value.toFloat() }

    return ScaffoldExt(
        navItem = BottomNavItem.Analytics,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                title = { Text(text = BottomNavItem.Analytics.label) },
                actions = {
                    LiquidGlassContainer(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = homeResources.getString(R.string.i18n_home_open_full_review),
                                onClick = throttle {
                                    mainVm.navigatePage(
                                        UsageGuardReviewRoute(
                                            vm.dashboardRangeFlow.value,
                                            vm.dashboardTrendMetricFlow.value,
                                        ),
                                    )
                                },
                            ),
                        shape = CircleShape,
                        variant = LiquidGlassPolicy.GlassVariant.Regular,
                        elevation = 6.dp,
                    ) {
                        Text(
                            text = homeResources.getString(R.string.i18n_home_full_review),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        val selectedRange by vm.dashboardRangeFlow.collectAsState()
        val selectedTrendMetric by vm.dashboardTrendMetricFlow.collectAsState()
        val selectedBreakdownTab by vm.dashboardBreakdownTabFlow.collectAsState()
        val state by vm.dashboardSnapshotFlow.collectAsState()
        val palette = rememberAnalyticsPalette()
        val fontScale = LocalDensity.current.fontScale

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
                    collapseFraction = { largeTitleCollapse },
                )

                // Global Time Range Selector
                val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
                AdaptiveSegmentedSelector(
                    items = ranges,
                    selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                    labelProvider = { it.label },
                    onSelect = { _, range -> vm.updateDashboardRange(range) },
                )

                Text(
                    text = HomePhrase.SCOPE.text(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                val current = state.forRange(selectedRange)
                if (current !is DashboardState.Ready) {
                    DashboardStatus(current) { vm.retryDashboard(selectedRange) }
                } else {
                    val snapshot = current.snapshot
                    val m = snapshot.heroMetrics

                    fun openReview(metric: ReviewMetric, period: Int? = null, cancelled: Boolean = false) {
                        mainVm.navigatePage(
                            UsageGuardReviewRoute(
                                selectedRange,
                                metric,
                                periodIndex = period,
                                cancellations = cancelled,
                            ),
                        )
                    }

                    if (snapshot.isEmpty) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = LiquidGlassShapes.Tile,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = HomePhrase.EMPTY.text(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

                    // 1. Hero 3 Event Counts (Successful requests, Cancelled requests, Blocks shown)
                    val requestCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        AnalyticsKpiCard(
                            title = HomePhrase.REQUESTS.text(),
                            value = "${m.requestCount}",
                            onClick = { openReview(ReviewMetric.USAGE_RATIO) },
                            unit = homeResources.getString(R.string.i18n_home_occurrences),
                            supporting = homeResources.getString(
                                R.string.i18n_home_total_requested_min,
                                m.totalRequestedMinutes.toString(),
                            ),
                            accent = palette.request,
                            modifier = cardModifier,
                        )
                    }
                    val cancelledCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        AnalyticsKpiCard(
                            title = homeResources.getString(R.string.i18n_home_times_you_stepped_away),
                            value = "${m.resistedCount}",
                            onClick = { openReview(ReviewMetric.USAGE_RATIO, cancelled = true) },
                            unit = homeResources.getString(R.string.i18n_home_occurrences),
                            supporting = if (m.resistRateText != "—") {
                                homeResources.getString(
                                    R.string.i18n_home_share_of_attempts_abandoned,
                                    m.resistRateText,
                                )
                            } else {
                                homeResources.getString(R.string.i18n_home_chose_not_to_open_the_app)
                            },
                            accent = palette.resist,
                            modifier = cardModifier,
                        )
                    }
                    val blocksCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        AnalyticsKpiCard(
                            title = homeResources.getString(R.string.i18n_home_blocks_alt),
                            value = "${m.interceptCount}",
                            onClick = { openReview(ReviewMetric.INTERCEPT_INTERVAL) },
                            unit = homeResources.getString(R.string.i18n_home_occurrences),
                            supporting = homeResources.getString(
                                R.string.i18n_home_valid_intervals,
                                m.validInterceptIntervals.toString(),
                            ),
                            accent = palette.intercept,
                            modifier = cardModifier,
                        )
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        when {
                            fontScale >= 1.65f -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    requestCard(Modifier.fillMaxWidth())
                                    cancelledCard(Modifier.fillMaxWidth())
                                    blocksCard(Modifier.fillMaxWidth())
                                }
                            }
                            maxWidth >= 460.dp && fontScale <= 1.25f -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    requestCard(Modifier.weight(1f).fillMaxHeight())
                                    cancelledCard(Modifier.weight(1f).fillMaxHeight())
                                    blocksCard(Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        requestCard(Modifier.weight(1f).fillMaxHeight())
                                        cancelledCard(Modifier.weight(1f).fillMaxHeight())
                                    }
                                    blocksCard(Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

                    Text(
                        text = HomePhrase.CANCEL_BASE.text(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )

                    // 2. Verifiable Period Average Change Summary (no up/down claims on totals)
                    val gapLines = snapshot.usageGapTrend.coverageText.lines().filter { it.isNotBlank() }
                    val periodDateContext = gapLines.filter { line ->
                        line.startsWith(HomePhrase.CURRENT.text()) || line.startsWith(HomePhrase.PREVIOUS.text())
                    }.joinToString("\n")
                    val gapCoverageSummary = gapLines.firstOrNull().orEmpty()
                    val interceptCoverageSummary = snapshot.interceptIntervalTrend.coverageText
                        .lineSequence()
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty()

                    AnalyticsSectionCard(
                        title = homeResources.getString(R.string.i18n_home_average_change_summary),
                        subtitle = periodDateContext.ifBlank {
                            homeResources.getString(R.string.i18n_home_both_periods_use_the_same_calculation)
                        },
                    ) {
                        val gapDeltaTile: @Composable (Modifier) -> Unit = { tileModifier ->
                            AverageChangeTile(
                                title = homeResources.getString(R.string.i18n_home_average_time_without_use),
                                currentValue = m.averageGapText,
                                comparisonText = if (m.gapDeltaText != "—") {
                                    homeResources.getString(
                                        R.string.i18n_home_previous_and_change,
                                        snapshot.usageGapTrend.previousAverageText,
                                        m.gapDeltaText,
                                    )
                                } else {
                                    homeResources.getString(R.string.i18n_home_no_comparable_previous_sample)
                                },
                                coverageLine = gapCoverageSummary,
                                accent = palette.resist,
                                onClick = { openReview(ReviewMetric.USAGE_GAP) },
                                modifier = tileModifier,
                            )
                        }
                        val interceptDeltaTile: @Composable (Modifier) -> Unit = { tileModifier ->
                            AverageChangeTile(
                                title = homeResources.getString(R.string.i18n_home_average_interval_between_blocks),
                                currentValue = m.averageInterceptIntervalText,
                                comparisonText = if (m.interceptDeltaText != "—") {
                                    homeResources.getString(
                                        R.string.i18n_home_previous_and_change,
                                        snapshot.interceptIntervalTrend.previousAverageText,
                                        m.interceptDeltaText,
                                    )
                                } else {
                                    homeResources.getString(R.string.i18n_home_no_comparable_previous_sample)
                                },
                                coverageLine = interceptCoverageSummary,
                                accent = palette.intercept,
                                onClick = { openReview(ReviewMetric.INTERCEPT_INTERVAL) },
                                modifier = tileModifier,
                            )
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (maxWidth >= 380.dp && fontScale <= 1.3f) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    gapDeltaTile(Modifier.weight(1f).fillMaxHeight())
                                    interceptDeltaTile(Modifier.weight(1f).fillMaxHeight())
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    gapDeltaTile(Modifier.fillMaxWidth())
                                    interceptDeltaTile(Modifier.fillMaxWidth())
                                }
                            }
                        }

                        Text(
                            text = homeResources.getString(R.string.i18n_home_totals_not_compared_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // 3. Rhythm Grouped Bar Chart
                    AnalyticsSectionCard(
                        title = homeResources.getString(R.string.i18n_home_activity_by_period),
                        subtitle = when (selectedRange) {
                            DigitalSelfDisciplineReviewPolicy.Range.Today -> homeResources.getString(R.string.i18n_home_compare_blocks_and_requests_across_six_periods)
                            DigitalSelfDisciplineReviewPolicy.Range.SevenDays -> homeResources.getString(R.string.i18n_home_daily_blocks_and_requests_over_the_last)
                            DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays -> homeResources.getString(R.string.i18n_home_compare_five_day_totals_over_the_last)
                        },
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PeakSummaryRow(
                                    accent = palette.request,
                                    label = "${HomePhrase.REQUESTS.text()} · ${m.peakTitle}",
                                    value = m.requestPeak,
                                )
                                PeakSummaryRow(
                                    accent = palette.intercept,
                                    label = "${HomePhrase.BLOCKS.text()} · ${m.peakTitle}",
                                    value = m.interceptPeak,
                                )
                            }
                        }
                        RhythmGroupedBarChart(
                            columns = snapshot.barColumns,
                            openPeriod = { index, blocks ->
                                openReview(
                                    if (blocks) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_RATIO,
                                    index,
                                )
                            },
                            semanticSummary = snapshot.barSemanticSummary,
                            textRows = snapshot.barTextRows,
                            palette = palette,
                            scopeKey = selectedRange.name,
                        )
                    }

                    // 4. Rankings & Breakdown
                    AnalyticsSectionCard(
                        title = homeResources.getString(R.string.i18n_home_breakdown),
                        subtitle = homeResources.getString(R.string.i18n_home_see_shares_by_source_frequently_used_app),
                    ) {
                        val tabs = HomeDashboardPolicy.BreakdownTab.entries
                        AdaptiveSegmentedSelector(
                            items = tabs,
                            selectedIndex = tabs.indexOf(selectedBreakdownTab).coerceAtLeast(0),
                            labelProvider = { it.label },
                            onSelect = { _, tab -> vm.updateDashboardBreakdownTab(tab) },
                        )
                        val slices = snapshot.slicesFor(selectedBreakdownTab)
                        val denominatorLabel = when (selectedBreakdownTab) {
                            HomeDashboardPolicy.BreakdownTab.TopApps -> HomePhrase.REQUESTS.text()
                            HomeDashboardPolicy.BreakdownTab.InterceptSources,
                            HomeDashboardPolicy.BreakdownTab.InterceptTargets -> HomePhrase.BLOCKS.text()
                            HomeDashboardPolicy.BreakdownTab.RequestTags -> HomePhrase.TAGS.text()
                        }
                        Text(
                            text = homeResources.getString(
                                R.string.i18n_home_breakdown_denominator,
                                denominatorLabel,
                                slices.sumOf { it.count }.toString(),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (selectedBreakdownTab == HomeDashboardPolicy.BreakdownTab.RequestTags) {
                            Text(
                                text = HomePhrase.TAG_BASE.text(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BreakdownDonutSection(
                            slices = slices,
                            openSlice = { slice ->
                                mainVm.navigatePage(
                                    rankingRoute(
                                        selectedRange,
                                        selectedBreakdownTab,
                                        slices,
                                        slice,
                                    ),
                                )
                            },
                            semanticSummary = snapshot.breakdownSemanticSummary(selectedBreakdownTab),
                            emptyText = when (selectedBreakdownTab) {
                                HomeDashboardPolicy.BreakdownTab.InterceptTargets,
                                HomeDashboardPolicy.BreakdownTab.InterceptSources -> homeResources.getString(
                                    R.string.i18n_home_no_blocks_recorded,
                                    selectedRange.label,
                                )
                                HomeDashboardPolicy.BreakdownTab.TopApps -> homeResources.getString(
                                    R.string.i18n_home_no_frequent_apps_recorded,
                                    selectedRange.label,
                                )
                                HomeDashboardPolicy.BreakdownTab.RequestTags -> homeResources.getString(
                                    R.string.i18n_home_no_request_tags_recorded,
                                    selectedRange.label,
                                )
                            },
                            palette = palette,
                            scopeKey = "${selectedRange.name}_${selectedBreakdownTab.name}",
                        )
                    }

                    // 5. Intervals, Total Authorized Time & Automatic Actions
                    val longestGapCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        AnalyticsKpiCard(
                            title = HomePhrase.GAP.text(),
                            value = m.longestGapText,
                            onClick = { openReview(ReviewMetric.USAGE_GAP) },
                            unit = null,
                            supporting = homeResources.getString(R.string.i18n_home_time_between_consecutive_requests),
                            accent = palette.resist,
                            modifier = cardModifier,
                        )
                    }
                    val grantCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        AnalyticsKpiCard(
                            title = HomePhrase.GRANT.text(),
                            value = m.totalUsedDurationText,
                            onClick = { openReview(ReviewMetric.USAGE_RATIO) },
                            unit = null,
                            supporting = homeResources.getString(
                                R.string.i18n_home_ended_active_summary,
                                m.endedCount.toString(),
                                m.activeCount.toString(),
                            ),
                            accent = palette.request,
                            modifier = cardModifier,
                        )
                    }
                    val longestBlockCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        AnalyticsKpiCard(
                            title = HomePhrase.LONG_BLOCK.text(),
                            value = m.longestBlockText,
                            onClick = { openReview(ReviewMetric.INTERCEPT_INTERVAL) },
                            unit = null,
                            supporting = homeResources.getString(
                                R.string.i18n_home_valid_intervals,
                                m.validInterceptIntervals.toString(),
                            ),
                            accent = palette.intercept,
                            modifier = cardModifier,
                        )
                    }
                    val autoActionCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        AnalyticsKpiCard(
                            title = HomePhrase.AUTO.text(),
                            value = m.autoActionCount?.toString() ?: "—",
                            onClick = { mainVm.navigatePage(ActionLogRoute()) },
                            unit = if (m.autoActionCount != null) {
                                homeResources.getString(R.string.i18n_home_occurrences)
                            } else {
                                null
                            },
                            supporting = if (m.autoActionCount == null) {
                                homeResources.getString(R.string.i18n_home_optional_data_unavailable)
                            } else {
                                homeResources.getString(R.string.i18n_home_open_rule_activity)
                            },
                            accent = palette.warning,
                            modifier = cardModifier,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (fontScale >= 1.65f) {
                            longestGapCard(Modifier.fillMaxWidth())
                            grantCard(Modifier.fillMaxWidth())
                            longestBlockCard(Modifier.fillMaxWidth())
                            autoActionCard(Modifier.fillMaxWidth())
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                longestGapCard(Modifier.weight(1f).fillMaxHeight())
                                grantCard(Modifier.weight(1f).fillMaxHeight())
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                longestBlockCard(Modifier.weight(1f).fillMaxHeight())
                                autoActionCard(Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                        Text(
                            text = HomePhrase.GRANT_NOTE.text(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    // 6. Rhythm Trend Line Chart
                    AnalyticsSectionCard(
                        title = homeResources.getString(R.string.i18n_home_activity_trends),
                        subtitle = homeResources.getString(R.string.i18n_home_both_periods_use_the_same_calculation),
                    ) {
                        val metrics = listOf(
                            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO to homeResources.getString(R.string.i18n_home_interval_to_use_ratio),
                            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP to homeResources.getString(R.string.i18n_home_time_without_use),
                            DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL to homeResources.getString(R.string.i18n_home_time_between_blocks),
                        )
                        AdaptiveSegmentedSelector(
                            items = metrics,
                            selectedIndex = metrics.indexOfFirst { it.first == selectedTrendMetric }.coerceAtLeast(0),
                            labelProvider = { it.second },
                            onSelect = { _, (metric, _) -> vm.updateDashboardTrendMetric(metric) },
                        )
                        if (selectedTrendMetric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO) {
                            Text(
                                text = HomePhrase.FORMULA.text(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val accent = when (selectedTrendMetric) {
                            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> palette.ratio
                            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP -> palette.resist
                            DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> palette.intercept
                        }
                        RhythmLineTrendChart(
                            presentation = snapshot.trendFor(selectedTrendMetric),
                            accentColor = accent,
                            palette = palette,
                            scopeKey = "${selectedRange.name}_${selectedTrendMetric.name}",
                        )
                        LiquidGlassTonalButton(onClick = { openReview(selectedTrendMetric) }) {
                            Text(HomePhrase.DETAILS.text())
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                        }
                    }
                }

                // Independent Sleep Estimates entry: always visible even when analytics fails or is loading.
                AnalyticsSectionCard(
                    title = homeResources.getString(R.string.i18n_home_sleep_estimates),
                    subtitle = homeResources.getString(R.string.i18n_home_review_your_last_phone_use_and_first),
                ) {
                    LiquidGlassTonalButton(onClick = { mainVm.navigatePage(SleepEstimateRoute) }) {
                        Text(homeResources.getString(R.string.i18n_home_view_sleep_records))
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            modifier = Modifier.size(18.dp),
                            contentDescription = null,
                        )
                    }
                }

                Text(
                    text = homeResources.getString(R.string.i18n_home_statistics_stay_on_this_device_this_review),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> AdaptiveSegmentedSelector(
    items: List<T>,
    selectedIndex: Int,
    labelProvider: (T) -> String,
    onSelect: (Int, T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeResources = LocalResources.current
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val maxNeededSegmentDp = items.maxOf { item ->
            val label = labelProvider(item)
            val charUnits = label.sumOf { ch -> if (ch.code >= 0x2E80) 15 else 9 }
            charUnits * fontScale + 18f
        }
        val availableSegmentDp = ((maxWidth.value - 6f) / items.size.coerceAtLeast(1)).coerceAtLeast(0f)
        val fitsSegmented = fontScale <= 1.3f && maxNeededSegmentDp <= availableSegmentDp

        if (fitsSegmented) {
            LiquidGlassSegmentedControl(
                items = items,
                selectedIndex = safeIndex,
                labelProvider = labelProvider,
                onSelect = onSelect,
                modifier = Modifier.minimumInteractiveComponentSize(),
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { index, item ->
                    val label = labelProvider(item)
                    val isSelected = index == safeIndex
                    LiquidGlassChip(
                        label = label,
                        selected = isSelected,
                        onClick = { onSelect(index, item) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics {
                                stateDescription = if (isSelected) {
                                    homeResources.getString(R.string.i18n_pages_selected, label)
                                } else {
                                    homeResources.getString(R.string.i18n_pages_not_selected, label)
                                }
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun AverageChangeTile(
    title: String,
    currentValue: String,
    comparisonText: String,
    coverageLine: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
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
                    modifier = Modifier.weight(1f),
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    contentDescription = null,
                )
            }
            Text(
                text = currentValue,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = comparisonText,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
            if (coverageLine.isNotBlank()) {
                Text(
                    text = coverageLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PeakSummaryRow(
    accent: Color,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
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
    onClick: (() -> Unit)? = null,
) {
    Card(
        modifier = if (onClick == null) modifier else modifier.clickable(role = Role.Button, onClick = onClick),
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
                )
                if (!unit.isNullOrBlank()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
internal fun DashboardStatus(state: DashboardState, retry: () -> Unit) {
    val homeResources = LocalResources.current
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state is DashboardState.Error) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_stats_unavailable_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = homeResources.getString(R.string.i18n_home_stats_unavailable_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LiquidGlassTonalButton(onClick = retry) {
                    Text(HomePhrase.RETRY.text())
                }
            } else {
                Text(
                    text = HomePhrase.LOADING.text(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = homeResources.getString(R.string.i18n_home_loading_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
