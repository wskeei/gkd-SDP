package io.github.wskeei.swipegap.ui

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class LocalDayTest {
    @Test
    fun tracksMidnightTimeZoneChangesAndClockRollback() = runBlocking {
        val instant = Instant.parse("2026-12-13T23:59:00Z")
        val utc = ZoneOffset.UTC
        val east = ZoneOffset.ofHours(8)
        val clocks = listOf(
            Clock.fixed(instant, utc),
            Clock.fixed(instant.plusSeconds(60), utc),
            Clock.fixed(instant, east),
            Clock.fixed(instant, utc),
        )
        var index = 0
        val days = localDayChanges({ clocks[index] }) { index++ }.take(4).toList()
        val day = LocalDate.of(2026, 12, 13)
        assertEquals(
            listOf(LocalDay(day, utc), LocalDay(day.plusDays(1), utc), LocalDay(day.plusDays(1), east), LocalDay(day, utc)),
            days,
        )
    }
}
