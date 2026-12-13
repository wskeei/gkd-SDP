package io.github.wskeei.swipegap.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDateTime

class WeeklyScheduleTest {
    private val monday = LocalDateTime.of(2026, 12, 7, 9, 0)

    private fun checkWindow(
        start: String,
        end: String,
        now: LocalDateTime,
        expected: Boolean,
        valid: Boolean = true,
    ) {
        val app = BlockTimeRule(0, 0, "sample", start, end, "1", createdAt = 0)
        val url = UrlTimeRule(0, 0, 1, start, end, "1", createdAt = 0)
        val focus = FocusRule(name = "sample", startTime = start, endTime = end, daysOfWeek = "1")
        assertEquals(expected, app.isActiveAt(now))
        assertEquals(expected, url.isActiveAt(now))
        assertEquals(expected, focus.isActiveAt(now))
        assertEquals(valid && !expected, app.copy(isAllowMode = true).isActiveAt(now))
        assertEquals(valid && !expected, url.copy(isAllowMode = true).isActiveAt(now))
        assertFalse(app.copy(enabled = false, isAllowMode = true).isActiveAt(now))
        assertFalse(url.copy(enabled = false, isAllowMode = true).isActiveAt(now))
        assertFalse(focus.copy(ruleType = FocusRule.RULE_TYPE_QUICK_START).isActiveAt(now))
    }

    @Test
    fun boundariesAndOvernightCarryUseTheStartingWeekday() {
        checkWindow("09:00", "18:00", monday, true)
        checkWindow("09:00", "18:00", monday.plusHours(9), false)
        checkWindow("00:00", "23:59", monday.withHour(23).withMinute(59).withSecond(59), true)
        checkWindow("12:00", "12:00", monday, true)
        checkWindow("12:00", "12:00", monday.plusDays(1), false)
        checkWindow("22:00", "08:00", monday.withHour(7), false)
        checkWindow("22:00", "08:00", monday.withHour(22), true)
        checkWindow("22:00", "08:00", monday.plusDays(1).withHour(7), true)
        checkWindow("22:00", "08:00", monday.plusDays(1).withHour(8), false)
    }

    @Test
    fun malformedTimesRemainInactiveEvenInAllowMode() {
        for (bad in listOf("", "9:00", "24:00", "10:60", "10:00:00")) {
            checkWindow(bad, "18:00", monday, false, valid = false)
            checkWindow("09:00", bad, monday, false, valid = false)
        }
    }
}
