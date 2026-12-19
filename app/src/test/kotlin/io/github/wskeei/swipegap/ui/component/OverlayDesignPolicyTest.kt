package io.github.wskeei.swipegap.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class OverlayDesignPolicyTest {
    @Test
    fun resolveCanonicalTagNameMatchesExistingTagCaseInsensitively() {
        val existing = listOf("Work", "学习", "社交")

        assertEquals("Work", OverlayDesignPolicy.resolveCanonicalTagName("  work  ", existing))
        assertEquals("Work", OverlayDesignPolicy.resolveCanonicalTagName("WORK", existing))
        assertEquals("查资料", OverlayDesignPolicy.resolveCanonicalTagName(" 查资料 ", existing))
        assertNull(OverlayDesignPolicy.resolveCanonicalTagName("   ", existing))
    }

    @Test
    fun sanitizeCustomMinutesInputKeepsBoundedDigitsOnly() {
        assertEquals("15", OverlayDesignPolicy.sanitizeCustomMinutesInput("15m"))
        assertEquals("1440", OverlayDesignPolicy.sanitizeCustomMinutesInput("144099999"))
        assertEquals("", OverlayDesignPolicy.sanitizeCustomMinutesInput("abc"))
    }

    @Test
    fun countdownUrgencyTransitionsAtWarningAndCriticalBoundaries() {
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Normal,
            OverlayDesignPolicy.countdownUrgency(OverlayDesignPolicy.COUNTDOWN_WARNING_THRESHOLD_MS + 1L),
        )
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Warning,
            OverlayDesignPolicy.countdownUrgency(OverlayDesignPolicy.COUNTDOWN_WARNING_THRESHOLD_MS),
        )
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Warning,
            OverlayDesignPolicy.countdownUrgency(OverlayDesignPolicy.COUNTDOWN_CRITICAL_THRESHOLD_MS + 1L),
        )
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Critical,
            OverlayDesignPolicy.countdownUrgency(OverlayDesignPolicy.COUNTDOWN_CRITICAL_THRESHOLD_MS),
        )
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Critical,
            OverlayDesignPolicy.countdownUrgency(0L),
        )
    }

    @Test
    fun reasonProgressCountsTrimmedCharactersAndClampsFraction() {
        val short = OverlayDesignPolicy.reasonProgress("  查资料  ", minLength = 8)
        assertEquals(3, short.trimmedLength)
        assertEquals(5, short.remaining)
        assertFalse(short.satisfied)
        assertEquals(3f / 8f, short.fraction, 0.0001f)

        val exact = OverlayDesignPolicy.reasonProgress("查资料并核对会议纪要", minLength = 8)
        assertTrue(exact.satisfied)
        assertEquals(0, exact.remaining)
        assertEquals(1f, exact.fraction, 0.0001f)

        val zeroMin = OverlayDesignPolicy.reasonProgress("", minLength = 0)
        assertTrue(zeroMin.satisfied)
        assertEquals(1f, zeroMin.fraction, 0.0001f)
    }

    @Test
    fun formatCompactTimestampUsesRelativeTodayYesterdayAndDateFormats() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(2026, 12, 19, 14, 30, 0, 0, zone).toInstant().toEpochMilli()
        val today = ZonedDateTime.of(2026, 12, 19, 9, 5, 0, 0, zone).toInstant().toEpochMilli()
        val yesterday = ZonedDateTime.of(2026, 12, 18, 22, 15, 0, 0, zone).toInstant().toEpochMilli()
        val earlierSameYear = ZonedDateTime.of(2026, 11, 3, 8, 0, 0, 0, zone).toInstant().toEpochMilli()
        val previousYear = ZonedDateTime.of(2025, 12, 31, 23, 59, 0, 0, zone).toInstant().toEpochMilli()

        assertEquals("今天 09:05", OverlayDesignPolicy.formatCompactTimestamp(today, now, zone))
        assertEquals("昨天 22:15", OverlayDesignPolicy.formatCompactTimestamp(yesterday, now, zone))
        assertEquals("11/03 08:00", OverlayDesignPolicy.formatCompactTimestamp(earlierSameYear, now, zone))
        assertEquals("2025/12/31 23:59", OverlayDesignPolicy.formatCompactTimestamp(previousYear, now, zone))
    }
}
