package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.AppInstallLog
import java.time.LocalDate
import java.time.ZoneId

internal fun installHeatmap(
    logs: List<AppInstallLog>,
    today: LocalDate,
    zone: ZoneId,
): Map<LocalDate, Int> {
    val sorted = logs.sortedBy { it.timestamp }
    val installed = mutableSetOf<String>()
    val removedToday = mutableSetOf<String>()
    var cursor = 0

    fun replayBefore(day: LocalDate) {
        val end = day.atStartOfDay(zone).toInstant().toEpochMilli()
        while (cursor < sorted.size && sorted[cursor].timestamp < end) {
            val event = sorted[cursor++]
            val pkg = event.packageName
            when (event.action) {
                AppInstallLog.ACTION_INSTALL -> {
                    installed.add(pkg)
                    removedToday.remove(pkg)
                }
                AppInstallLog.ACTION_UNINSTALL -> if (installed.remove(pkg)) removedToday.add(pkg)
            }
        }
    }

    val start = today.minusDays(89)
    replayBefore(start)
    return buildMap {
        repeat(90) { offset ->
            val day = start.plusDays(offset.toLong())
            removedToday.clear()
            replayBefore(day.plusDays(1))
            // Reinstalls count once. Apps removed during the day still count for that day.
            put(day, installed.size + removedToday.size)
        }
    }
}

internal fun csvField(value: String): String {
    if (value == "-") return "\"-\""
    val safe = when (value.trimStart().firstOrNull()) {
        '=', '+', '-', '@' -> "'$value"
        else -> value
    }
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

data class PresenceInfo(
    val packageName: String,
    val appName: String,
    val installTime: Long,
    val uninstallTime: Long?,
    val isStillInstalledNow: Boolean
)

internal fun presenceOnDate(
    logs: List<AppInstallLog>,
    day: LocalDate,
    zone: ZoneId,
    isInstalled: (String) -> Boolean,
): List<PresenceInfo> {
    val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val carried = mutableMapOf<String, AppInstallLog>()
    val names = mutableMapOf<String, String>()
    val installs = mutableListOf<AppInstallLog>()
    val removals = mutableMapOf<String, ArrayDeque<Long>>()
    for (log in logs.sortedBy { it.timestamp }) {
        if (log.timestamp >= end) break
        val pkg = log.packageName
        names[pkg] = log.appName
        when (log.action) {
            AppInstallLog.ACTION_INSTALL -> {
                if (log.timestamp < start) carried[pkg] = log else installs.add(log)
            }
            AppInstallLog.ACTION_UNINSTALL -> {
                if (log.timestamp < start) carried.remove(pkg)
                else removals.getOrPut(pkg) { ArrayDeque() }.addLast(log.timestamp)
            }
        }
    }

    // The detail view keeps reinstall sessions separate, even on the same day.
    return (carried.values + installs).distinctBy { it.packageName to it.timestamp }.map { log ->
        val pkg = log.packageName
        val times = removals[pkg]
        while (times != null && times.isNotEmpty() && times.first() <= log.timestamp) {
            times.removeFirst()
        }
        PresenceInfo(
            packageName = pkg,
            appName = if (log.timestamp < start) names.getValue(pkg) else log.appName,
            installTime = log.timestamp,
            uninstallTime = times?.firstOrNull(),
            isStillInstalledNow = isInstalled(pkg),
        )
    }.sortedByDescending { it.installTime }
}
