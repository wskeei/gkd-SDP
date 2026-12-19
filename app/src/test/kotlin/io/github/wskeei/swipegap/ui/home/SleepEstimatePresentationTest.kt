package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class SleepEstimatePresentationTest {
    private lateinit var previousLocale: Locale

    @Before
    fun selectChineseForExistingFixtures() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
    }

    @After
    fun restoreLocale() { Locale.setDefault(previousLocale) }

    @Test
    fun englishLocaleLocalizesTheDayDurationAndValidation() {
        Locale.setDefault(Locale.US)
        assertEquals("Dec 18", sleepDayLabel(date))
        assertEquals("1 hr 2 min", sleepDurationLabel(62))
        assertEquals("Under 1 min", sleepDurationLabel(0))
        val draft = SleepCorrectionDraft(date, zone, date.minusDays(1), null, null)
        val invalid = draft.resolve(now) as SleepCorrectionResolution.Invalid
        assertEquals("Select a bedtime and wake time.", invalid.message)
    }

    private val date = LocalDate.parse("2026-12-18")
    private val zone = ZoneOffset.ofHours(8)
    private val bedtime = Instant.parse("2026-12-17T15:45:30Z")
    private val wakeTime = Instant.parse("2026-12-17T22:15:30Z")
    private val now = Instant.parse("2026-12-18T04:00:00Z")

    @Test
    fun showsBothCalendarDatesUsingTheRecordsOwnZone() {
        val row = render(date, bedtime, wakeTime, SleepEstimateSource.MANUAL)
        assertEquals("12月18日", row.dateLabel)
        assertEquals("12月17日 23:45", row.bedtimeLabel)
        assertEquals("12月18日 06:15", row.wakeTimeLabel)
        assertEquals(390L, row.minutes)
        assertEquals("6 小时 30 分钟", sleepDurationLabel(row.minutes!!))
        assertEquals("不足 1 分钟", sleepDurationLabel(0))
    }

    @Test
    fun trendKeepsMissingDatesButNeverAveragesThemAsZero() {
        val missing = render(date, null, null, SleepEstimateSource.MISSING)
        val valid = render(date.minusDays(1), bedtime.minusSeconds(86400), wakeTime.minusSeconds(86400))
        val partial = render(date.minusDays(2), bedtime.minusSeconds(172800), null, SleepEstimateSource.MISSING)
        val older = render(date.minusDays(7), bedtime.minusSeconds(7L * 86400L), wakeTime.minusSeconds(7L * 86400L))
        val newestFirst = listOf(missing, valid, partial) +
            (3L..6L).map { render(date.minusDays(it), null, null, SleepEstimateSource.MISSING) } + older

        val trend = SleepTrendPresentation.from(newestFirst)
        assertEquals(7, trend.oldestFirst.size)
        assertEquals(date.minusDays(6), trend.oldestFirst.first().day.wakeDate)
        assertEquals(date, trend.oldestFirst.last().day.wakeDate)
        assertEquals(1, trend.completeCount)
        assertEquals(390L, trend.meanMinutes)
        assertNull(partial.minutes)
        assertNull(SleepTrendPresentation.from(listOf(missing)).meanMinutes)
    }

    @Test
    fun missingTimesMustBePickedBeforeAManualRecordCanBeSaved() {
        val empty = SleepCorrectionDraft.from(render(date, null, null, SleepEstimateSource.MISSING).day)
        assertNull(empty.bedtime)
        assertNull(empty.wakeTime)
        assertTrue(!empty.hasBothTimes)
        assertTrue(empty.resolve(now) is SleepCorrectionResolution.Invalid)
        val bedtimeOnly = empty.copy(bedtime = LocalTime.of(23, 45))
        val wakeOnly = empty.copy(wakeTime = LocalTime.of(6, 15))
        assertTrue(!bedtimeOnly.hasBothTimes)
        assertTrue(!wakeOnly.hasBothTimes)
        assertTrue(bedtimeOnly.resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(wakeOnly.resolve(now) is SleepCorrectionResolution.Invalid)
        val complete = bedtimeOnly.copy(wakeTime = wakeOnly.wakeTime)
        assertTrue(complete.hasBothTimes)
        assertTrue(complete.resolve(now) is SleepCorrectionResolution.Valid)
    }

    @Test
    fun editStartsFromExistingValuesAndRejectsInvalidPairs() {
        val draft = SleepCorrectionDraft.from(render(date, bedtime, wakeTime).day)
        assertEquals(SleepCorrectionResolution.Valid(bedtime, wakeTime), draft.resolve(now))
        assertTrue(draft.copy(bedtimeDate = date, bedtime = LocalTime.of(8, 0)).resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(draft.copy(wakeTime = LocalTime.of(13, 30)).resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(draft.copy(bedtimeDate = date.minusDays(2)).resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(
            draft.copy(bedtime = LocalTime.MIDNIGHT, wakeTime = LocalTime.MIDNIGHT).resolve(now)
                is SleepCorrectionResolution.Invalid,
        )
    }

    @Test
    fun manualEditorRejectsSkippedClockTimesAndUsesEarlierOverlappingOffset() {
        val newYork = ZoneId.of("America/New_York")
        val springDay = LocalDate.parse("2026-03-08")
        val spring = SleepCorrectionDraft(
            wakeDate = springDay,
            zone = newYork,
            bedtimeDate = springDay.minusDays(1),
            bedtime = LocalTime.of(23, 0),
            wakeTime = LocalTime.of(2, 30),
        )
        assertTrue(spring.resolve(now) is SleepCorrectionResolution.Invalid)
        val fallDay = LocalDate.parse("2026-11-01")
        val fall = spring.copy(wakeDate = fallDay, bedtimeDate = fallDay.minusDays(1), wakeTime = LocalTime.of(1, 30))
        val resolved = fall.resolve(now) as SleepCorrectionResolution.Valid
        assertEquals(Instant.parse("2026-11-01T05:30:00Z"), resolved.wakeTime)
    }

    private fun render(
        date: LocalDate,
        bedtime: Instant?,
        wakeTime: Instant?,
        source: SleepEstimateSource = SleepEstimateSource.AUTOMATIC,
    ) = SleepDayPresentation.from(SleepEstimateDay(date, bedtime, wakeTime, source, zone))
}
