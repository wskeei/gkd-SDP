package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.SleepEstimateDay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat get() = DateTimeFormatter.ofPattern(HomePhrase.MMM_D.text(), Locale.getDefault())
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val stampFormat get() = DateTimeFormatter.ofPattern(HomePhrase.MMM_D_HH_MM.text(), Locale.getDefault())

internal fun sleepDayLabel(date: LocalDate): String = dayFormat.format(date)
internal fun sleepTimeLabel(time: LocalTime): String = clockFormat.format(time)
internal fun sleepDurationLabel(minutes: Long): String = when {
    minutes == 0L -> HomePhrase.UNDER_1_MIN.text()
    minutes < 60L -> HomePhrase.MIN.text(minutes)
    minutes % 60L == 0L -> HomePhrase.HR.text(minutes / 60)
    else -> HomePhrase.HR_MIN.text(minutes / 60, minutes % 60)
}

internal data class SleepDayPresentation(
    val day: SleepEstimateDay,
    val dateLabel: String,
    val bedtimeLabel: String?,
    val wakeTimeLabel: String?,
    val minutes: Long?,
) {
    companion object {
        fun from(day: SleepEstimateDay): SleepDayPresentation {
            val bedtime = day.bedtime
            val wakeTime = day.wakeTime
            val minutes = if (bedtime != null && wakeTime != null && bedtime < wakeTime) {
                Duration.between(bedtime, wakeTime).toMinutes()
            } else {
                null
            }
            return SleepDayPresentation(
                day = day,
                dateLabel = sleepDayLabel(day.wakeDate),
                bedtimeLabel = bedtime?.atZone(day.zoneId)?.let(stampFormat::format),
                wakeTimeLabel = wakeTime?.atZone(day.zoneId)?.let(stampFormat::format),
                minutes = minutes,
            )
        }
    }
}

internal data class SleepTrendPresentation(
    val oldestFirst: List<SleepDayPresentation>,
    val completeCount: Int,
    val meanMinutes: Long?,
) {
    companion object {
        fun from(recentNewestFirst: List<SleepDayPresentation>): SleepTrendPresentation {
            val days = recentNewestFirst.take(7).asReversed()
            val complete = days.mapNotNull { it.minutes }
            return SleepTrendPresentation(
                oldestFirst = days,
                completeCount = complete.size,
                meanMinutes = complete.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size },
            )
        }
    }
}

internal data class SleepCorrectionDraft(
    val wakeDate: LocalDate,
    val zone: ZoneId,
    val bedtimeDate: LocalDate,
    val bedtime: LocalTime?,
    val wakeTime: LocalTime?,
) {
    val hasBothTimes: Boolean get() = bedtime != null && wakeTime != null

    fun resolve(now: Instant): SleepCorrectionResolution {
        if (bedtime == null || wakeTime == null) {
            return SleepCorrectionResolution.Invalid(HomePhrase.SELECT_A_BEDTIME_AND_WAKE_TIME.text())
        }
        if (bedtimeDate != wakeDate && bedtimeDate != wakeDate.minusDays(1)) {
            return SleepCorrectionResolution.Invalid(HomePhrase.BEDTIME_MUST_BE_ON_THE_WAKE_DATE.text())
        }
        val start = resolveLocalTime(bedtimeDate, bedtime)
            ?: return SleepCorrectionResolution.Invalid(HomePhrase.THAT_BEDTIME_DOES_NOT_EXIST_IN_THE.text())
        val end = resolveLocalTime(wakeDate, wakeTime)
            ?: return SleepCorrectionResolution.Invalid(HomePhrase.THAT_WAKE_TIME_DOES_NOT_EXIST_IN.text())
        if (end > now) return SleepCorrectionResolution.Invalid(HomePhrase.WAKE_TIME_CANNOT_BE_IN_THE_FUTURE.text())
        if (end <= start) return SleepCorrectionResolution.Invalid(HomePhrase.WAKE_TIME_MUST_BE_AFTER_BEDTIME.text())
        if (Duration.between(start, end) >= Duration.ofDays(1)) {
            return SleepCorrectionResolution.Invalid(HomePhrase.A_RECORD_MUST_BE_SHORTER_THAN_24.text())
        }
        return SleepCorrectionResolution.Valid(start, end)
    }

    private fun resolveLocalTime(date: LocalDate, time: LocalTime): Instant? {
        val local = LocalDateTime.of(date, time)
        // Zone rules omit nonexistent DST times and list the earlier offset first for overlaps.
        return zone.rules.getValidOffsets(local).firstOrNull()?.let(local::toInstant)
    }

    companion object {
        fun from(day: SleepEstimateDay): SleepCorrectionDraft {
            val bedtime = day.bedtime?.atZone(day.zoneId)
            return SleepCorrectionDraft(
                wakeDate = day.wakeDate,
                zone = day.zoneId,
                bedtimeDate = bedtime?.toLocalDate() ?: day.wakeDate.minusDays(1),
                bedtime = bedtime?.toLocalTime(),
                wakeTime = day.wakeTime?.atZone(day.zoneId)?.toLocalTime(),
            )
        }
    }
}

internal sealed interface SleepCorrectionResolution {
    data class Valid(val bedtime: Instant, val wakeTime: Instant) : SleepCorrectionResolution
    data class Invalid(val message: String) : SleepCorrectionResolution
}
