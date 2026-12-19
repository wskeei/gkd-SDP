package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.home.HomePhrase
import io.github.wskeei.swipegap.util.coreText

import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Pure text and chart data for the digital self-discipline review page. */
object DigitalSelfDisciplineReviewPresentation {
    const val MAX_TREND_POINTS = 30
    val emptyText: String get() = coreText(R.string.i18n_pages_no_valid_samples_to_plot_in, "所选范围暂无可绘制的有效样本")

    data class MetricCard(
        val label: String,
        val value: String,
        val supportingText: String? = null,
    )

    data class CoverageRow(
        val text: String,
    )

    data class TrendPoint(
        val label: String,
        val value: Double?,
        val sampleCount: Int,
        val occurredAt: Long,
    )

    data class TrendPresentation(
        val metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
        val metricLabel: String,
        val currentAverageText: String,
        val previousAverageText: String,
        val deltaText: String,
        val coverageText: String,
        val points: List<TrendPoint>,
        val textRows: List<String>,
        val semanticSummary: String,
        val empty: Boolean,
    )

    data class RankedBar(
        val label: String,
        val countText: String,
        val shareText: String,
        val share: Float,
    )

    data class RecentRow(
        val primaryText: String,
        val secondaryText: String,
    )

    data class PagePresentation(
        val overview: List<MetricCard>,
        val coverage: CoverageRow,
        val trend: TrendPresentation,
        val distributions: List<Pair<String, List<RankedBar>>>,
        val recentRows: List<RecentRow>,
    )

    data class ChartPoint(
        val label: String,
        val valueMs: Long,
    )

    fun defaultMetric(type: DigitalSelfDisciplineReviewPolicy.ReviewType): DigitalSelfDisciplineReviewPolicy.ReviewMetric =
        if (type == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) {
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO
        } else {
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL
        }

    fun trend(
        summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
        metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric = defaultMetric(summary.reviewType),
        zoneId: ZoneId = summary.bounds.zoneId,
    ): TrendPresentation {
        val safeMetric = when {
            summary.reviewType == DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt ->
                DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL
            metric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL ->
                DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO
            else -> metric
        }
        val rows = summary.trendIntervals.mapNotNull { item ->
            valueFor(item, safeMetric)?.let { item to it }
        }
        val points = when {
            summary.range == DigitalSelfDisciplineReviewPolicy.Range.Today && rows.size <= 24 ->
                rows.map { (item, value) ->
                    TrendPoint(
                        label = formatTime(item.occurredAt, zoneId),
                        value = value,
                        sampleCount = 1,
                        occurredAt = item.occurredAt,
                    )
                }
            summary.range == DigitalSelfDisciplineReviewPolicy.Range.Today ->
                bucketByHour(rows, summary, zoneId)
            else -> summary.dailyBuckets.map { day ->
                val ratio = safeMetric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO
                TrendPoint(
                    label = day.date.format(DateTimeFormatter.ofPattern("MM-dd", Locale.ROOT)),
                    value = if (ratio) day.ratioAverage else day.averageMs?.toDouble(),
                    sampleCount = if (ratio) day.validRatioCount else day.validIntervalCount,
                    occurredAt = day.date.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                )
            }
        }
        val average = metricValue(summary, safeMetric)
        val previous = when (safeMetric) {
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO ->
                summary.comparison.previousRatioAverage
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP,
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL ->
                summary.comparison.previousIntervalAverageMs?.toDouble()
        }
        val delta = when (safeMetric) {
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO ->
                summary.comparison.ratioDelta
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP,
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL ->
                summary.comparison.intervalDeltaMs?.toDouble()
        }
        val currentText = formatMetricValue(average, safeMetric)
        val previousText = formatMetricValue(previous, safeMetric)
        val deltaText = when {
            delta == null -> "—"
            delta == 0.0 -> HomePhrase.NO_CHANGE.text()
            delta > 0.0 -> "+${formatMetricValue(delta, safeMetric)}"
            else -> "-${formatMetricValue(abs(delta), safeMetric)}"
        }
        val validCount = coverageValidCount(summary, safeMetric)
        val excludedCount = when (safeMetric) {
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> summary.coverage.excludedRatioCount
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP,
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> summary.coverage.excludedIntervalCount
        }
        val coverageText = coreText(R.string.i18n_pages_valid_samples_total_points, "有效样本 %1\$s 条 / 总记录 %2\$s 条 · 图形点 %3\$s 个", validCount, summary.coverage.eventCount, points.count { it.value != null }) +
            if (excludedCount > 0) {
                coreText(R.string.i18n_pages_excluded, " · 未纳入 %1\$s 条", excludedCount)
            } else {
                ""
            }
        val dates = summary.bounds
        val axis = when {
            summary.range != DigitalSelfDisciplineReviewPolicy.Range.Today -> ""
            rows.size <= 24 -> HomePhrase.ORDER.text()
            else -> HomePhrase.HOURLY.text()
        }
        val context = listOf(
            axis,
            "${HomePhrase.CURRENT.text()} · ${dates.startDate} – ${dates.endDateExclusive.minusDays(1)}",
            "${HomePhrase.PREVIOUS.text()} · ${dates.previousStartDate} – ${dates.startDate.minusDays(1)}",
        ).filter { it.isNotBlank() }.joinToString("\n")
        val textRows = points.map { point ->
            "${point.label}: ${formatTrendValue(point.value, safeMetric)}" +
                if (point.sampleCount > 1) coreText(R.string.i18n_pages_average, "，平均 %1\$s 条", point.sampleCount) else ""
        }
        val semantic = coreText(R.string.i18n_pages_trend_current_average_previous_change, "%1\$s%2\$s趋势；本期平均 %3\$s；上一周期 %4\$s；差值 %5\$s；%6\$s。", summary.range.label, metricLabel(safeMetric), currentText, previousText, deltaText, coverageText)
        val missingSlots = points.count { it.value == null }
        val missingNote = if (missingSlots > 0 && points.isNotEmpty()) {
            coreText(
                R.string.i18n_pages_missing_slots_note,
                "共 %2\$s 个时段，其中 %1\$s 个无有效样本，折线在缺口处断开。",
                missingSlots,
                points.size,
            )
        } else {
            ""
        }
        val semanticSummary = listOf(semantic, missingNote, context)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        return TrendPresentation(
            metric = safeMetric,
            metricLabel = metricLabel(safeMetric),
            currentAverageText = currentText,
            previousAverageText = previousText,
            deltaText = deltaText,
            coverageText = "$coverageText\n$context",
            points = points,
            textRows = textRows,
            semanticSummary = semanticSummary,
            empty = rows.isEmpty(),
        )
    }

    fun page(
        summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
        metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric = defaultMetric(summary.reviewType),
        zoneId: ZoneId = summary.bounds.zoneId,
    ): PagePresentation {
        val trend = trend(summary, metric, zoneId)
        val overview = if (summary.reviewType == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) {
            listOf(
                MetricCard(coreText(R.string.i18n_pages_requests, "申请次数"), coreText(R.string.i18n_pages_label_0e78da, "%1\$s 次", summary.coverage.eventCount)),
                MetricCard(coreText(R.string.i18n_pages_total_time_requested, "申请总时长"), coreText(R.string.i18n_pages_min_eb778a, "%1\$s 分钟", summary.usageDetails?.totalRequestedMinutes ?: 0L)),
                MetricCard(coreText(R.string.i18n_pages_average_time_between_uses, "平均未使用间隔"), formatMetricValue(summary.intervalStats.averageMs?.toDouble(), DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP)),
                MetricCard(coreText(R.string.i18n_pages_average_break_to_use_ratio, "平均间用比"), formatMetricValue(summary.ratioStats?.average, DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO)),
            )
        } else {
            listOf(
                MetricCard(coreText(R.string.i18n_pages_blocks, "拦截次数"), coreText(R.string.i18n_pages_label_0e78da, "%1\$s 次", summary.coverage.eventCount)),
                MetricCard(coreText(R.string.i18n_pages_valid_intervals, "有效间隔"), coreText(R.string.i18n_pages_label_4517ee, "%1\$s 条", summary.coverage.validIntervalCount)),
                MetricCard(coreText(R.string.i18n_pages_average_interval, "平均间隔"), formatMetricValue(summary.intervalStats.averageMs?.toDouble(), DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL)),
                MetricCard(coreText(R.string.i18n_pages_median_interval, "中位间隔"), formatMetricValue(summary.intervalStats.medianMs?.toDouble(), DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL)),
            )
        }
        val distributions = summary.usageDetails?.let { details ->
            listOf(
                coreText(R.string.i18n_pages_by_app, "应用分布") to rankedBars(details.appBreakdown),
                coreText(R.string.i18n_pages_by_tag, "标签分布") to rankedBars(details.tagBreakdown),
                HomePhrase.ENDED.text() to rankedBars(details.endReasonBreakdown),
            )
        } ?: listOf(coreText(R.string.i18n_pages_most_blocked_targets, "高频拦截目标") to rankedBars(summary.rankedTargets))
        val recentRows = summary.recentIntervals.map { item ->
            val time = formatTime(item.occurredAt, zoneId)
            val metricText = if (summary.reviewType == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) {
                val tags = item.tagNames.map { it.trim() }.filter { it.isNotEmpty() }
                    .ifEmpty { listOf("—") }
                    .joinToString("、")
                coreText(R.string.i18n_pages_break_to_use_ratio_time_between, "间用比 %1\$s · 未使用间隔 %2\$s · 申请 %3\$s 分钟 · 标签：%4\$s · 结束状态：%5\$s", formatMetricValue(item.ratio, DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO), formatMetricValue(item.intervalMs?.toDouble(), DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP), item.requestedDurationMinutes ?: 0, tags, endReasonLabel(item.endReason))
            } else {
                coreText(R.string.i18n_pages_interval, "间隔 %1\$s · %2\$s", formatMetricValue(item.intervalMs?.toDouble(), DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL), eventKindLabel(item.eventKind))
            }
            RecentRow(
                primaryText = "$time · ${item.label}",
                secondaryText = metricText,
            )
        }
        return PagePresentation(
            overview = overview,
            coverage = CoverageRow(coverageText(summary)),
            trend = trend,
            distributions = distributions,
            recentRows = recentRows,
        )
    }

    fun chartPoints(summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary): List<ChartPoint> =
        trend(summary).points.mapNotNull { point -> point.value?.let { ChartPoint(point.label, it.toLong()) } }

    fun formatTrendValue(
        value: Double?,
        metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
    ): String = if (value == null) HomePhrase.NO_SAMPLE.text() else formatMetricValue(value, metric)

    fun axisUnitLabel(metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric): String =
        if (metric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO) "×" else coreText(R.string.i18n_pages_adaptive_time_scale, "自适应时间")

    fun xAxisLabels(points: List<TrendPoint>, maxLabels: Int = 6): List<String> {
        if (points.isEmpty()) return emptyList()
        val count = minOf(maxLabels.coerceAtLeast(2), points.size)
        if (count == points.size) return points.map { it.label }
        val step = (points.lastIndex.toDouble() / (count - 1)).coerceAtLeast(1.0)
        return (0 until count).map { index ->
            points[(index * step).roundToInt().coerceIn(0, points.lastIndex)].label
        }.distinct()
    }

    fun homeSummary(requestCount: Int, interceptCount: Int): String =
        coreText(R.string.i18n_pages_today_requests_blocks, "今日 %1\$s 次申请 · %2\$s 次拦截", requestCount.coerceAtLeast(0), interceptCount.coerceAtLeast(0))

    fun showInterceptFilters(reviewType: DigitalSelfDisciplineReviewPolicy.ReviewType): Boolean =
        reviewType == DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt

    private fun bucketByHour(
        rows: List<Pair<DigitalSelfDisciplineReviewPolicy.RecentIntervalItem, Double>>,
        summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
        zoneId: ZoneId,
    ): List<TrendPoint> {
        val bounds = summary.bounds
        val hours = rows.groupBy { (it.first.occurredAt - bounds.startAt) / 3_600_000L }
        return (bounds.startAt until bounds.endAt step 3_600_000L).mapIndexed { index, at ->
            val bucket = hours[index.toLong()].orEmpty()
            TrendPoint(
                label = formatTime(at, zoneId),
                value = bucket.takeIf { it.isNotEmpty() }?.map { it.second }?.average(),
                sampleCount = bucket.size,
                occurredAt = at,
            )
        }
    }

    private fun rankedBars(items: List<DigitalSelfDisciplineReviewPolicy.RankedShare>): List<RankedBar> {
        val visible = items.take(5).map { item ->
            RankedBar(
                label = item.label,
                countText = coreText(R.string.i18n_pages_label_0e78da, "%1\$s 次", item.count),
                shareText = "${(item.share * 100.0).let { "%.1f".format(Locale.ROOT, it) }}%",
                share = item.share.toFloat().coerceIn(0f, 1f),
            )
        }
        val remaining = items.drop(5)
        return if (remaining.isEmpty()) {
            visible
        } else {
            visible + RankedBar(
                label = coreText(R.string.i18n_pages_other, "其他"),
                countText = coreText(R.string.i18n_pages_label_0e78da, "%1\$s 次", remaining.sumOf { it.count }),
                shareText = "${(remaining.sumOf { it.share } * 100.0).let { "%.1f".format(Locale.ROOT, it) }}%",
                share = remaining.sumOf { it.share }.toFloat().coerceIn(0f, 1f),
            )
        }
    }

    private fun valueFor(
        item: DigitalSelfDisciplineReviewPolicy.RecentIntervalItem,
        metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
    ): Double? = when (metric) {
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> item.ratio
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP,
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> item.intervalMs?.toDouble()
    }

    private fun metricValue(
        summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
        metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
    ): Double? = when (metric) {
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> summary.ratioStats?.average
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP,
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> summary.intervalStats.averageMs?.toDouble()
    }

    private fun coverageValidCount(
        summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
        metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
    ): Int = if (metric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO) {
        summary.coverage.validRatioCount
    } else {
        summary.coverage.validIntervalCount
    }

    private fun formatMetricValue(
        value: Double?,
        metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
    ): String = when {
        value == null || !value.isFinite() -> "—"
        metric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO ->
            "${UsageRequestRhythmPolicy.formatRatio(value) ?: "—"}×"
        else -> SelfControlIntervalPolicy.formatDurationCompact(value.toLong())
    }

    private fun metricLabel(metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric): String = when (metric) {
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> coreText(R.string.i18n_pages_break_to_use_ratio, "间用比")
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP -> coreText(R.string.i18n_pages_time_between_uses, "未使用间隔")
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> coreText(R.string.i18n_pages_block_interval, "拦截间隔")
    }

    private fun coverageText(summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary): String =
        if (summary.reviewType == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) {
            coreText(R.string.i18n_pages_requests_valid_intervals_valid_ratios_excluded, "总申请 %1\$s 条 · 有效间隔 %2\$s 条 · 有效间用比 %3\$s 条 · 未纳入间隔 %4\$s 条 · 未纳入间用比 %5\$s 条", summary.coverage.eventCount, summary.coverage.validIntervalCount, summary.coverage.validRatioCount, summary.coverage.excludedIntervalCount, summary.coverage.excludedRatioCount)
        } else {
            coreText(R.string.i18n_pages_blocks_completed_intervals_first_or_incomplete, "总拦截 %1\$s 条 · 已完成间隔 %2\$s 条 · 首次或未完成 %3\$s 条", summary.coverage.eventCount, summary.coverage.validIntervalCount, summary.coverage.excludedIntervalCount)
        }

    private fun formatTime(timestamp: Long, zoneId: ZoneId): String =
        DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)
            .format(Instant.ofEpochMilli(timestamp).atZone(zoneId))

    private fun eventKindLabel(kind: Int?): String = when (kind) {
        1 -> coreText(R.string.i18n_pages_app_blocking, "应用拦截")
        2 -> coreText(R.string.i18n_pages_selector_block, "选择器拦截")
        3 -> coreText(R.string.i18n_pages_url_blocking, "网址拦截")
        4 -> coreText(R.string.i18n_pages_focus_block, "专注拦截")
        else -> coreText(R.string.i18n_pages_block, "拦截")
    }

    private fun endReasonLabel(reason: Int?): String = when (reason) {
        0 -> coreText(R.string.i18n_pages_in_progress, "进行中")
        1 -> coreText(R.string.i18n_pages_expired_8066e0, "到期")
        2 -> coreText(R.string.i18n_pages_left_app, "离开应用")
        3 -> coreText(R.string.i18n_pages_replaced_086e0a, "被替换")
        4 -> coreText(R.string.i18n_pages_returned_to_home_ad79e5, "返回桌面")
        5 -> coreText(R.string.i18n_pages_ended_manually_5d28b2, "主动结束")
        null -> coreText(R.string.i18n_pages_unknown, "未知")
        else -> coreText(R.string.i18n_pages_other_end_status, "其他结束状态")
    }
}
