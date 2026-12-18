package io.github.wskeei.swipegap.data

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.util.AtomicFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SleepEstimateRepository(context: Context) {

    private val appContext = context.applicationContext
    private val file by lazy { AtomicFile(File(appContext.noBackupFilesDir, "sleep-estimates.tsv")) }

    val supportsAutomatic: Boolean
        get() = appContext.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    suspend fun isTrackingEnabled(): Boolean = access { read().trackingEnabled }

    suspend fun setTrackingEnabled(enabled: Boolean) = access {
        require(!enabled || supportsAutomatic)
        val current = read()
        if (enabled != current.trackingEnabled) {
            save(current.copy(trackingEnabled = enabled))
            detector.reset(enabledFromUi = enabled && canObserveUnlock())
            generation++
            trackingGeneration = generation.takeIf { enabled }
        }
    }

    /** Returns newest days first. Missing signal means an empty row, not a zero-hour sleep. */
    suspend fun loadRecent(days: Int = 14): List<SleepEstimateDay> = access {
        require(days in 1..MAX_RECENT_DAYS)
        val current = read()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        List(days) { index ->
            val date = today.minusDays(index.toLong())
            current.day(date, zone)
        }
    }

    suspend fun setCorrection(wakeDate: LocalDate, bedtime: Instant, wakeTime: Instant) = access {
        val current = read()
        // Preserve the local times shown in the row even if the device later changes timezone.
        val zone = current.manual[wakeDate]?.zoneId ?: current.automatic[wakeDate]?.zoneId
        ?: ZoneId.systemDefault()
        require(isValidManualSleep(wakeDate, bedtime, wakeTime, zone, Instant.now()))
        val correction = SleepEstimateDay(wakeDate, bedtime, wakeTime, SleepEstimateSource.MANUAL, zone)
        save(current.copy(manual = current.manual + (wakeDate to correction)))
    }

    suspend fun clearCorrection(wakeDate: LocalDate) = access {
        val current = read()
        if (wakeDate in current.manual) save(current.copy(manual = current.manual - wakeDate))
    }

    /**
     * Reuse the app's existing screen receiver. No new permission, service, scheduler or
     * raw event log. Process death intentionally drops an unfinished observation.
     */
    internal fun startObservation(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            try {
                mutex.withLock {
                    if (read().trackingEnabled && trackingGeneration == null) {
                        generation++
                        trackingGeneration = generation
                    }
                }
            } catch (_: IOException) {
                // Leave tracking disabled until storage can be read.
            }
            for (event in screenEvents) {
                try {
                    mutex.withLock {
                        if (event.generation == trackingGeneration) {
                            val estimate = detector.observe(event.signal, event.at)
                            val current = read()
                            if (estimate != null && estimate.wakeDate !in current.automatic) {
                                val threshold = estimate.wakeDate.minusDays(MAX_RECENT_DAYS.toLong() - 1)
                                val history = current.automatic.filterKeys { it >= threshold } +
                                    (estimate.wakeDate to estimate)
                                save(current.copy(automatic = history))
                            }
                        }
                    }
                } catch (_: IOException) {
                    // A failed write must not promote a partial record.
                }
            }
        }
    }

    internal fun observeScreenBroadcast(action: String) {
        val stamp = trackingGeneration ?: return
        if (action != Intent.ACTION_SCREEN_OFF && action != Intent.ACTION_USER_PRESENT) return
        val signal = when {
            !supportsAutomatic -> SleepScreenSignal.LOST_LOCK
            action == Intent.ACTION_SCREEN_OFF &&
                appContext.getSystemService(PowerManager::class.java)?.isInteractive == false ->
                SleepScreenSignal.SCREEN_OFF
            action == Intent.ACTION_USER_PRESENT && canObserveUnlock() -> SleepScreenSignal.USER_PRESENT
            else -> return
        }
        val at = SleepSignalTime(Instant.now(), SystemClock.elapsedRealtime(), ZoneId.systemDefault())
        screenEvents.trySend(ScreenEvent(signal, at, stamp))
    }

    private fun canObserveUnlock(): Boolean {
        val keyguard = appContext.getSystemService(KeyguardManager::class.java) ?: return false
        val power = appContext.getSystemService(PowerManager::class.java) ?: return false
        return power.isInteractive && keyguard.isDeviceSecure &&
            !keyguard.isDeviceLocked && !keyguard.isKeyguardLocked
    }

    private suspend fun <T> access(block: () -> T): T =
        withContext(Dispatchers.IO) { mutex.withLock { block() } }

    private fun read(): SleepEstimateHistory {
        cached?.let { return it }
        val lines = try {
            file.openRead().bufferedReader().use { it.readLines() }
        } catch (_: FileNotFoundException) {
            emptyList()
        }
        val enabled = lines.firstOrNull() == "enabled\t1"
        val automatic = mutableMapOf<LocalDate, SleepEstimateDay>()
        val manual = mutableMapOf<LocalDate, SleepEstimateDay>()
        lines.drop(1).forEach { line ->
            decodeDay(line)?.let { day ->
                val map = if (day.source == SleepEstimateSource.MANUAL) manual else automatic
                map[day.wakeDate] = day
            }
        }
        return SleepEstimateHistory(enabled, automatic, manual).also { cached = it }
    }

    private fun decodeDay(line: String): SleepEstimateDay? {
        val fields = line.split('\t')
        if (fields.size != 5) return null
        val source = when (fields[0]) {
            "A" -> SleepEstimateSource.AUTOMATIC
            "M" -> SleepEstimateSource.MANUAL
            else -> return null
        }
        return runCatching {
            val date = LocalDate.parse(fields[1])
            val bed = Instant.ofEpochMilli(fields[2].toLong())
            val wake = Instant.ofEpochMilli(fields[3].toLong())
            val zone = ZoneId.of(fields[4])
            SleepEstimateDay(date, bed, wake, source, zone)
                .takeIf { isValidManualSleep(date, bed, wake, zone, now = wake) }
        }.getOrNull()
    }

    private fun save(history: SleepEstimateHistory) {
        val data = buildString {
            appendLine("enabled\t" + if (history.trackingEnabled) "1" else "0")
            listOf("A" to history.automatic, "M" to history.manual).forEach { (kind, records) ->
                records.toSortedMap().values.forEach { day ->
                    appendLine("$kind\t${day.wakeDate}\t${day.bedtime!!.toEpochMilli()}\t" +
                        "${day.wakeTime!!.toEpochMilli()}\t${day.zoneId.id}")
                }
            }
        }
        val stream = file.startWrite()
        try {
            stream.write(data.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (failure: IOException) {
            file.failWrite(stream)
            throw failure
        }
        cached = history
    }

    private data class ScreenEvent(
        val signal: SleepScreenSignal,
        val at: SleepSignalTime,
        val generation: Long,
    )

    private companion object {
        const val MAX_RECENT_DAYS = 90
        val mutex = Mutex()
        val detector = SleepEstimateDetector()
        val screenEvents = Channel<ScreenEvent>(Channel.UNLIMITED)
        var cached: SleepEstimateHistory? = null
        var generation = 0L
        @Volatile var trackingGeneration: Long? = null
    }
}
