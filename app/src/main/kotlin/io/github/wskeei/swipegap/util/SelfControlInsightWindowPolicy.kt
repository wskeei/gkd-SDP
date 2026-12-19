package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Rolling windows and chart aggregation shared by every self-control overlay. */
object SelfControlInsightWindowPolicy {
    const val MAX_CHART_POINTS = 30

    enum class Window(
        private val labelText: () -> String,
        val durationMs: Long,
        val bucketMs: Long,
        val maxChartPoints: Int,
    ) {
        LAST_24_HOURS({ localizedCoreText(R.string.i18n_core_last_24_hours) }, 24L * 60L * 60L * 1_000L, 60L * 60L * 1_000L, 24),
        LAST_7_DAYS({ localizedCoreText(R.string.i18n_core_last_7_days) }, 7L * 24L * 60L * 60L * 1_000L, 6L * 60L * 60L * 1_000L, 28),
        LAST_30_DAYS({ localizedCoreText(R.string.i18n_core_last_30_days) }, 30L * 24L * 60L * 60L * 1_000L, 24L * 60L * 60L * 1_000L, 30);

        val label: String get() = labelText()
    }

    enum class Metric {
        INTERVAL,
        USAGE_RATIO,
    }

    data class IntervalSample(
        val id: Long,
        val occurredAtEpochMs: Long,
        val gapMs: Long?,
        val requestedDurationMinutes: Int?,
    )

    data class Stats(
        val sampleCount: Int,
        val averageMs: Double?,
        val averageRatio: Double?,
        val medianMs: Double?,
        val medianRatio: Double?,
        val minValue: Double?,
        val maxValue: Double?,
    )

    data class ChartPoint(
        val bucketStartAt: Long,
        val label: String,
        val value: Double,
        val sampleCount: Int,
        val sourceIds: Set<Long> = emptySet(),
    )

    data class Series(
        val window: Window,
        val metric: Metric,
        val points: List<ChartPoint>,
        val stats: Stats,
        val rawSampleCount: Int,
        val aggregationApplied: Boolean = false,
        val aggregationLabel: String? = null,
        val excludedSampleCount: Int = 0,
    )

    fun windowStartEpochMs(nowEpochMs: Long, window: Window): Long {
        if (nowEpochMs <= 0L) return 0L
        return BigDecimal.valueOf(nowEpochMs)
            .subtract(BigDecimal.valueOf(window.durationMs))
            .max(BigDecimal.ZERO)
            .min(BigDecimal.valueOf(Long.MAX_VALUE))
            .toLong()
    }

    fun samplesInWindow(
        samples: List<IntervalSample>,
        nowEpochMs: Long,
        window: Window,
    ): List<IntervalSample> {
        val start = windowStartEpochMs(nowEpochMs, window)
        return samples
            .asSequence()
            .filter { it.occurredAtEpochMs in start..nowEpochMs }
            .sortedWith(compareBy<IntervalSample> { it.occurredAtEpochMs }.thenBy { it.id })
            .toList()
    }

    fun aggregate(
        samples: List<IntervalSample>,
        nowEpochMs: Long,
        window: Window,
        metric: Metric,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Series {
        val selected = samplesInWindow(samples, nowEpochMs, window)
        val valueRows = selected.mapNotNull { sample ->
            valueFor(sample, metric)?.let { value -> sample to value }
        }
        val values = valueRows.map { it.second }
        val stats = Stats(
            sampleCount = values.size,
            averageMs = if (metric == Metric.INTERVAL) average(values) else null,
            averageRatio = if (metric == Metric.USAGE_RATIO) average(values) else null,
            medianMs = if (metric == Metric.INTERVAL) median(values) else null,
            medianRatio = if (metric == Metric.USAGE_RATIO) median(values) else null,
            minValue = values.minOrNull(),
            maxValue = values.maxOrNull(),
        )
        val start = windowStartEpochMs(nowEpochMs, window)
        val aggregationApplied = valueRows.size > window.maxChartPoints
        val points = if (!aggregationApplied) {
            valueRows.map { (sample, value) ->
                ChartPoint(
                    bucketStartAt = sample.occurredAtEpochMs,
                    label = formatPointLabel(sample.occurredAtEpochMs, window, zoneId),
                    value = value,
                    sampleCount = 1,
                    sourceIds = setOf(sample.id),
                )
            }
        } else {
            valueRows
                .map { (sample, value) ->
                    val offset = (sample.occurredAtEpochMs - start).coerceAtLeast(0L)
                    val bucketIndex = (offset / window.bucketMs)
                        .coerceIn(0L, window.maxChartPoints - 1L)
                    bucketIndex to (sample to value)
                }
                .groupBy({ it.first }, { it.second })
                .toSortedMap()
                .map { (bucketIndex, rows) ->
                    val bucketStart = start + bucketIndex * window.bucketMs
                    ChartPoint(
                        bucketStartAt = bucketStart,
                        label = formatBucketLabel(bucketStart, window, zoneId),
                        value = average(rows.map { it.second }) ?: 0.0,
                        sampleCount = rows.size,
                        sourceIds = rows.mapTo(linkedSetOf()) { it.first.id },
                    )
                }
        }
        return Series(
            window = window,
            metric = metric,
            points = points,
            stats = stats,
            rawSampleCount = selected.size,
            aggregationApplied = aggregationApplied,
            aggregationLabel = if (aggregationApplied) window.aggregationLabel() else null,
            excludedSampleCount = selected.size - stats.sampleCount,
        )
    }

    private fun valueFor(sample: IntervalSample, metric: Metric): Double? = when (metric) {
        Metric.INTERVAL -> sample.gapMs?.takeIf { it >= 0L }?.toDouble()
        Metric.USAGE_RATIO -> UsageRequestRhythmPolicy.ratio(
            gapMs = sample.gapMs,
            durationMinutes = sample.requestedDurationMinutes ?: 0,
        )
    }

    private fun average(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sum = values.fold(BigDecimal.ZERO) { acc, value ->
            acc.add(BigDecimal.valueOf(value))
        }
        return sum.divide(
            BigDecimal.valueOf(values.size.toLong()),
            12,
            RoundingMode.HALF_UP,
        ).toDouble().takeIf { it.isFinite() }
    }

    private fun median(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        val value = if (sorted.size % 2 == 1) {
            sorted[middle]
        } else {
            BigDecimal.valueOf(sorted[middle - 1])
                .add(BigDecimal.valueOf(sorted[middle]))
                .divide(BigDecimal.valueOf(2L), 12, RoundingMode.HALF_UP)
                .toDouble()
        }
        return value.takeIf { it.isFinite() }
    }

    private fun formatBucketLabel(
        bucketStartAt: Long,
        window: Window,
        zoneId: ZoneId,
    ): String {
        val formatter = if (window == Window.LAST_30_DAYS) {
            DateTimeFormatter.ofPattern("MM-dd", Locale.ROOT)
        } else {
            DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)
        }
        return formatter.format(Instant.ofEpochMilli(bucketStartAt).atZone(zoneId))
    }

    private fun formatPointLabel(
        occurredAtEpochMs: Long,
        window: Window,
        zoneId: ZoneId,
    ): String {
        val formatter = if (window == Window.LAST_24_HOURS) {
            DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        } else {
            DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)
        }
        return formatter.format(Instant.ofEpochMilli(occurredAtEpochMs).atZone(zoneId))
    }

    private fun Window.aggregationLabel(): String = when (this) {
        Window.LAST_24_HOURS -> localizedCoreText(R.string.i18n_core_1_hour_buckets)
        Window.LAST_7_DAYS -> localizedCoreText(R.string.i18n_core_6_hour_buckets)
        Window.LAST_30_DAYS -> localizedCoreText(R.string.i18n_core_daily_buckets)
    }
}
