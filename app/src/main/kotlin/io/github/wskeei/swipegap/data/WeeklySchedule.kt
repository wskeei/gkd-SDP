package io.github.wskeei.swipegap.data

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

private val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

internal fun formatWeekdays(days: List<Int>): String = when {
    days.isEmpty() -> "未设置"
    days.size == 7 -> "每天"
    days == listOf(1, 2, 3, 4, 5) -> "工作日"
    days == listOf(6, 7) -> "周末"
    else -> days.mapNotNull { dayNames.getOrNull(it - 1) }.joinToString("、")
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
