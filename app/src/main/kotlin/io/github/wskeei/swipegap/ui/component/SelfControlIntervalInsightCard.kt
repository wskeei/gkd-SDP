package io.github.wskeei.swipegap.ui.component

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
                    "所选范围暂无可用样本；$coverageText；已加载的近 30 天数据会在切换范围时继续复用。"
                selectedSeries.aggregationApplied ->
                    "${selectedSeries.aggregationLabel}，每个时间桶显示桶内样本平均值；$coverageText。"
                else ->
                    "图表逐条显示所选范围的有效样本；$coverageText；文字明细与图表一一对应。"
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
            if (stats.sampleCount == 0) return "${window.label}暂无${metric.label()}样本 · $coverage。"
            val average = when (metric) {
                SelfControlInsightWindowPolicy.Metric.INTERVAL ->
                    stats.averageMs?.let { SelfControlIntervalPolicy.formatDurationCompact(it.toLong()) }
                SelfControlInsightWindowPolicy.Metric.USAGE_RATIO ->
                    formatValue(stats.averageRatio ?: 0.0, metric)
            } ?: "暂无"
            val median = when (metric) {
                SelfControlInsightWindowPolicy.Metric.INTERVAL ->
                    stats.medianMs?.let { SelfControlIntervalPolicy.formatDurationCompact(it.toLong()) }
                SelfControlInsightWindowPolicy.Metric.USAGE_RATIO ->
                    stats.medianRatio?.let { formatValue(it, metric) }
            } ?: "暂无"
            return "${window.label}${metric.label()}平均 $average · 中位 $median · $coverage。"
        }

        private fun coverageText(series: SelfControlInsightWindowPolicy.Series): String {
            val excluded = if (series.excludedSampleCount > 0) {
                " · 未纳入 ${series.excludedSampleCount} 条"
            } else {
                ""
            }
            return "总记录 ${series.rawSampleCount} 条 · 有效样本 ${series.stats.sampleCount} 条 · 图形点 ${series.points.size} 个$excluded"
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
                delta > 0.0 -> "本次比所选范围平均高 ${formatValue(kotlin.math.abs(delta), metric)}"
                delta < 0.0 -> "本次比所选范围平均低 ${formatValue(kotlin.math.abs(delta), metric)}"
                else -> "本次与所选范围平均相同"
            }
        }

        private fun valueFor(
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
            SelfControlInsightWindowPolicy.Metric.INTERVAL -> "间隔"
            SelfControlInsightWindowPolicy.Metric.USAGE_RATIO -> "间用比"
        }
    }
}

private fun SelfControlInsightWindowPolicy.Window.shortLabel(): String = when (this) {
    SelfControlInsightWindowPolicy.Window.LAST_24_HOURS -> "24小时"
    SelfControlInsightWindowPolicy.Window.LAST_7_DAYS -> "7天"
    SelfControlInsightWindowPolicy.Window.LAST_30_DAYS -> "30天"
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
    val sampleCountText = "${stats.sampleCount} 条"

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
                    text = if (supportsUsageRatio) "历史节奏趋势" else "最近间隔趋势",
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface,
                )
                if (!sectionExpanded && averageText != "—") {
                    Text(
                        text = "· ${selectedWindow.shortLabel()}均值 $averageText",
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
                    text = if (sectionExpanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = cs.primary,
                    contentDescription = if (sectionExpanded) "收起趋势" else "展开趋势",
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
                            label = "间隔时长",
                            selected = presentation.selectedMetric == SelfControlInsightWindowPolicy.Metric.INTERVAL,
                            onClick = {
                                onUserInteract()
                                onMetricSelected(SelfControlInsightWindowPolicy.Metric.INTERVAL)
                            },
                            modifier = Modifier.semantics { contentDescription = "统计间隔" },
                        )
                        LiquidGlassChip(
                            label = "间用比",
                            selected = presentation.selectedMetric == SelfControlInsightWindowPolicy.Metric.USAGE_RATIO,
                            onClick = {
                                onUserInteract()
                                onMetricSelected(SelfControlInsightWindowPolicy.Metric.USAGE_RATIO)
                            },
                            modifier = Modifier.semantics { contentDescription = "统计间用比" },
                        )
                    }
                }

                // 3-column scannable KPI tiles (Average | Median | Samples)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverlayMetricTile(
                        label = "${selectedWindow.shortLabel()}均值",
                        value = averageText,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayMetricTile(
                        label = "中位值",
                        value = medianText,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayMetricTile(
                        label = "有效样本",
                        value = sampleCountText,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Semantic comparison pill when current attempt is available
                presentation.comparisonText?.let { comparison ->
                    val isHigher = comparison.contains("高")
                    val isLower = comparison.contains("低")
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
                        } ?: "暂无可用值"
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
                                contentDescription = if (detailsExpanded) "收起图表文字明细" else "查看图表文字明细"
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (detailsExpanded) "收起数据明细" else "查看数据明细 (${presentation.textRows.size})",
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
                                            "${row.label} (${row.sampleCount}条)"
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
                                                text = "本次",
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
                        text = "${selectedWindow.label}暂无可用记录，切换更长时间范围可查看历史数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
