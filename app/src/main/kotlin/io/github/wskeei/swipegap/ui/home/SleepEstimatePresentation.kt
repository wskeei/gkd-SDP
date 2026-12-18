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

private val dayFormat = DateTimeFormatter.ofPattern("M月d日", Locale.ROOT)
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val stampFormat = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.ROOT)

internal fun sleepDayLabel(date: LocalDate): String = dayFormat.format(date)
internal fun sleepTimeLabel(time: LocalTime): String = clockFormat.format(time)
internal fun sleepDurationLabel(minutes: Long): String = when {
    minutes == 0L -> "不足 1 分钟"
    minutes < 60L -> "${minutes} 分钟"
    minutes % 60L == 0L -> "${minutes / 60} 小时"
    else -> "${minutes / 60} 小时 ${minutes % 60} 分钟"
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
            return SleepCorrectionResolution.Invalid("请选择入睡和醒来的时间。")
        }
        if (bedtimeDate != wakeDate && bedtimeDate != wakeDate.minusDays(1)) {
            return SleepCorrectionResolution.Invalid("入睡日期须为醒来当天或前一天。")
        }
        val start = resolveLocalTime(bedtimeDate, bedtime)
            ?: return SleepCorrectionResolution.Invalid("所选入睡时间在当地时区不存在，请重新选择。")
        val end = resolveLocalTime(wakeDate, wakeTime)
            ?: return SleepCorrectionResolution.Invalid("所选醒来时间在当地时区不存在，请重新选择。")
        if (end > now) return SleepCorrectionResolution.Invalid("醒来时间不能晚于现在。")
        if (end <= start) return SleepCorrectionResolution.Invalid("醒来时间必须晚于入睡时间。")
        if (Duration.between(start, end) >= Duration.ofDays(1)) {
            return SleepCorrectionResolution.Invalid("一条记录须少于 24 小时。")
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
