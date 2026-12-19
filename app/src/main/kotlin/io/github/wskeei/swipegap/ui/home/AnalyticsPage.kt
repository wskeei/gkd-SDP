package io.github.wskeei.swipegap.ui.home

import androidx.compose.ui.platform.LocalResources
import io.github.wskeei.swipegap.R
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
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
                            .height(36.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = homeResources.getString(R.string.i18n_home_open_full_review),
                                onClick = throttle { mainVm.navigatePage(UsageGuardReviewRoute) },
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
                    collapseFraction = { largeTitleCollapse },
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
                        title = homeResources.getString(R.string.i18n_home_blocks_alt),
                        value = "${m.interceptCount}",
                        unit = homeResources.getString(R.string.i18n_home_occurrences),
                        supporting = if (m.autoActionCount > 0) {
                            homeResources.getString(R.string.i18n_home_automatic_actions, m.autoActionCount.toString())
                        } else {
                            homeResources.getString(R.string.i18n_home_valid_intervals, m.validInterceptIntervals.toString())
                        },
                        accent = palette.intercept,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = homeResources.getString(R.string.i18n_home_times_you_stepped_away),
                        value = "${m.resistedCount}",
                        unit = homeResources.getString(R.string.i18n_home_occurrences),
                        supporting = if (m.resistRateText != "—") {
                            homeResources.getString(R.string.i18n_home_share_of_attempts_abandoned, m.resistRateText)
                        } else {
                            homeResources.getString(R.string.i18n_home_chose_not_to_open_the_app)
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
                        title = homeResources.getString(R.string.i18n_home_usage_requests),
                        value = "${m.requestCount}",
                        unit = homeResources.getString(R.string.i18n_home_occurrences),
                        supporting = homeResources.getString(R.string.i18n_home_total_requested_min, m.totalRequestedMinutes.toString()),
                        accent = palette.request,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = homeResources.getString(R.string.i18n_home_average_interval_to_use_ratio),
                        value = m.averageRatioText,
                        unit = null,
                        supporting = if (m.ratioDeltaText != "—") {
                            homeResources.getString(R.string.i18n_home_previous_period_comparison, m.ratioDeltaText)
                        } else {
                            homeResources.getString(R.string.i18n_home_time_without_use_requested_time)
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
                title = homeResources.getString(R.string.i18n_home_activity_by_period),
                subtitle = when (selectedRange) {
                    DigitalSelfDisciplineReviewPolicy.Range.Today -> homeResources.getString(R.string.i18n_home_compare_blocks_and_requests_across_six_periods)
                    DigitalSelfDisciplineReviewPolicy.Range.SevenDays -> homeResources.getString(R.string.i18n_home_daily_blocks_and_requests_over_the_last)
                    DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays -> homeResources.getString(R.string.i18n_home_compare_five_day_totals_over_the_last)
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
                        title = homeResources.getString(R.string.i18n_home_average_time_without_use),
                        value = m.averageGapText,
                        unit = null,
                        supporting = if (m.longestCalmGapText != "—") {
                            homeResources.getString(R.string.i18n_home_longest_break, m.longestCalmGapText)
                        } else if (m.gapDeltaText != "—") {
                            homeResources.getString(R.string.i18n_home_previous_period_comparison_alt, m.gapDeltaText)
                        } else {
                            homeResources.getString(R.string.i18n_home_time_between_consecutive_requests)
                        },
                        accent = palette.resist,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = homeResources.getString(R.string.i18n_home_early_finish_rate),
                        value = m.earlyExitRateText,
                        unit = null,
                        supporting = homeResources.getString(R.string.i18n_home_actual_use, m.totalUsedDurationText),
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
                        title = homeResources.getString(R.string.i18n_home_average_interval_between_blocks),
                        value = m.averageInterceptIntervalText,
                        unit = null,
                        supporting = if (m.interceptDeltaText != "—") {
                            homeResources.getString(R.string.i18n_home_previous_period_comparison_alt_alt, m.interceptDeltaText)
                        } else {
                            homeResources.getString(R.string.i18n_home_valid_samples, m.validInterceptIntervals.toString())
                        },
                        accent = palette.request,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    AnalyticsKpiCard(
                        title = homeResources.getString(R.string.i18n_home_peak_period),
                        value = m.peakPeriodLabel,
                        unit = if (m.peakPeriodCount > 0) homeResources.getString(R.string.i18n_home_count_alt_alt, m.peakPeriodCount.toString()) else null,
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
                title = homeResources.getString(R.string.i18n_home_activity_trends),
                subtitle = homeResources.getString(R.string.i18n_home_both_periods_use_the_same_calculation),
            ) {
                val metrics = listOf(
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO to homeResources.getString(R.string.i18n_home_interval_to_use_ratio),
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP to homeResources.getString(R.string.i18n_home_time_without_use),
                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL to homeResources.getString(R.string.i18n_home_time_between_blocks),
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

            AnalyticsSectionCard(
                title = homeResources.getString(R.string.i18n_home_sleep_estimates),
                subtitle = homeResources.getString(R.string.i18n_home_review_your_last_phone_use_and_first),
            ) {
                LiquidGlassTonalButton(onClick = { mainVm.navigatePage(SleepEstimateRoute) }) {
                    Text(homeResources.getString(R.string.i18n_home_view_sleep_records))
                }
            }

            // 5. Breakdown Donut + Ranked Bars
            AnalyticsSectionCard(
                title = homeResources.getString(R.string.i18n_home_breakdown),
                subtitle = homeResources.getString(R.string.i18n_home_see_shares_by_source_frequently_used_app),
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
                        HomeDashboardPolicy.BreakdownTab.InterceptSources -> homeResources.getString(R.string.i18n_home_no_blocks_recorded, selectedRange.label)
                        HomeDashboardPolicy.BreakdownTab.TopApps -> homeResources.getString(R.string.i18n_home_no_frequent_apps_recorded, selectedRange.label)
                        HomeDashboardPolicy.BreakdownTab.RequestTags -> homeResources.getString(R.string.i18n_home_no_request_tags_recorded, selectedRange.label)
                    },
                    palette = palette,
                )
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
