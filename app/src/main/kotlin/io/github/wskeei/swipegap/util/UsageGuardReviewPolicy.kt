package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import io.github.wskeei.swipegap.data.UsageGuardRecord
import java.time.Instant
import java.time.ZoneId

object UsageGuardReviewPolicy {
    data class RankedItem(
        val label: String,
        val count: Int,
    )

    data class RiskPeriod(
        val label: String,
        val count: Int,
    )

    data class Summary(
        val requestCount: Int,
        val totalRequestedMinutes: Int,
        val totalUsedSeconds: Long,
        val topApps: List<RankedItem>,
        val topTags: List<RankedItem>,
        val endReasonCounts: Map<Int, Int>,
        val riskPeriod: RiskPeriod,
    )

    data class WidgetSummary(
        val title: String,
        val metric: String,
        val hint: String,
    )

    fun summarize(
        records: List<UsageGuardRecord>,
        now: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Summary {
        val effectiveRecords = records.filter { it.requestedAt <= now }
        val periodCounts = effectiveRecords
            .groupingBy { periodLabel(it.requestedAt, zoneId) }
            .eachCount()
        val riskPeriod = periodCounts.maxWithOrNull(
            compareBy<Map.Entry<String, Int>> { it.value }
                .thenBy { periodPriority(it.key) }
        )?.let { RiskPeriod(it.key, it.value) } ?: RiskPeriod(localizedCoreText(R.string.i18n_core_quiet), 0)

        return Summary(
            requestCount = effectiveRecords.size,
            totalRequestedMinutes = effectiveRecords.sumOf { it.requestedDurationMinutes },
            totalUsedSeconds = effectiveRecords.sumOf { effectiveUsedSeconds(it, now) },
            topApps = effectiveRecords.groupBy { it.appId }.map { (id, grants) ->
                RankedItem(grants.minOf { it.appName.ifBlank { id } }, grants.size)
            }.sortedWith(compareByDescending<RankedItem> { it.count }.thenBy { it.label }),
            topTags = rankByCount(effectiveRecords.flatMap { it.tagNames }),
            endReasonCounts = effectiveRecords.groupingBy { it.endReason }.eachCount(),
            riskPeriod = riskPeriod,
        )
    }

    fun widgetSummary(summary: Summary, periodLabel: String = localizedCoreText(R.string.i18n_core_today)): WidgetSummary {
        if (summary.requestCount == 0) {
            return WidgetSummary(
                title = localizedCoreText(R.string.i18n_core_requests_0, periodLabel),
                metric = localizedCoreText(R.string.i18n_core_no_activity),
                hint = if (periodLabel == localizedCoreText(R.string.i18n_core_today)) {
                    localizedCoreText(R.string.i18n_core_no_new_usage_requests_yet)
                } else {
                    localizedCoreText(R.string.i18n_core_no_new_usage_requests, periodLabel)
                },
            )
        }
        val topAppText = summary.topApps.firstOrNull()?.let { localizedCoreText(R.string.i18n_core_most_frequent, it.label) }.orEmpty()
        return WidgetSummary(
            title = localizedCoreText(R.string.i18n_core_requests, periodLabel, summary.requestCount),
            metric = localizedCoreText(R.string.i18n_core_total_use, formatUsedDuration(summary.totalUsedSeconds), topAppText),
            hint = riskHint(summary.riskPeriod, periodLabel),
        )
    }

    fun endReasonLabel(endReason: Int): String {
        return when (endReason) {
            UsageGuardRecord.END_REASON_ACTIVE -> localizedCoreText(R.string.i18n_core_in_progress)
            UsageGuardRecord.END_REASON_EXPIRED -> localizedCoreText(R.string.i18n_core_time_expired)
            UsageGuardRecord.END_REASON_LEFT_APP -> localizedCoreText(R.string.i18n_core_left_the_app_2)
            UsageGuardRecord.END_REASON_REPLACED -> localizedCoreText(R.string.i18n_core_replaced)
            UsageGuardRecord.END_REASON_HOME_BUTTON -> localizedCoreText(R.string.i18n_core_returned_home_2)
            UsageGuardRecord.END_REASON_USER_TERMINATED -> localizedCoreText(R.string.i18n_core_ended_manually_2)
            else -> localizedCoreText(R.string.i18n_core_unknown)
        }
    }

    fun effectiveUsedSeconds(record: UsageGuardRecord, now: Long = System.currentTimeMillis()): Long {
        // The expiry callback may run late after sleep. Count only the grant window,
        // not the delay; historical rows with no positive expiry still use their end time.
        val endAt = minOf(
            now,
            record.endedAt.takeIf { it > 0L } ?: now,
            record.expiresAt.takeIf { it > 0L } ?: now,
        )
        return ((endAt - record.grantedAt).coerceAtLeast(0L) / 1_000L)
    }

    fun formatUsedDuration(totalSeconds: Long): String {
        val safeSeconds = totalSeconds.coerceAtLeast(0L)
        if (safeSeconds < 60L) return localizedCoreText(R.string.i18n_core_s_4, safeSeconds)
        val minutes = safeSeconds / 60L
        val seconds = safeSeconds % 60L
        if (seconds == 0L) return localizedCoreText(R.string.i18n_core_min_4, minutes)
        return localizedCoreText(R.string.i18n_core_min_s_2, minutes, seconds)
    }

    private fun rankByCount(labels: List<String>): List<RankedItem> {
        return labels
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            .map { RankedItem(label = it.first, count = it.second) }
    }

    private fun periodLabel(timestamp: Long, zoneId: ZoneId): String {
        val hour = Instant.ofEpochMilli(timestamp).atZone(zoneId).hour
        return when (hour) {
            in 5..10 -> localizedCoreText(R.string.i18n_core_morning)
            in 11..13 -> localizedCoreText(R.string.i18n_core_midday)
            in 14..17 -> localizedCoreText(R.string.i18n_core_afternoon)
            in 18..20 -> localizedCoreText(R.string.i18n_core_evening)
            else -> localizedCoreText(R.string.i18n_core_night)
        }
    }

    private fun periodPriority(label: String): Int {
        return when (label) {
            localizedCoreText(R.string.i18n_core_night) -> 4
            localizedCoreText(R.string.i18n_core_evening) -> 3
            localizedCoreText(R.string.i18n_core_midday) -> 2
            localizedCoreText(R.string.i18n_core_afternoon) -> 1
            else -> 0
        }
    }

    private fun riskHint(period: RiskPeriod, periodLabel: String): String {
        return when (period.label) {
            localizedCoreText(R.string.i18n_core_night) -> localizedCoreText(R.string.i18n_core_requests_peak_at_night_consider_limiting_access_before_bed)
            localizedCoreText(R.string.i18n_core_evening) -> localizedCoreText(R.string.i18n_core_requests_peak_in_the_evening_try_planning_some_time_offline)
            localizedCoreText(R.string.i18n_core_midday) -> localizedCoreText(R.string.i18n_core_requests_peak_at_midday_set_a_limit_before_taking_a_break)
            localizedCoreText(R.string.i18n_core_afternoon) -> localizedCoreText(R.string.i18n_core_requests_peak_in_the_afternoon_be_mindful_of_task_switching)
            localizedCoreText(R.string.i18n_core_morning) -> localizedCoreText(R.string.i18n_core_requests_peak_in_the_morning_protect_your_first_hour)
            else -> localizedCoreText(R.string.i18n_core_quiet_period, periodLabel)
        }
    }
}
