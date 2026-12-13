package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.ActionLog
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineReviewPresentation
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.UsageGuardReviewPolicy
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Pure aggregation and presentation policy for the first-principles SwipeGap Home dashboard.
 *
 * Reuses [DigitalSelfDisciplineReviewPolicy], [DigitalSelfDisciplineReviewPresentation], and
 * [UsageGuardReviewPolicy] as the single source of truth for metrics, avoiding duplicate logic
 * and ensuring no sensitive fields (reasons, URLs, selectors, node text) ever reach the UI.
 */
object HomeDashboardPolicy {

    enum class BreakdownTab(val label: String) {
        InterceptSources("拦截来源"),
        TopApps("高频应用"),
        RequestTags("申请标签"),
    }

    enum class SliceAccent {
        Primary,
        Secondary,
        Tertiary,
        Violet,
        Amber,
        Neutral,
    }

    data class ProtectionReadinessSummary(
        val serviceRunning: Boolean,
        val usageGuardEnabled: Boolean,
        val focusModeActive: Boolean,
        val appBlockerActive: Boolean,
        val urlBlockerEnabled: Boolean,
        val activePillarCount: Int,
        val totalPillars: Int = 5,
    ) {
        val activePillars: List<Boolean>
            get() = listOf(
                serviceRunning,
                usageGuardEnabled,
                focusModeActive,
                appBlockerActive,
                urlBlockerEnabled,
            )

        val readinessFraction: Float
            get() = (activePillarCount.toFloat() / totalPillars.toFloat()).coerceIn(0f, 1f)
    }

    data class BarColumn(
        val key: String,
        val label: String,
        val fullLabel: String,
        val requestCount: Int,
        val interceptCount: Int,
    ) {
        val totalCount: Int get() = requestCount + interceptCount
    }

    data class RingSlice(
        val key: String,
        val label: String,
        val count: Int,
        val share: Float,
        val shareText: String,
        val accent: SliceAccent,
    )

    data class HeroMetrics(
        val interceptCount: Int,
        val requestCount: Int,
        val resistedCount: Int,
        val resistRateText: String,
        val autoActionCount: Int,
        val earlyExitRateText: String,
        val longestCalmGapText: String,
        val installEventCount: Int,
        val totalRequestedMinutes: Long,
        val totalUsedDurationText: String,
        val averageRatioText: String,
        val ratioDeltaText: String,
        val ratioDeltaPositive: Boolean?,
        val averageGapText: String,
        val gapDeltaText: String,
        val gapDeltaPositive: Boolean?,
        val averageInterceptIntervalText: String,
        val interceptDeltaText: String,
        val interceptDeltaPositive: Boolean?,
        val validInterceptIntervals: Int,
        val peakPeriodLabel: String,
        val peakPeriodCount: Int,
        val peakHintText: String,
    )

    data class HomeDashboardSnapshot(
        val range: DigitalSelfDisciplineReviewPolicy.Range,
        val heroMetrics: HeroMetrics,
        val barColumns: List<BarColumn>,
        val barSemanticSummary: String,
        val barTextRows: List<String>,
        val usageRatioTrend: DigitalSelfDisciplineReviewPresentation.TrendPresentation,
        val usageGapTrend: DigitalSelfDisciplineReviewPresentation.TrendPresentation,
        val interceptIntervalTrend: DigitalSelfDisciplineReviewPresentation.TrendPresentation,
        val interceptSourceSlices: List<RingSlice>,
        val topAppSlices: List<RingSlice>,
        val requestTagSlices: List<RingSlice>,
        val isEmpty: Boolean,
    ) {
        fun trendFor(
            metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
        ): DigitalSelfDisciplineReviewPresentation.TrendPresentation = when (metric) {
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> usageRatioTrend
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP -> usageGapTrend
            DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> interceptIntervalTrend
        }

        fun slicesFor(tab: BreakdownTab): List<RingSlice> = when (tab) {
            BreakdownTab.InterceptSources -> interceptSourceSlices
            BreakdownTab.TopApps -> topAppSlices
            BreakdownTab.RequestTags -> requestTagSlices
        }

        fun breakdownSemanticSummary(tab: BreakdownTab): String {
            val slices = slicesFor(tab)
            if (slices.isEmpty()) {
                return "${range.label}${tab.label}暂无本地记录。"
            }
            val total = slices.sumOf { it.count }
            val parts = slices.joinToString("；") { "${it.label} ${it.count} 次（${it.shareText}）" }
            return "${range.label}${tab.label}共 $total 次：$parts。"
        }
    }

    private data class TodayPeriodBucket(
        val key: String,
        val shortLabel: String,
        val fullLabel: String,
        val hours: IntRange,
    )

    private val todayPeriods = listOf(
        TodayPeriodBucket("dawn", "凌晨", "凌晨 (00:00–05:00)", 0..4),
        TodayPeriodBucket("morning", "上午", "上午 (05:00–11:00)", 5..10),
        TodayPeriodBucket("noon", "午间", "午间 (11:00–14:00)", 11..13),
        TodayPeriodBucket("afternoon", "下午", "下午 (14:00–18:00)", 14..17),
        TodayPeriodBucket("evening", "晚间", "晚间 (18:00–21:00)", 18..20),
        TodayPeriodBucket("night", "夜间", "夜间 (21:00–24:00)", 21..23),
    )

    private val shortDateFormatter = DateTimeFormatter.ofPattern("MM-dd", Locale.ROOT)

    fun evaluateProtectionReadiness(
        serviceRunning: Boolean,
        usageGuardEnabled: Boolean,
        focusModeActive: Boolean,
        appBlockerActive: Boolean,
        urlBlockerEnabled: Boolean,
    ): ProtectionReadinessSummary {
        val flags = listOf(
            serviceRunning,
            usageGuardEnabled,
            focusModeActive,
            appBlockerActive,
            urlBlockerEnabled,
        )
        return ProtectionReadinessSummary(
            serviceRunning = serviceRunning,
            usageGuardEnabled = usageGuardEnabled,
            focusModeActive = focusModeActive,
            appBlockerActive = appBlockerActive,
            urlBlockerEnabled = urlBlockerEnabled,
            activePillarCount = flags.count { it },
            totalPillars = flags.size,
        )
    }

    fun summarize(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        today: LocalDate,
        zoneId: ZoneId,
        currentUsageRows: List<UsageReviewRow>,
        currentInterceptEvents: List<SelfControlAttemptEvent>,
        previousUsageRows: List<UsageReviewRow>,
        previousInterceptEvents: List<SelfControlAttemptEvent>,
        currentUsageRecords: List<UsageGuardRecord>,
        nowEpochMs: Long,
        currentActionLogs: List<ActionLog> = emptyList(),
        installEventCount: Int = 0,
        appNameResolver: (String) -> String? = { null },
    ): HomeDashboardSnapshot {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zoneId)
        val previousBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            range = range,
            today = today.minusDays(range.days),
            zoneId = zoneId,
        )

        val previousUsageSummary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = previousUsageRows,
            events = previousInterceptEvents,
            bounds = previousBounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = zoneId,
        )
        val usageSummary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = currentUsageRows,
            events = currentInterceptEvents,
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = zoneId,
            previousSummary = previousUsageSummary,
        )

        val previousInterceptSummary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = previousUsageRows,
            events = previousInterceptEvents,
            bounds = previousBounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = zoneId,
        )
        val interceptSummary = DigitalSelfDisciplineReviewPolicy.summarize(
            usageRows = currentUsageRows,
            events = currentInterceptEvents,
            bounds = bounds,
            reviewType = DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt,
            interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
            zoneId = zoneId,
            previousSummary = previousInterceptSummary,
        )

        val usageRatioTrend = DigitalSelfDisciplineReviewPresentation.trend(
            summary = usageSummary,
            metric = DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO,
            zoneId = zoneId,
        )
        val usageGapTrend = DigitalSelfDisciplineReviewPresentation.trend(
            summary = usageSummary,
            metric = DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP,
            zoneId = zoneId,
        )
        val interceptIntervalTrend = DigitalSelfDisciplineReviewPresentation.trend(
            summary = interceptSummary,
            metric = DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL,
            zoneId = zoneId,
        )

        val inRangeUsageRows = currentUsageRows.filter { bounds.contains(it.requestedAt) }
        val inRangeAttemptEvents = currentInterceptEvents.filter { bounds.contains(it.occurredAt) }
        val inRangeInterceptEvents = inRangeAttemptEvents.filter {
            SelfControlAttempt.isInterceptKind(it.eventKind)
        }
        val resistedCount = inRangeAttemptEvents.count {
            it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED
        }
        val autoActionCount = currentActionLogs.count {
            bounds.contains(it.ctime) && it.outcome == ActionLog.OUTCOME_ACTION_EXECUTED
        }
        val inRangeRecords = currentUsageRecords.filter { bounds.contains(it.requestedAt) }
        val usageGuardPolicySummary = UsageGuardReviewPolicy.summarize(
            records = inRangeRecords,
            now = nowEpochMs,
            zoneId = zoneId,
        )
        val widgetSummary = UsageGuardReviewPolicy.widgetSummary(
            summary = usageGuardPolicySummary,
            periodLabel = range.label,
        )

        val barColumns = buildBarColumns(
            range = range,
            bounds = bounds,
            zoneId = zoneId,
            usageRows = inRangeUsageRows,
            interceptEvents = inRangeInterceptEvents,
        )
        val barTextRows = barColumns.map { col ->
            "${col.fullLabel}：使用申请 ${col.requestCount} 次，拦截 ${col.interceptCount} 次"
        }
        val barSemanticSummary = "${range.label}节律柱状图，共 ${barColumns.size} 个时段，" +
            "合计使用申请 ${inRangeUsageRows.size} 次、拦截 ${inRangeInterceptEvents.size} 次、劝退 $resistedCount 次、自动执行 $autoActionCount 次。"

        val interceptSourceSlices = buildInterceptSourceSlices(inRangeInterceptEvents)
        val topAppSlices = buildTopAppSlices(inRangeUsageRows, inRangeInterceptEvents, appNameResolver)
        val requestTagSlices = buildRequestTagSlices(inRangeUsageRows)

        val totalUsagePausePrompts = resistedCount + inRangeUsageRows.size
        val resistRateText = if (totalUsagePausePrompts > 0) {
            formatPercent(resistedCount.toFloat() / totalUsagePausePrompts.toFloat())
        } else {
            "—"
        }

        val completedRecords = inRangeRecords.filter {
            it.endReason != UsageGuardRecord.END_REASON_ACTIVE
        }
        val earlyExitCount = completedRecords.count {
            it.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED ||
                it.endReason == UsageGuardRecord.END_REASON_LEFT_APP ||
                it.endReason == UsageGuardRecord.END_REASON_HOME_BUTTON
        }
        val earlyExitRateText = if (completedRecords.isNotEmpty()) {
            formatPercent(earlyExitCount.toFloat() / completedRecords.size.toFloat())
        } else {
            "—"
        }

        val longestCalmGapMs = listOfNotNull(
            usageSummary.intervalStats.maxMs,
            interceptSummary.intervalStats.maxMs,
        ).maxOrNull()

        val peakBucket = barColumns.maxByOrNull { it.totalCount }?.takeIf { it.totalCount > 0 }
        val peakLabel = when {
            usageGuardPolicySummary.riskPeriod.count > 0 -> usageGuardPolicySummary.riskPeriod.label
            peakBucket != null -> peakBucket.label
            else -> "平稳"
        }
        val peakCount = when {
            usageGuardPolicySummary.riskPeriod.count > 0 -> usageGuardPolicySummary.riskPeriod.count
            peakBucket != null -> peakBucket.totalCount
            else -> 0
        }
        val peakHint = when {
            inRangeUsageRows.isNotEmpty() -> widgetSummary.hint
            inRangeInterceptEvents.isNotEmpty() && peakBucket != null ->
                "${peakBucket.label}拦截相对集中，可结合时段检查规则。"
            else -> "所选范围暂无高频打断记录。"
        }

        val ratioDelta = usageSummary.comparison.ratioDelta
        val gapDelta = usageSummary.comparison.intervalDeltaMs
        val interceptDelta = interceptSummary.comparison.intervalDeltaMs

        val heroMetrics = HeroMetrics(
            interceptCount = inRangeInterceptEvents.size,
            requestCount = inRangeUsageRows.size,
            resistedCount = resistedCount,
            resistRateText = resistRateText,
            autoActionCount = autoActionCount,
            earlyExitRateText = earlyExitRateText,
            longestCalmGapText = formatDuration(longestCalmGapMs),
            installEventCount = installEventCount.coerceAtLeast(0),
            totalRequestedMinutes = usageSummary.usageDetails?.totalRequestedMinutes ?: 0L,
            totalUsedDurationText = UsageGuardReviewPolicy.formatUsedDuration(usageGuardPolicySummary.totalUsedSeconds),
            averageRatioText = formatRatio(usageSummary.ratioStats?.average),
            ratioDeltaText = formatRatioDelta(ratioDelta),
            ratioDeltaPositive = ratioDelta?.let { if (it == 0.0) null else it > 0.0 },
            averageGapText = formatDuration(usageSummary.intervalStats.averageMs),
            gapDeltaText = formatDurationDelta(gapDelta),
            gapDeltaPositive = gapDelta?.let { if (it == 0L) null else it > 0L },
            averageInterceptIntervalText = formatDuration(interceptSummary.intervalStats.averageMs),
            interceptDeltaText = formatDurationDelta(interceptDelta),
            interceptDeltaPositive = interceptDelta?.let { if (it == 0L) null else it > 0L },
            validInterceptIntervals = interceptSummary.coverage.validIntervalCount,
            peakPeriodLabel = peakLabel,
            peakPeriodCount = peakCount,
            peakHintText = peakHint,
        )

        return HomeDashboardSnapshot(
            range = range,
            heroMetrics = heroMetrics,
            barColumns = barColumns,
            barSemanticSummary = barSemanticSummary,
            barTextRows = barTextRows,
            usageRatioTrend = usageRatioTrend,
            usageGapTrend = usageGapTrend,
            interceptIntervalTrend = interceptIntervalTrend,
            interceptSourceSlices = interceptSourceSlices,
            topAppSlices = topAppSlices,
            requestTagSlices = requestTagSlices,
            isEmpty = inRangeUsageRows.isEmpty() &&
                inRangeInterceptEvents.isEmpty() &&
                resistedCount == 0 &&
                autoActionCount == 0,
        )
    }

    private fun buildBarColumns(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds,
        zoneId: ZoneId,
        usageRows: List<UsageReviewRow>,
        interceptEvents: List<SelfControlAttemptEvent>,
    ): List<BarColumn> {
        return when (range) {
            DigitalSelfDisciplineReviewPolicy.Range.Today -> {
                val reqByHour = usageRows.groupingBy {
                    Instant.ofEpochMilli(it.requestedAt).atZone(zoneId).hour
                }.eachCount()
                val intByHour = interceptEvents.groupingBy {
                    Instant.ofEpochMilli(it.occurredAt).atZone(zoneId).hour
                }.eachCount()
                todayPeriods.map { period ->
                    BarColumn(
                        key = period.key,
                        label = period.shortLabel,
                        fullLabel = period.fullLabel,
                        requestCount = period.hours.sumOf { reqByHour[it] ?: 0 },
                        interceptCount = period.hours.sumOf { intByHour[it] ?: 0 },
                    )
                }
            }

            DigitalSelfDisciplineReviewPolicy.Range.SevenDays -> {
                val reqByDate = usageRows.groupingBy {
                    Instant.ofEpochMilli(it.requestedAt).atZone(zoneId).toLocalDate()
                }.eachCount()
                val intByDate = interceptEvents.groupingBy {
                    Instant.ofEpochMilli(it.occurredAt).atZone(zoneId).toLocalDate()
                }.eachCount()
                (0L until range.days).map { offset ->
                    val date = bounds.startDate.plusDays(offset)
                    val label = date.format(shortDateFormatter)
                    BarColumn(
                        key = date.toString(),
                        label = label,
                        fullLabel = "$label（${weekdayZh(date)}）",
                        requestCount = reqByDate[date] ?: 0,
                        interceptCount = intByDate[date] ?: 0,
                    )
                }
            }

            DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays -> {
                val reqByDate = usageRows.groupingBy {
                    Instant.ofEpochMilli(it.requestedAt).atZone(zoneId).toLocalDate()
                }.eachCount()
                val intByDate = interceptEvents.groupingBy {
                    Instant.ofEpochMilli(it.occurredAt).atZone(zoneId).toLocalDate()
                }.eachCount()
                val bucketDays = 5L
                val bucketCount = (range.days / bucketDays).toInt()
                (0 until bucketCount).map { bucketIndex ->
                    val startDate = bounds.startDate.plusDays(bucketIndex * bucketDays)
                    val endDate = startDate.plusDays(bucketDays - 1L)
                    var req = 0
                    var inter = 0
                    var cursor = startDate
                    while (!cursor.isAfter(endDate)) {
                        req += reqByDate[cursor] ?: 0
                        inter += intByDate[cursor] ?: 0
                        cursor = cursor.plusDays(1L)
                    }
                    val startLabel = startDate.format(shortDateFormatter)
                    val endLabel = endDate.format(shortDateFormatter)
                    BarColumn(
                        key = "${startDate}_${endDate}",
                        label = startLabel,
                        fullLabel = "$startLabel ~ $endLabel",
                        requestCount = req,
                        interceptCount = inter,
                    )
                }
            }
        }
    }

    private fun buildInterceptSourceSlices(
        events: List<SelfControlAttemptEvent>,
    ): List<RingSlice> {
        if (events.isEmpty()) return emptyList()
        val total = events.size.toDouble()
        val counts = events.groupingBy { it.eventKind }.eachCount()
        val definitions = listOf(
            Triple(SelfControlAttempt.KIND_APP_BLOCKER, "应用拦截", SliceAccent.Primary),
            Triple(SelfControlAttempt.KIND_SELECTOR_INTERCEPT, "选择器拦截", SliceAccent.Violet),
            Triple(SelfControlAttempt.KIND_FOCUS_INTERCEPT, "专注拦截", SliceAccent.Tertiary),
            Triple(SelfControlAttempt.KIND_URL_INTERCEPT, "网址拦截", SliceAccent.Secondary),
        )
        return definitions.mapNotNull { (kind, label, accent) ->
            val count = counts[kind] ?: 0
            if (count <= 0) {
                null
            } else {
                val share = (count / total).toFloat().coerceIn(0f, 1f)
                RingSlice(
                    key = "kind_$kind",
                    label = label,
                    count = count,
                    share = share,
                    shareText = formatPercent(share),
                    accent = accent,
                )
            }
        }.sortedByDescending { it.count }
    }

    private fun buildTopAppSlices(
        usageRows: List<UsageReviewRow>,
        events: List<SelfControlAttemptEvent>,
        appNameResolver: (String) -> String?,
    ): List<RingSlice> {
        val labelCounts = linkedMapOf<String, Int>()
        usageRows.forEach { row ->
            val resolved = appNameResolver(row.appId)?.trim()?.takeIf { it.isNotEmpty() }
            val raw = row.appName.trim()
            val label = when {
                raw.isNotEmpty() && raw != row.appId -> raw
                resolved != null -> resolved
                raw.isNotEmpty() -> raw
                row.appId.isNotBlank() -> row.appId.trim()
                else -> "未知应用"
            }
            labelCounts[label] = (labelCounts[label] ?: 0) + 1
        }
        events.forEach { event ->
            val resolved = if (event.eventKind != SelfControlAttempt.KIND_URL_INTERCEPT) {
                appNameResolver(event.subjectId)?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            val raw = event.subjectLabel.trim()
            val label = when {
                raw.isNotEmpty() && raw != event.subjectId -> raw
                resolved != null -> resolved
                raw.isNotEmpty() -> raw
                event.subjectId.isNotBlank() -> event.subjectId.trim()
                else -> "未知目标"
            }
            labelCounts[label] = (labelCounts[label] ?: 0) + 1
        }
        return toRankedSlices(labelCounts, keyPrefix = "app")
    }

    private fun buildRequestTagSlices(
        usageRows: List<UsageReviewRow>,
    ): List<RingSlice> {
        val labelCounts = linkedMapOf<String, Int>()
        usageRows.forEach { row ->
            row.tagNames.map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                labelCounts[tag] = (labelCounts[tag] ?: 0) + 1
            }
        }
        return toRankedSlices(labelCounts, keyPrefix = "tag")
    }

    private fun toRankedSlices(
        counts: Map<String, Int>,
        keyPrefix: String,
    ): List<RingSlice> {
        if (counts.isEmpty()) return emptyList()
        val sorted = counts.entries.sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }
        )
        val total = sorted.sumOf { it.value }.toDouble().coerceAtLeast(1.0)
        val accents = listOf(
            SliceAccent.Primary,
            SliceAccent.Violet,
            SliceAccent.Secondary,
            SliceAccent.Tertiary,
            SliceAccent.Amber,
        )
        val top = sorted.take(5).mapIndexed { index, entry ->
            val share = (entry.value / total).toFloat().coerceIn(0f, 1f)
            RingSlice(
                key = "${keyPrefix}_${entry.key}",
                label = entry.key,
                count = entry.value,
                share = share,
                shareText = formatPercent(share),
                accent = accents[index % accents.size],
            )
        }
        val remaining = sorted.drop(5)
        if (remaining.isEmpty()) return top
        val otherCount = remaining.sumOf { it.value }
        val otherShare = (otherCount / total).toFloat().coerceIn(0f, 1f)
        return top + RingSlice(
            key = "${keyPrefix}__other",
            label = "其他",
            count = otherCount,
            share = otherShare,
            shareText = formatPercent(otherShare),
            accent = SliceAccent.Neutral,
        )
    }

    private fun formatRatio(value: Double?): String =
        if (value == null || !value.isFinite()) {
            "—"
        } else {
            "${UsageRequestRhythmPolicy.formatRatio(value) ?: "—"}×"
        }

    private fun formatRatioDelta(delta: Double?): String = when {
        delta == null || !delta.isFinite() -> "—"
        delta == 0.0 -> "持平"
        delta > 0.0 -> "+${formatRatio(delta)}"
        else -> "-${formatRatio(abs(delta))}"
    }

    private fun formatDuration(valueMs: Long?): String =
        if (valueMs == null) "—" else SelfControlIntervalPolicy.formatDurationCompact(valueMs)

    private fun formatDurationDelta(deltaMs: Long?): String = when {
        deltaMs == null -> "—"
        deltaMs == 0L -> "持平"
        deltaMs > 0L -> "+${SelfControlIntervalPolicy.formatDurationCompact(deltaMs)}"
        else -> "-${SelfControlIntervalPolicy.formatDurationCompact(abs(deltaMs))}"
    }

    private fun formatPercent(share: Float): String =
        "${"%.1f".format(Locale.ROOT, (share * 100f).coerceIn(0f, 100f))}%"

    private fun weekdayZh(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }
}
