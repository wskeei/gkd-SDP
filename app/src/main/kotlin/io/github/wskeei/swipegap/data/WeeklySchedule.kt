package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import java.time.LocalDateTime
import java.time.LocalTime

private val clockPattern = Regex("[0-9]{2}:[0-9]{2}")

internal fun parseTimeOrNull(value: String): LocalTime? {
    if (!clockPattern.matches(value)) return null
    val hour = value.substring(0, 2).toInt()
    val minute = value.substring(3).toInt()
    if (hour > 23 || minute > 59) return null
    return LocalTime.of(hour, minute)
}

internal fun parseWeekdays(value: String): List<Int> =
    value.split(',').mapNotNull { it.trim().toIntOrNull() }

private val dayNames get() = listOf(localizedCoreText(R.string.i18n_core_mon), localizedCoreText(R.string.i18n_core_tue), localizedCoreText(R.string.i18n_core_wed), localizedCoreText(R.string.i18n_core_thu), localizedCoreText(R.string.i18n_core_fri), localizedCoreText(R.string.i18n_core_sat), localizedCoreText(R.string.i18n_core_sun))

internal fun formatWeekdays(days: List<Int>): String = when {
    days.isEmpty() -> localizedCoreText(R.string.i18n_core_not_set)
    days.size == 7 -> localizedCoreText(R.string.i18n_core_every_day)
    days == listOf(1, 2, 3, 4, 5) -> localizedCoreText(R.string.i18n_core_weekdays)
    days == listOf(6, 7) -> localizedCoreText(R.string.i18n_core_weekends)
    else -> dayNames.let { names -> days.mapNotNull { names.getOrNull(it - 1) } }.joinToString(localizedCoreText(R.string.i18n_core_list_separator))
}

internal fun matchesSchedule(
    now: LocalDateTime,
    startTime: String,
    endTime: String,
    daysOfWeek: String,
    isAllowMode: Boolean = false,
): Boolean {
    // Invalid times must remain inactive even when the result would be inverted.
    val start = parseTimeOrNull(startTime) ?: return false
    val end = parseTimeOrNull(endTime) ?: return false
    val days = parseWeekdays(daysOfWeek)
    val today = now.dayOfWeek
    val time = now.toLocalTime()
    val inWindow = when {
        start == end -> today.value in days
        // Templates use 23:59 to include the entire last minute.
        start < end -> today.value in days && time >= start &&
            (end == LocalTime.of(23, 59) || time < end)
        else -> (today.value in days && time >= start) ||
            (today.minus(1).value in days && time < end)
    }
    return if (isAllowMode) !inWindow else inWindow
}
