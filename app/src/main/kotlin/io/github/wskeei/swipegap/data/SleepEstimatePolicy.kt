package io.github.wskeei.swipegap.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

enum class SleepEstimateSource { AUTOMATIC, MANUAL, MISSING }

data class SleepEstimateDay(
    val wakeDate: LocalDate,
    val bedtime: Instant?,
    val wakeTime: Instant?,
    val source: SleepEstimateSource,
    val zoneId: ZoneId,
)

internal data class SleepEstimateHistory(
    val trackingEnabled: Boolean,
    val automatic: Map<LocalDate, SleepEstimateDay>,
    val manual: Map<LocalDate, SleepEstimateDay>,
) {
    fun day(date: LocalDate, zone: ZoneId) = manual[date] ?: automatic[date]
        ?: SleepEstimateDay(date, null, null, SleepEstimateSource.MISSING, zone)
}

// No Android dependency: elapsed time guards clock changes while local time defines the overnight window.
internal data class SleepSignalTime(
    val time: Instant,
    val elapsedMillis: Long,
    val zone: ZoneId,
) {
    fun follows(other: SleepSignalTime): Boolean {
        val elapsed = elapsedMillis - other.elapsedMillis
        val wall = Duration.between(other.time, time).toMillis()
        return zone == other.zone && elapsed >= 0 && abs(elapsed - wall) <= 120_000L
    }
}

internal enum class SleepScreenSignal { SCREEN_OFF, USER_PRESENT, LOST_LOCK }

/**
 * Estimates non-use, not sleep. The app must observe an evening screen-off and a confirmed
 * morning routine in the same process. Screen-on, alarms and notifications are not inputs.
 */
internal class SleepEstimateDetector {
    private var lastSignal: SleepSignalTime? = null
    private var lastOff: SleepSignalTime? = null
    private var userPresent: SleepSignalTime? = null
    private var justEnabled = false
    private var firstMorningUse: SleepSignalTime? = null
    private var morningUseMillis = 0L
    private var morningSessions = 0

    fun reset(enabledFromUi: Boolean = false) {
        lastSignal = null
        lastOff = null
        userPresent = null
        justEnabled = enabledFromUi
        resetMorning()
    }

    fun observe(signal: SleepScreenSignal, at: SleepSignalTime): SleepEstimateDay? {
        if (signal == SleepScreenSignal.LOST_LOCK) {
            reset()
            return null
        }
        if (lastSignal?.let { at.elapsedMillis < it.elapsedMillis } == true) return null
        if (lastSignal?.let { !at.follows(it) } == true) reset()
        if (lastOff?.let { !at.follows(it) } == true) reset()
        lastSignal = at
        if (signal == SleepScreenSignal.USER_PRESENT) {
            if (userPresent == null) userPresent = at
            return null
        }
        val use = userPresent
        val length = use?.let { at.elapsedMillis - it.elapsedMillis } ?: 0L
        val result = if (use != null) confirmMorning(use, length, at) else null
        // Separate an early, tentative bedtime from an established stretch of non-use.
        // Short evening/pre-dawn sessions can shift bedtime only while the prior screen-off
        // is recent. A morning unlock is never a bedtime adjustment.
        val previousOff = lastOff
        val nextNight = bedtimeNight(at)
        val adjustTentativeBedtime = use != null && previousOff != null &&
            length >= MIN_CLUSTER_SESSION && nextNight != null && bedtimeNight(previousOff) == nextNight &&
            use.time.atZone(use.zone).hour !in 4..12 &&
            use.elapsedMillis - previousOff.elapsedMillis in 0L..TENTATIVE_BEDTIME
        if (justEnabled || adjustTentativeBedtime || use != null && (
                previousOff == null || length >= SUSTAINED_USE ||
                    nextNight != null && bedtimeNight(previousOff) != nextNight
                )
        ) {
            lastOff = at
            resetMorning()
        }
        justEnabled = false
        userPresent = null
        return result
    }

    private fun confirmMorning(
        use: SleepSignalTime,
        length: Long,
        at: SleepSignalTime,
    ): SleepEstimateDay? {
        val off = lastOff ?: return null
        val bed = off.time.atZone(off.zone)
        val wake = use.time.atZone(use.zone)
        val wakeDate = wake.toLocalDate()
        val gap = use.elapsedMillis - off.elapsedMillis
        if (wake.hour !in 4..12 || gap !in 3 * HOUR..15 * HOUR ||
            !(bed.toLocalDate() == wakeDate.minusDays(1) && bed.hour >= 19 ||
                bed.toLocalDate() == wakeDate && bed.hour < 5)
        ) return null

        if (firstMorningUse?.let { at.elapsedMillis - it.elapsedMillis > MORNING_CLUSTER } == true) {
            resetMorning()
        }
        val sustained = length >= SUSTAINED_USE
        val clustered = morningSessions >= 2 && length >= MIN_CLUSTER_SESSION &&
            morningUseMillis + length >= 4 * MINUTE
        if (sustained || clustered) {
            // An isolated earlier unlock may be dismissing an alarm. If there is a sustained
            // session, prefer its start over a single short earlier session, even close by.
            val first = if (clustered) firstMorningUse ?: use else use
            lastOff = null
            resetMorning()
            // Persist the first real use in the confirmed interval, not the confirmation time.
            return SleepEstimateDay(wakeDate, off.time, first.time, SleepEstimateSource.AUTOMATIC, use.zone)
        }
        if (length >= MIN_CLUSTER_SESSION) {
            if (firstMorningUse == null) firstMorningUse = use
            morningSessions++
            morningUseMillis += length
        }
        return null
    }

    private fun bedtimeNight(at: SleepSignalTime): LocalDate? {
        val local = at.time.atZone(at.zone)
        return when {
            local.hour >= 19 -> local.toLocalDate().plusDays(1)
            local.hour < 5 -> local.toLocalDate()
            else -> null
        }
    }

    private fun resetMorning() {
        firstMorningUse = null
        morningSessions = 0
        morningUseMillis = 0L
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val SUSTAINED_USE = 8 * MINUTE
        const val TENTATIVE_BEDTIME = 90 * MINUTE
        const val MORNING_CLUSTER = 20 * MINUTE
        const val MIN_CLUSTER_SESSION = 45_000L
    }
}

internal fun isValidManualSleep(
    wakeDate: LocalDate,
    bedtime: Instant,
    wakeTime: Instant,
    zone: ZoneId,
    now: Instant,
): Boolean {
    val bedDate = bedtime.atZone(zone).toLocalDate()
    return bedtime < wakeTime && wakeTime <= now &&
        Duration.between(bedtime, wakeTime) < Duration.ofHours(24) &&
        wakeTime.atZone(zone).toLocalDate() == wakeDate &&
        (bedDate == wakeDate || bedDate == wakeDate.minusDays(1))
}
