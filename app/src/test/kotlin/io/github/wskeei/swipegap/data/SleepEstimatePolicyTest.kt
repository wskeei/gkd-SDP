package io.github.wskeei.swipegap.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SleepEstimatePolicyTest {
    @Test
    fun midnightBedSurvivesBathroomUnlockAndAlarmScreenOff() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        assertNull(d.off("2026-12-19T00:00:00Z"))
        assertNull(d.unlock("2026-12-19T03:00:00Z"))
        assertNull(d.off("2026-12-19T03:01:00Z"))
        // Alarm/NFC/etc. can turn on or present a window over the lockscreen. No user-present.
        assertNull(d.off("2026-12-19T07:05:00Z"))
        assertNull(d.unlock("2026-12-19T08:05:00Z"))
        val result = d.off("2026-12-19T08:16:00Z")!!
        assertEquals(SleepEstimateSource.AUTOMATIC, result.source)
        assertEquals(LocalDate.parse("2026-12-19"), result.wakeDate)
        assertEquals(Instant.parse("2026-12-19T00:00:00Z"), result.bedtime)
        assertEquals(Instant.parse("2026-12-19T08:05:00Z"), result.wakeTime)
    }

    @Test
    fun shortEveningChecksShiftTentativeBedtimeButIsolatedNightCheckDoesNot() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T22:00:00Z")
        d.unlock("2026-12-18T22:30:00Z")
        assertNull(d.off("2026-12-18T22:32:00Z"))
        d.unlock("2026-12-18T23:10:00Z")
        assertNull(d.off("2026-12-18T23:11:00Z"))
        d.unlock("2026-12-19T01:00:00Z")
        assertNull(d.off("2026-12-19T01:02:00Z"))
        d.unlock("2026-12-19T08:00:00Z")
        val night = d.off("2026-12-19T08:12:00Z")!!
        assertEquals(Instant.parse("2026-12-18T23:11:00Z"), night.bedtime)
        assertEquals(Instant.parse("2026-12-19T08:00:00Z"), night.wakeTime)
    }

    @Test
    fun dismissingAlarmDoesNotBackdateSustainedSessionEvenWhenClose() {
        val d = SleepEstimateDetector()
        d.unlock("2026-12-18T22:50:00Z")
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T07:58:00Z")
        assertNull(d.off("2026-12-19T07:59:00Z"))
        d.unlock("2026-12-19T08:03:00Z")
        assertEquals(Instant.parse("2026-12-19T08:03:00Z"), d.off("2026-12-19T08:15:00Z")?.wakeTime)
    }

    @Test
    fun clustersSeveralShortSessionsAndDeduplicatesBroadcasts() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        assertNull(d.off("2026-12-19T06:12:00Z"))
        assertNull(d.off("2026-12-19T06:12:00Z"))
        d.unlock("2026-12-19T06:15:00Z")
        assertNull(d.off("2026-12-19T06:16:00Z"))
        d.unlock("2026-12-19T06:20:00Z")
        assertEquals(Instant.parse("2026-12-19T06:10:00Z"), d.off("2026-12-19T06:21:00Z")?.wakeTime)
        assertNull(d.off("2026-12-19T06:21:00Z"))
    }

    @Test
    fun daytimeNapAndTooShortGapDoNotGenerateAnEstimate() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T19:15:00Z")
        d.unlock("2026-12-19T12:15:00Z") // More than the 15-hour maximum.
        assertNull(d.off("2026-12-19T12:30:00Z"))
        d.unlock("2026-12-19T13:05:00Z")
        assertNull(d.off("2026-12-19T13:20:00Z"))
        d.unlock("2026-12-20T03:25:00Z")
        d.off("2026-12-20T03:45:00Z")
        d.unlock("2026-12-20T06:12:00Z")
        assertNull(d.off("2026-12-20T06:40:00Z"))
    }

    @Test
    fun nextNightCanStartAfterDaytimeScreenOff() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        d.off("2026-12-19T06:40:00Z")
        d.unlock("2026-12-19T20:10:00Z")
        d.off("2026-12-19T20:11:00Z")
        d.unlock("2026-12-20T07:00:00Z")
        assertEquals(Instant.parse("2026-12-19T20:11:00Z"), d.off("2026-12-20T07:10:00Z")?.bedtime)
    }

    @Test
    fun missingStartOrLostSecureLockLeavesAnUnknownNight() {
        val d = SleepEstimateDetector()
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        assertNull(d.off("2026-12-19T06:45:00Z"))
        d.reset(enabledFromUi = true)
        d.off("2026-12-19T23:10:00Z")
        d.observe(SleepScreenSignal.LOST_LOCK, at("2026-12-19T23:15:00Z"))
        d.unlock("2026-12-20T06:10:00Z")
        assertNull(d.off("2026-12-20T06:45:00Z"))
    }

    @Test
    fun aTimeChangeOrTravelDoesNotFabricateAnInterval() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        val bedtime = "2026-12-18T23:10:00Z"
        d.off(bedtime)
        val unlock = at("2026-12-19T08:10:00Z").copy(
            elapsedMillis = at("2026-12-18T23:20:00Z").elapsedMillis,
        )
        d.observe(SleepScreenSignal.USER_PRESENT, unlock)
        val screenOff = at("2026-12-19T08:30:00Z").copy(
            elapsedMillis = at("2026-12-18T23:40:00Z").elapsedMillis,
        )
        assertNull(d.observe(SleepScreenSignal.SCREEN_OFF, screenOff))
        d.reset(enabledFromUi = true)
        d.off(bedtime)
        val otherZone = ZoneId.of("Europe/Paris")
        d.unlock("2026-12-19T07:15:00Z", otherZone)
        assertNull(d.off("2026-12-19T07:30:00Z", otherZone))
    }

    @Test
    fun daylightSavingChangeUsesElapsedDurationAndLocallyDatedWake() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        val america = ZoneId.of("America/New_York")
        d.off("2026-03-08T04:30:00Z", america) // March 7 23:30, before DST starts.
        d.unlock("2026-03-08T11:10:00Z", america) // March 8 07:10, after DST starts.
        val result = d.off("2026-03-08T11:20:00Z", america)!!
        assertEquals(america, result.zoneId)
        assertEquals(LocalDate.parse("2026-03-08"), result.wakeDate)
        assertEquals(Instant.parse("2026-03-08T04:30:00Z"), result.bedtime)
    }

    @Test
    fun manualCorrectionAllowsDifferentScheduleButNotInvertedFutureOrMismatchedDate() {
        val now = Instant.parse("2026-12-19T18:00:00Z")
        val morning = Instant.parse("2026-12-19T17:00:00Z")
        val bed = Instant.parse("2026-12-19T09:00:00Z")
        val zone = ZoneId.of("Asia/Shanghai")
        val date = LocalDate.parse("2026-12-20")
        assertTrue(isValidManualSleep(date, bed, morning, zone, now))
        assertFalse(isValidManualSleep(date.minusDays(1), bed, morning, zone, now))
        assertFalse(isValidManualSleep(date, morning, morning, zone, now))
        assertFalse(isValidManualSleep(date, bed, morning, zone, bed))
        assertFalse(isValidManualSleep(date, bed.minusSeconds(100_000), morning, zone, now))
    }

    @Test
    fun manualCorrectionWinsAndClearingRestoresCapturedPair() {
        val day = LocalDate.parse("2026-12-19")
        val bed = Instant.parse("2026-12-18T22:00:00Z")
        val wake = Instant.parse("2026-12-19T06:30:00Z")
        val automatic = SleepEstimateDay(day, bed, wake, SleepEstimateSource.AUTOMATIC, UTC)
        val manual = automatic.copy(bedtime = bed.plusSeconds(3600), source = SleepEstimateSource.MANUAL)
        val history = SleepEstimateHistory(false, mapOf(day to automatic), mapOf(day to manual))
        assertEquals(manual, history.day(day, UTC))
        assertEquals(automatic, history.copy(manual = emptyMap()).day(day, UTC))
        val missing = history.day(day.minusDays(1), UTC)
        assertEquals(SleepEstimateSource.MISSING, missing.source)
        assertNull(missing.bedtime)
        assertNull(missing.wakeTime)
    }

    private fun SleepEstimateDetector.off(utc: String, zone: ZoneId = UTC) =
        observe(SleepScreenSignal.SCREEN_OFF, at(utc, zone))

    private fun SleepEstimateDetector.unlock(utc: String, zone: ZoneId = UTC) =
        observe(SleepScreenSignal.USER_PRESENT, at(utc, zone))

    private fun at(utc: String, zone: ZoneId = UTC): SleepSignalTime {
        val instant = Instant.parse(utc)
        return SleepSignalTime(instant, instant.toEpochMilli(), zone)
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
    }
}
