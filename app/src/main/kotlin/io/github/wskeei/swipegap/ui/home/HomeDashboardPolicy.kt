package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.ActionLog
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineReviewPresentation
import io.github.wskeei.swipegap.ui.reviewId
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.UsageGuardReviewPolicy
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy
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

    enum class BreakdownTab(private val phrase: HomePhrase) {
        InterceptSources(HomePhrase.BLOCK_SOURCES),
        TopApps(HomePhrase.FREQUENT_APPS),
        InterceptTargets(HomePhrase.TARGETS),
        RequestTags(HomePhrase.REQUEST_TAGS);

        val label: String get() = phrase.text()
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
        val startAt: Long,
        val endAt: Long,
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
        val isRemainder: Boolean = false,
    )

    data class HeroMetrics(
        val interceptCount: Int,
        val requestCount: Int,
        val resistedCount: Int,
        val resistRateText: String,
        val autoActionCount: Int?,
        val endedCount: Int,
        val activeCount: Int,
        val longestBlockText: String,
        val longestGapText: String,
        val installEventCount: Int?,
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
        val requestPeak: String,
        val interceptPeak: String,
        val peakTitle: String,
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
        val interceptTargetSlices: List<RingSlice>,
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
            BreakdownTab.InterceptTargets -> interceptTargetSlices
            BreakdownTab.TopApps -> topAppSlices
            BreakdownTab.RequestTags -> requestTagSlices
        }

        fun breakdownSemanticSummary(tab: BreakdownTab): String {
            val slices = slicesFor(tab)
            if (slices.isEmpty()) {
                return HomePhrase.NO_LOCAL_RECORDS.text(range.label, tab.label)
            }
            val total = slices.sumOf { it.count }
            val parts = slices.joinToString(HomePhrase.LIST_SEPARATOR.text()) { HomePhrase.OCCURRENCES_ALT.text(it.label, it.count, it.shareText) }
            return HomePhrase.TOTAL_ALT.text(range.label, tab.label, total, parts)
        }
    }

    private data class TodayPeriodBucket(
        val key: String,
        val shortLabel: String,
        val fullLabel: String,
        val hours: IntRange,
    )

    private val todayPeriods get() = listOf(
        TodayPeriodBucket("dawn", HomePhrase.EARLY_MORNING.text(), HomePhrase.EARLY_MORNING_00_00_05_00.text(), 0..4),
        TodayPeriodBucket("morning", HomePhrase.MORNING.text(), HomePhrase.MORNING_05_00_11_00.text(), 5..10),
        TodayPeriodBucket("noon", HomePhrase.MIDDAY.text(), HomePhrase.MIDDAY_11_00_14_00.text(), 11..13),
        TodayPeriodBucket("afternoon", HomePhrase.AFTERNOON.text(), HomePhrase.AFTERNOON_14_00_18_00.text(), 14..17),
        TodayPeriodBucket("evening", HomePhrase.EVENING.text(), HomePhrase.EVENING_18_00_21_00.text(), 18..20),
        TodayPeriodBucket("night", HomePhrase.NIGHT.text(), HomePhrase.NIGHT_21_00_24_00.text(), 21..23),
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
        currentUsageRecords: List<UsageGuardRecord>?,
        nowEpochMs: Long,
        currentActionLogs: List<ActionLog>? = emptyList(),
        installEventCount: Int? = 0,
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
        val autoActionCount = currentActionLogs?.count {
            bounds.contains(it.ctime) && it.outcome == ActionLog.OUTCOME_ACTION_EXECUTED
        }
        val grantSeconds = currentUsageRecords?.asSequence()
            ?.filter { bounds.contains(it.requestedAt) && it.requestedAt <= nowEpochMs }
            ?.sumOf { UsageGuardReviewPolicy.effectiveUsedSeconds(it, nowEpochMs) }
        val barColumns = buildBarColumns(
            bounds = bounds,
            usageRows = inRangeUsageRows,
            interceptEvents = inRangeInterceptEvents,
        )
        val barTextRows = barColumns.map { col ->
            HomePhrase.REQUESTS_BLOCKS.text(col.fullLabel, col.requestCount, col.interceptCount)
        }
        val barSemanticSummary = HomePhrase.ACTIVITY_ACROSS_PERIODS.text(range.label, barColumns.size) +
            HomePhrase.REQUESTS_BLOCKS_ABANDONED_AUTOMATIC_ACTIONS.text(inRangeUsageRows.size, inRangeInterceptEvents.size, resistedCount, autoActionCount ?: "—")

        val interceptSourceSlices = buildInterceptSourceSlices(inRangeInterceptEvents)
        val topAppSlices = rankedTargets(usageSummary.rankedTargets, "app", appNameResolver)
        val interceptTargets = rankedTargets(interceptSummary.rankedTargets, "target") { null }
        val requestTagSlices = rankedTargets(usageSummary.usageDetails?.tagBreakdown.orEmpty(), "tag") { null }

        val totalUsagePausePrompts = resistedCount + inRangeUsageRows.size
        val resistRateText = if (totalUsagePausePrompts > 0) {
            formatPercent(resistedCount.toFloat() / totalUsagePausePrompts.toFloat())
        } else {
            "—"
        }

        fun peak(count: (BarColumn) -> Int): String {
            val maximum = barColumns.maxOf(count)
            if (maximum == 0) return "—"
            val leaders = barColumns.filter { count(it) == maximum }
            val tie = if (leaders.size > 1) "${HomePhrase.TIE.text()} · " else ""
            return tie + leaders.joinToString(", ") { it.fullLabel } + " × $maximum"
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
            endedCount = inRangeUsageRows.size - (usageSummary.usageDetails?.activeCount ?: 0),
            activeCount = usageSummary.usageDetails?.activeCount ?: 0,
            longestGapText = formatDuration(usageSummary.intervalStats.maxMs),
            longestBlockText = formatDuration(interceptSummary.intervalStats.maxMs),
            installEventCount = installEventCount?.coerceAtLeast(0),
            totalRequestedMinutes = usageSummary.usageDetails?.totalRequestedMinutes ?: 0L,
            totalUsedDurationText = grantSeconds?.let { UsageGuardReviewPolicy.formatUsedDuration(it) } ?: "—",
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
            requestPeak = peak { it.requestCount },
            interceptPeak = peak { it.interceptCount },
            peakTitle = when (range) {
                DigitalSelfDisciplineReviewPolicy.Range.Today -> HomePhrase.PEAK
                DigitalSelfDisciplineReviewPolicy.Range.SevenDays -> HomePhrase.DAY
                DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays -> HomePhrase.FIVE
            }.text(),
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
            interceptTargetSlices = interceptTargets,
            topAppSlices = topAppSlices,
            requestTagSlices = requestTagSlices,
            isEmpty = inRangeUsageRows.isEmpty() &&
                inRangeInterceptEvents.isEmpty() &&
                resistedCount == 0,
        )
    }

    fun periods(bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds): List<BarColumn> {
        val zone = bounds.zoneId
        val start = bounds.startDate
        if (bounds.range == DigitalSelfDisciplineReviewPolicy.Range.Today) {
            fun at(hour: Int) = start.atStartOfDay().plusHours(hour.toLong()).atZone(zone).toInstant().toEpochMilli()
            return todayPeriods.map {
                BarColumn(it.key, it.shortLabel, it.fullLabel, 0, 0, at(it.hours.first), at(it.hours.last + 1))
            }
        }
        val days = if (bounds.range == DigitalSelfDisciplineReviewPolicy.Range.SevenDays) 1L else 5L
        return (0L until bounds.range.days step days).map { offset ->
            val date = start.plusDays(offset)
            val next = date.plusDays(days)
            val end = next.minusDays(1)
            val label = date.format(shortDateFormatter)
            val full = if (days == 1L) HomePhrase.DATE_WITH_WEEKDAY.text(label, weekdayLabel(date))
                else "$label ~ ${end.format(shortDateFormatter)}"
            BarColumn(
                if (days == 1L) date.toString() else "${date}_$end", label, full, 0, 0,
                date.atStartOfDay(zone).toInstant().toEpochMilli(),
                next.atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        }
    }

    private fun buildBarColumns(
        bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds,
        usageRows: List<UsageReviewRow>,
        interceptEvents: List<SelfControlAttemptEvent>,
    ): List<BarColumn> = periods(bounds).map { period ->
        period.copy(
            requestCount = usageRows.count { it.requestedAt in period.startAt until period.endAt },
            interceptCount = interceptEvents.count { it.occurredAt in period.startAt until period.endAt },
        )
    }

    private fun buildInterceptSourceSlices(
        events: List<SelfControlAttemptEvent>,
    ): List<RingSlice> {
        if (events.isEmpty()) return emptyList()
        val total = events.size.toDouble()
        val counts = events.groupingBy { it.eventKind }.eachCount()
        val definitions = listOf(
            Triple(SelfControlAttempt.KIND_APP_BLOCKER, HomePhrase.APP_BLOCKING.text(), SliceAccent.Primary),
            Triple(SelfControlAttempt.KIND_SELECTOR_INTERCEPT, HomePhrase.SELECTOR_BLOCK.text(), SliceAccent.Violet),
            Triple(SelfControlAttempt.KIND_FOCUS_INTERCEPT, HomePhrase.FOCUS_BLOCK.text(), SliceAccent.Tertiary),
            Triple(SelfControlAttempt.KIND_URL_INTERCEPT, HomePhrase.WEBSITE_BLOCKING.text(), SliceAccent.Secondary),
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

    private fun rankedTargets(
        targets: List<DigitalSelfDisciplineReviewPolicy.RankedShare>,
        prefix: String,
        resolve: (String) -> String?,
    ): List<RingSlice> {
        if (targets.isEmpty()) return emptyList()
        val accents = listOf(
            SliceAccent.Primary,
            SliceAccent.Violet,
            SliceAccent.Secondary,
            SliceAccent.Tertiary,
            SliceAccent.Amber,
        )
        val top = targets.take(5).mapIndexed { index, entry ->
            val share = entry.share.toFloat()
            val privateKey = prefix == "tag" || (prefix == "target" &&
                entry.key.startsWith("${SelfControlAttempt.KIND_SELECTOR_INTERCEPT}:"))
            val id = if (privateKey) reviewId(entry.key) else entry.key
            RingSlice(
                key = "${prefix}_$id",
                label = entry.label.takeUnless { it == entry.key || it.isBlank() }
                    ?: resolve(entry.key)?.takeIf { it.isNotBlank() } ?: entry.key,
                count = entry.count,
                share = share,
                shareText = formatPercent(share),
                accent = accents[index],
            )
        }
        val remaining = targets.drop(5)
        if (remaining.isEmpty()) return top
        val otherCount = remaining.sumOf { it.count }
        val otherShare = remaining.sumOf { it.share }.toFloat()
        return top + RingSlice(
            key = "other_$prefix",
            isRemainder = true,
            label = HomePhrase.OTHER.text(),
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
        delta == 0.0 -> HomePhrase.NO_CHANGE.text()
        delta > 0.0 -> "+${formatRatio(delta)}"
        else -> "-${formatRatio(abs(delta))}"
    }

    private fun formatDuration(valueMs: Long?): String =
        if (valueMs == null) "—" else SelfControlIntervalPolicy.formatDurationCompact(valueMs)

    private fun formatDurationDelta(deltaMs: Long?): String = when {
        deltaMs == null -> "—"
        deltaMs == 0L -> HomePhrase.NO_CHANGE.text()
        deltaMs > 0L -> "+${SelfControlIntervalPolicy.formatDurationCompact(deltaMs)}"
        else -> "-${SelfControlIntervalPolicy.formatDurationCompact(abs(deltaMs))}"
    }

    private fun formatPercent(share: Float): String =
        "${"%.1f".format(Locale.ROOT, (share * 100f).coerceIn(0f, 100f))}%"

    private fun weekdayLabel(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> HomePhrase.MON.text()
        2 -> HomePhrase.TUE.text()
        3 -> HomePhrase.WED.text()
        4 -> HomePhrase.THU.text()
        5 -> HomePhrase.FRI.text()
        6 -> HomePhrase.SAT.text()
        else -> HomePhrase.SUN.text()
    }
}
