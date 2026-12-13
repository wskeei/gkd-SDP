package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.AppInstallLog

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class InstallHeatmapTest {
    private val utc = ZoneId.of("UTC")
    private val today = LocalDate.of(2025, 11, 5)

    private fun at(d: LocalDate, h: Int, m: Int = 0, z: ZoneId = utc) = d.atTime(h, m).atZone(z)
    private fun install(p: String, t: ZonedDateTime) = AppInstallLog(
        packageName = p,
        appName = p,
        action = AppInstallLog.ACTION_INSTALL,
        timestamp = t.toInstant().toEpochMilli(),
        date = t.toLocalDate().toString(),
    )
    private fun uninstall(p: String, t: ZonedDateTime) = install(p, t).copy(action = AppInstallLog.ACTION_UNINSTALL)

    @Test
    fun emptyLogsReturn90ZeroDays() {
        val res = installHeatmap(emptyList(), today, utc)
        assertEquals(90, res.size)
        assertEquals(List(90) { 0 }, (0L..89L).map { res[today.minusDays(it)] })
    }

    @Test
    fun carryInIncludesUninstallDayAndExcludesPriorUninstall() {
        val start = today.minusDays(89)
        val mid = today.minusDays(40)
        val res = installHeatmap(listOf(
            uninstall("leave", at(mid, 8)), install("stay", at(start.minusDays(30), 10)),
            install("leave", at(start.minusDays(20), 10)), uninstall("gone", at(start.minusDays(1), 23)),
            install("gone", at(start.minusDays(25), 10)),
        ), today, utc)
        assertEquals(listOf(90, 2, 2, 1, 1), listOf(res.size, res[start], res[mid], res[mid.plusDays(1)], res[today]))
    }

    @Test
    fun reinstallSameDayAndAfterGapCountsDistinct() {
        val (d1, d2, d3, d4) = (4L downTo 1L).map { today.minusDays(it) }
        val res = installHeatmap(listOf(
            uninstall("a", at(today, 18)), install("a", at(d4, 8)), uninstall("a", at(d2, 12)),
            install("a", at(d1, 15)), uninstall("a", at(d1, 10)), install("a", at(d1, 9)),
        ), today, utc)
        assertEquals(listOf(0, 1, 1, 0, 1, 1), listOf(today.minusDays(5), d1, d2, d3, d4, today).map { res[it] })
    }

    @Test
    fun futureLogsIgnoredOutsideWindow() {
        val next = today.plusDays(1)
        val res = installHeatmap(listOf(
            install("now", at(today, 10)), uninstall("now", at(next, 0, 5)), install("fut", at(next, 0, 1)),
        ), today, utc)
        assertEquals(listOf(90, 0, 1, null), listOf(res.size, res[today.minusDays(1)], res[today], res[next]))
    }

    @Test
    fun dstFallBackOverlapAnd25HourDayUseZone() {
        val ny = ZoneId.of("America/New_York")
        val (prev, fallBack, next) = (1..3).map { LocalDate.of(2025, 11, it) }
        val ov = at(fallBack, 1, 30, ny)
        val res = installHeatmap(listOf(
            install("ov", ov.withEarlierOffsetAtOverlap()), uninstall("ov", ov.withLaterOffsetAtOverlap()),
            install("reb", at(prev, 23, 30, ny)), uninstall("reb", ov.withEarlierOffsetAtOverlap()), install("reb", ov.withLaterOffsetAtOverlap()),
            install("h25", at(fallBack, 23, 30, ny)),
        ), next, ny)
        assertEquals(listOf(90, 0, 1, 3, 2), listOf(res.size, res[prev.minusDays(1)], res[prev], res[fallBack], res[next]))
    }

    @Test
    fun detailPreservesSeparateInstallsAndIgnoresNextDayRemoval() {
        val first = install("sample", at(today.minusDays(1), 20))
        val next = install("sample", at(today, 12))
        val removed = uninstall("sample", at(today, 8))
        val logs = listOf(next, first, removed, next, uninstall("sample", at(today.plusDays(1), 0)))
        val rows = presenceOnDate(logs, today, utc) { false }
        assertEquals(listOf(next.timestamp, first.timestamp), rows.map { it.installTime })
        assertEquals(listOf(null, removed.timestamp), rows.map { it.uninstallTime })
        assertEquals(1, installHeatmap(logs, today, utc)[today])
    }

    @Test
    fun csvQuotesNamesAndProtectsFormulaPrefixes() {
        assertEquals("\"-\"", csvField("-"))
        assertEquals("\"a,\"\"b\"\"\nc\"", csvField("a,\"b\"\nc"))
        assertEquals("\"' =1+2\"", csvField(" =1+2"))
    }
}
