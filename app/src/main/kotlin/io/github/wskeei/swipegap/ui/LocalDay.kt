package io.github.wskeei.swipegap.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

internal data class LocalDay(val date: LocalDate, val zoneId: ZoneId)

internal fun localDayState(scope: CoroutineScope, clock: () -> Clock = Clock::systemDefaultZone) =
    localDayChanges(clock).stateIn(scope, SharingStarted.Eagerly, clock().localDay())

private fun Clock.localDay() = LocalDay(LocalDate.now(this), zone)

internal fun localDayChanges(
    clock: () -> Clock,
    waitForTick: suspend () -> Unit = { delay(60_000L) },
) = flow {
    while (true) {
        emit(clock().localDay())
        waitForTick()
    }
}
