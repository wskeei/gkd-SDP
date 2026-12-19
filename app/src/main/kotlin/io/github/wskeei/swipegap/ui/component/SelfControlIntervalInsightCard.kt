package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.util.coreText
import io.github.wskeei.swipegap.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy

/** A request-only value which is intentionally kept out of historical samples and statistics. */
data class SelfControlInsightCurrentReference(
    val gapMs: Long?,
    val durationMinutes: Int? = null,
    val eventId: Long? = null,
)

data class SelfControlInsightChartPoint(
    val label: String,
    val value: Double,
    val sampleCount: Int,
    val isCurrent: Boolean,
    val bucketStartAt: Long = 0L,
)

data class SelfControlInsightTextRow(
    val label: String,
    val valueText: String,
    val sampleCount: Int,
    val isCurrent: Boolean,
)

/** Pure presentation model. It never reads Room or starts a clock. */
data class SelfControlInsightPresentation(
    val selectedWindow: SelfControlInsightWindowPolicy.Window,
    val selectedMetric: SelfControlInsightWindowPolicy.Metric,
    val selectedSeries: SelfControlInsightWindowPolicy.Series,
    val intervalSeriesByWindow: Map<SelfControlInsightWindowPolicy.Window, SelfControlInsightWindowPolicy.Series>,
    val ratioSeriesByWindow: Map<SelfControlInsightWindowPolicy.Window, SelfControlInsightWindowPolicy.Series>,
    val chartPoints: List<SelfControlInsightChartPoint>,
    val textRows: List<SelfControlInsightTextRow>,
    val semanticSummary: String,
    val comparisonText: String?,
    val supportingText: String,
) {
    companion object {
        fun from(
            samples: List<SelfControlInsightWindowPolicy.IntervalSample>,
            insightAnchorAt: Long,
            selectedWindow: SelfControlInsightWindowPolicy.Window =
                SelfControlInsightWindowPolicy.Window.LAST_24_HOURS,
            selectedMetric: SelfControlInsightWindowPolicy.Metric =
                SelfControlInsightWindowPolicy.Metric.INTERVAL,
            supportsUsageRatio: Boolean = false,
            currentReference: SelfControlInsightCurrentReference? = null,
            zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
        ): SelfControlInsightPresentation {
            val safeMetric = if (supportsUsageRatio) selectedMetric else {
                SelfControlInsightWindowPolicy.Metric.INTERVAL
            }
            val intervalSeries = SelfControlInsightWindowPolicy.Window.entries.associateWith { window ->
                SelfControlInsightWindowPolicy.aggregate(
                    samples = samples,
                    nowEpochMs = insightAnchorAt,
                    window = window,
                    metric = SelfControlInsightWindowPolicy.Metric.INTERVAL,
                    zoneId = zoneId,
                )
            }
            val ratioSeries = if (supportsUsageRatio) {
                SelfControlInsightWindowPolicy.Window.entries.associateWith { window ->
                    SelfControlInsightWindowPolicy.aggregate(
                        samples = samples,
                        nowEpochMs = insightAnchorAt,
                        window = window,
                        metric = SelfControlInsightWindowPolicy.Metric.USAGE_RATIO,
                        zoneId = zoneId,
                    )
                }
            } else {
                emptyMap()
            }
            val selectedSeries = (if (safeMetric == SelfControlInsightWindowPolicy.Metric.INTERVAL) {
                intervalSeries
            } else {
                ratioSeries
            })[selectedWindow] ?: SelfControlInsightWindowPolicy.aggregate(
                samples = emptyList(),
                nowEpochMs = insightAnchorAt,
                window = selectedWindow,
                metric = safeMetric,
                zoneId = zoneId,
            )
            val currentEventId = currentReference?.eventId
            val chartPoints = selectedSeries.points.map { point ->
                SelfControlInsightChartPoint(
                    label = point.label,
                    value = point.value,
                    sampleCount = point.sampleCount,
                    isCurrent = currentEventId != null && point.sourceIds.contains(currentEventId),
                    bucketStartAt = point.bucketStartAt,
                )
            }
            val textRows = chartPoints.map { point ->
                SelfControlInsightTextRow(
                    label = point.label,
                    valueText = formatValue(point.value, safeMetric),
                    sampleCount = point.sampleCount,
                    isCurrent = point.isCurrent,
                )
            }
            val comparisonText = comparisonText(currentReference, selectedSeries, safeMetric)
            val semanticSummary = semanticSummary(selectedSeries, selectedWindow, safeMetric)
            val coverageText = coverageText(selectedSeries)
            val supportingText = when {
                selectedSeries.stats.sampleCount == 0 ->
                    coreText(R.string.i18n_overlay_no_samples_in_this_range_switching_ranges_reuses_the_last, "所选范围暂无可用样本；%1\$s；已加载的近 30 天数据会在切换范围时继续复用。", coverageText)
                selectedSeries.aggregationApplied ->
                    coreText(R.string.i18n_overlay_each_time_bucket_shows_its_sample_mean, "%1\$s，每个时间桶显示桶内样本平均值；%2\$s。", selectedSeries.aggregationLabel, coverageText)
                else ->
                    coreText(R.string.i18n_overlay_the_chart_shows_each_valid_sample_in_the_selected_range_ea, "图表逐条显示所选范围的有效样本；%1\$s；文字明细与图表一一对应。", coverageText)
            }
            return SelfControlInsightPresentation(
                selectedWindow = selectedWindow,
                selectedMetric = safeMetric,
                selectedSeries = selectedSeries,
                intervalSeriesByWindow = intervalSeries,
                ratioSeriesByWindow = ratioSeries,
                chartPoints = chartPoints,
                textRows = textRows,
                semanticSummary = semanticSummary,
                comparisonText = comparisonText,
                supportingText = supportingText,
            )
        }

        fun withCurrentReference(
            base: SelfControlInsightPresentation,
            samples: List<SelfControlInsightWindowPolicy.IntervalSample>,
            insightAnchorAt: Long,
            selectedWindow: SelfControlInsightWindowPolicy.Window,
            currentReference: SelfControlInsightCurrentReference?,
        ): SelfControlInsightPresentation {
            val currentEventId = currentReference?.eventId
            val chartPoints = base.chartPoints.mapIndexed { index, point ->
                point.copy(
                    isCurrent = currentEventId != null &&
                        base.selectedSeries.points.getOrNull(index)
                            ?.sourceIds
                            ?.contains(currentEventId) == true,
                )
            }
            val textRows = base.textRows.mapIndexed { index, row ->
                row.copy(isCurrent = chartPoints.getOrNull(index)?.isCurrent == true)
            }
            return base.copy(
                chartPoints = chartPoints,
                textRows = textRows,
                comparisonText = comparisonText(
                    currentReference,
                    base.selectedSeries,
                    base.selectedMetric,
                ),
            )
        }

        private fun semanticSummary(
            series: SelfControlInsightWindowPolicy.Series,
            window: SelfControlInsightWindowPolicy.Window,
            metric: SelfControlInsightWindowPolicy.Metric,
        ): String {
            val stats = series.stats
            val coverage = coverageText(series)
            if (stats.sampleCount == 0) return coreText(R.string.i18n_overlay_no_samples_for, "%1\$s暂无%2\$s样本 · %3\$s。", window.label, metric.label(), coverage)
            val average = when (metric) {
                SelfControlInsightWindowPolicy.Metric.INTERVAL ->
                    stats.averageMs?.let { SelfControlIntervalPolicy.formatDurationCompact(it.toLong()) }
                SelfControlInsightWindowPolicy.Metric.USAGE_RATIO ->
                    formatValue(stats.averageRatio ?: 0.0, metric)
            } ?: coreText(R.string.i18n_overlay_not_available, "暂无")
            val median = when (metric) {
                SelfControlInsightWindowPolicy.Metric.INTERVAL ->
                    stats.medianMs?.let { SelfControlIntervalPolicy.formatDurationCompact(it.toLong()) }
                SelfControlInsightWindowPolicy.Metric.USAGE_RATIO ->
                    stats.medianRatio?.let { formatValue(it, metric) }
            } ?: coreText(R.string.i18n_overlay_not_available, "暂无")
            return coreText(R.string.i18n_overlay_mean_median, "%1\$s%2\$s平均 %3\$s · 中位 %4\$s · %5\$s。", window.label, metric.label(), average, median, coverage)
        }

        private fun coverageText(series: SelfControlInsightWindowPolicy.Series): String {
            val excluded = if (series.excludedSampleCount > 0) {
                coreText(R.string.i18n_overlay_excluded, " · 未纳入 %1\$s 条", series.excludedSampleCount)
            } else {
                ""
            }
            return coreText(R.string.i18n_overlay_records_valid_samples_chart_points, "总记录 %1\$s 条 · 有效样本 %2\$s 条 · 图形点 %3\$s 个%4\$s", series.rawSampleCount, series.stats.sampleCount, series.points.size, excluded)
        }

        internal fun comparisonText(
            current: SelfControlInsightCurrentReference?,
            series: SelfControlInsightWindowPolicy.Series,
            metric: SelfControlInsightWindowPolicy.Metric,
        ): String? {
            val currentValue = current?.let { valueFor(it, metric) } ?: return null
            val baseline = when (metric) {
                SelfControlInsightWindowPolicy.Metric.INTERVAL -> series.stats.averageMs?.toDouble()
                SelfControlInsightWindowPolicy.Metric.USAGE_RATIO -> series.stats.averageRatio
            } ?: return null
            val delta = currentValue - baseline
            if (!delta.isFinite()) return null
            return when {
                delta > 0.0 -> coreText(R.string.i18n_overlay_above_the_selected_mean_by, "本次比所选范围平均高 %1\$s", formatValue(kotlin.math.abs(delta), metric))
                delta < 0.0 -> coreText(R.string.i18n_overlay_below_the_selected_mean_by, "本次比所选范围平均低 %1\$s", formatValue(kotlin.math.abs(delta), metric))
                else -> coreText(R.string.i18n_overlay_matches_the_selected_mean, "本次与所选范围平均相同")
            }
        }

        internal fun valueFor(
            current: SelfControlInsightCurrentReference,
            metric: SelfControlInsightWindowPolicy.Metric,
        ): Double? = when (metric) {
            SelfControlInsightWindowPolicy.Metric.INTERVAL -> current.gapMs
                ?.takeIf { it >= 0L }
                ?.toDouble()
            SelfControlInsightWindowPolicy.Metric.USAGE_RATIO -> UsageRequestRhythmPolicy.ratio(
                current.gapMs,
                current.durationMinutes ?: 0,
            )
        }

        fun formatValue(
            value: Double,
            metric: SelfControlInsightWindowPolicy.Metric,
        ): String = when (metric) {
            SelfControlInsightWindowPolicy.Metric.INTERVAL ->
                SelfControlIntervalPolicy.formatDurationCompact(value.toLong())
            SelfControlInsightWindowPolicy.Metric.USAGE_RATIO ->
                "${UsageRequestRhythmPolicy.formatRatio(value) ?: "—"}×"
        }

        private fun SelfControlInsightWindowPolicy.Metric.label(): String = when (this) {
            SelfControlInsightWindowPolicy.Metric.INTERVAL -> coreText(R.string.i18n_overlay_interval, "间隔")
            SelfControlInsightWindowPolicy.Metric.USAGE_RATIO -> coreText(R.string.i18n_overlay_gap_to_use_ratio, "间用比")
        }
    }
}

private fun SelfControlInsightWindowPolicy.Window.shortLabel(): String = when (this) {
    SelfControlInsightWindowPolicy.Window.LAST_24_HOURS -> coreText(R.string.i18n_overlay_24h, "24小时")
    SelfControlInsightWindowPolicy.Window.LAST_7_DAYS -> coreText(R.string.i18n_overlay_7d, "7天")
    SelfControlInsightWindowPolicy.Window.LAST_30_DAYS -> coreText(R.string.i18n_overlay_30d, "30天")
}

@Composable
fun SelfControlIntervalInsightCard(
    samples: List<SelfControlInsightWindowPolicy.IntervalSample>,
    insightAnchorAt: Long,
    selectedWindow: SelfControlInsightWindowPolicy.Window,
    onWindowSelected: (SelfControlInsightWindowPolicy.Window) -> Unit,
    selectedMetric: SelfControlInsightWindowPolicy.Metric = SelfControlInsightWindowPolicy.Metric.INTERVAL,
    onMetricSelected: (SelfControlInsightWindowPolicy.Metric) -> Unit = {},
    supportsUsageRatio: Boolean = false,
    currentReference: SelfControlInsightCurrentReference? = null,
    defaultExpanded: Boolean = true,
    onUserInteract: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val basePresentation = remember(
        samples,
        insightAnchorAt,
        selectedWindow,
        selectedMetric,
        supportsUsageRatio,
    ) {
        SelfControlInsightPresentation.from(
            samples = samples,
            insightAnchorAt = insightAnchorAt,
            selectedWindow = selectedWindow,
            selectedMetric = selectedMetric,
            supportsUsageRatio = supportsUsageRatio,
        )
    }
    // The clock changes the comparison, not the selected historical event or any chart row.
    val marked = remember(basePresentation, currentReference?.eventId) {
        if (currentReference?.eventId == null) basePresentation
        else SelfControlInsightPresentation.withCurrentReference(
            basePresentation, samples, insightAnchorAt, selectedWindow, currentReference,
        )
    }
    val comparison = SelfControlInsightPresentation.comparisonText(
        currentReference, marked.selectedSeries, marked.selectedMetric,
    )
    val presentation = if (comparison == marked.comparisonText) marked else marked.copy(comparisonText = comparison)

    var sectionExpanded by remember(defaultExpanded) { mutableStateOf(defaultExpanded) }
    var detailsExpanded by remember(selectedWindow, presentation.selectedMetric) { mutableStateOf(false) }

    val stats = presentation.selectedSeries.stats
    val averageNumeric: Double? = when (presentation.selectedMetric) {
        SelfControlInsightWindowPolicy.Metric.INTERVAL -> stats.averageMs
        SelfControlInsightWindowPolicy.Metric.USAGE_RATIO -> stats.averageRatio
    }
    val averageText = averageNumeric?.let {
        SelfControlInsightPresentation.formatValue(it, presentation.selectedMetric)
    } ?: "—"
    val medianText = when (presentation.selectedMetric) {
        SelfControlInsightWindowPolicy.Metric.INTERVAL -> stats.medianMs?.let {
            SelfControlIntervalPolicy.formatDurationCompact(it.toLong())
        }
        SelfControlInsightWindowPolicy.Metric.USAGE_RATIO -> stats.medianRatio?.let {
            SelfControlInsightPresentation.formatValue(it, presentation.selectedMetric)
        }
    } ?: "—"
    val sampleCountText = app.getString(R.string.i18n_overlay_sample_count, stats.sampleCount.toString())

    val palette = LocalLiquidGlassPalette.current
    val cs = MaterialTheme.colorScheme
    val windows = SelfControlInsightWindowPolicy.Window.entries
    val selectedWindowIndex = windows.indexOf(selectedWindow).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(color = palette.cardHairlineBorder)

        // Compact header with collapse/expand trigger when collapsible
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    role = Role.Button,
                    onClick = {
                        onUserInteract()
                        sectionExpanded = !sectionExpanded
                    },
                )
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (supportsUsageRatio) app.getString(R.string.i18n_overlay_usage_rhythm) else app.getString(R.string.i18n_overlay_recent_intervals),
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface,
                )
                if (!sectionExpanded && averageText != "—") {
                    Text(
                        text = app.getString(R.string.i18n_overlay_chart_mean_marker, selectedWindow.shortLabel(), averageText),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (sectionExpanded) app.getString(R.string.i18n_overlay_collapse) else app.getString(R.string.i18n_overlay_expand),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = cs.primary,
                    contentDescription = if (sectionExpanded) app.getString(R.string.i18n_overlay_collapse_trend) else app.getString(R.string.i18n_overlay_expand_trend),
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(if (sectionExpanded) 90f else 0f),
                )
            }
        }

        AnimatedVisibility(visible = sectionExpanded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Fast, Apple-style segmented window switcher (24h | 7d | 30d)
                LiquidGlassSegmentedControl(
                    items = windows,
                    selectedIndex = selectedWindowIndex,
                    labelProvider = { it.shortLabel() },
                    onSelect = { _, window ->
                        onUserInteract()
                        onWindowSelected(window)
                    },
                )

                // Metric switcher pill row when Usage Ratio is supported
                if (supportsUsageRatio) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassChip(
                            label = app.getString(R.string.i18n_overlay_time_between_uses),
                            selected = presentation.selectedMetric == SelfControlInsightWindowPolicy.Metric.INTERVAL,
                            onClick = {
                                onUserInteract()
                                onMetricSelected(SelfControlInsightWindowPolicy.Metric.INTERVAL)
                            },
                            modifier = Modifier.semantics { contentDescription = app.getString(R.string.i18n_overlay_show_interval_statistics) },
                        )
                        LiquidGlassChip(
                            label = app.getString(R.string.i18n_overlay_gap_to_use_ratio),
                            selected = presentation.selectedMetric == SelfControlInsightWindowPolicy.Metric.USAGE_RATIO,
                            onClick = {
                                onUserInteract()
                                onMetricSelected(SelfControlInsightWindowPolicy.Metric.USAGE_RATIO)
                            },
                            modifier = Modifier.semantics { contentDescription = app.getString(R.string.i18n_overlay_show_gap_to_use_ratios) },
                        )
                    }
                }

                // 3-column scannable KPI tiles (Average | Median | Samples)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverlayMetricTile(
                        label = app.getString(R.string.i18n_overlay_window_mean_label, selectedWindow.shortLabel()),
                        value = averageText,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayMetricTile(
                        label = app.getString(R.string.i18n_overlay_median),
                        value = medianText,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayMetricTile(
                        label = app.getString(R.string.i18n_overlay_valid_samples),
                        value = sampleCountText,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Semantic comparison pill when current attempt is available
                presentation.comparisonText?.let { comparison ->
                    val current = currentReference?.let { SelfControlInsightPresentation.valueFor(it, presentation.selectedMetric) }
                    val direction = current?.let { value -> averageNumeric?.let { value.compareTo(it) } } ?: 0
                    val isHigher = direction > 0
                    val isLower = direction < 0
                    val (bg, fg) = when {
                        isHigher -> overlaySemanticPositiveContainer()
                        isLower -> overlaySemanticWarningContainer()
                        else -> cs.primaryContainer to cs.onPrimaryContainer
                    }
                    OverlayStatusPill(
                        text = comparison,
                        containerColor = bg,
                        contentColor = fg,
                    )
                }

                // Interactive 2D Liquid Glass Chart
                if (presentation.chartPoints.isNotEmpty()) {
                    val currentPointValue = currentReference?.let { current ->
                        when (presentation.selectedMetric) {
                            SelfControlInsightWindowPolicy.Metric.INTERVAL ->
                                current.gapMs?.takeIf { it >= 0L }
                                    ?.let(SelfControlIntervalPolicy::formatDurationCompact)
                            SelfControlInsightWindowPolicy.Metric.USAGE_RATIO ->
                                UsageRequestRhythmPolicy.ratio(
                                    current.gapMs,
                                    current.durationMinutes ?: 0,
                                )?.let {
                                    SelfControlInsightPresentation.formatValue(
                                        it,
                                        SelfControlInsightWindowPolicy.Metric.USAGE_RATIO,
                                    )
                                }
                        } ?: app.getString(R.string.i18n_overlay_no_value_available)
                    }
                    SelfControlWindowChart(
                        points = presentation.chartPoints,
                        metric = presentation.selectedMetric,
                        semanticSummary = presentation.semanticSummary,
                        currentPointLabel = presentation.chartPoints.firstOrNull { it.isCurrent }?.label,
                        currentPointValue = currentPointValue,
                        aggregationLabel = presentation.selectedSeries.aggregationLabel,
                        averageValue = averageNumeric,
                        onPointSelected = onUserInteract,
                    )

                    // Collapsible tabular text rows for accessibility & detail inspection
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    onUserInteract()
                                    detailsExpanded = !detailsExpanded
                                },
                            )
                            .semantics {
                                contentDescription = if (detailsExpanded) app.getString(R.string.i18n_overlay_hide_chart_data) else app.getString(R.string.i18n_overlay_view_chart_data)
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (detailsExpanded) app.getString(R.string.i18n_overlay_hide_data) else app.getString(R.string.i18n_overlay_view_data, presentation.textRows.size.toString()),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            tint = cs.primary,
                            contentDescription = null,
                            modifier = Modifier
                                .size(15.dp)
                                .rotate(if (detailsExpanded) 90f else 0f),
                        )
                    }

                    AnimatedVisibility(visible = detailsExpanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            presentation.textRows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (row.sampleCount > 1) {
                                            app.getString(R.string.i18n_overlay_n, row.label, row.sampleCount.toString())
                                        } else {
                                            row.label
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (row.isCurrent) cs.primary else cs.onSurfaceVariant,
                                        fontWeight = if (row.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (row.isCurrent) {
                                            Text(
                                                text = app.getString(R.string.i18n_overlay_current),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = overlaySemanticPositiveColor(),
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        Text(
                                            text = row.valueText,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = cs.onSurface,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = presentation.supportingText,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant.copy(alpha = 0.85f),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                } else {
                    Text(
                        text = app.getString(R.string.i18n_overlay_no_records_for_select_a_longer_range_to_see_previous_activ, selectedWindow.label),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
