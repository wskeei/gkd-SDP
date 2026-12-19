package io.github.wskeei.swipegap.service

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReenableEnforcerTest {
    @Test
    fun intervalZeroUsesAggressivePoll() {
        assertEquals(15_000L, AutoReenableEnforcer.computeDelayMs(0))
    }

    @Test
    fun enforceOperationsExecutesAllAndReturnsUpdatedCount() = runBlocking {
        val updated = AutoReenableEnforcer.runEnableOperations(
            listOf(
                { 2 },
                { 0 },
                { 3 },
            )
        )
        assertEquals(5, updated)
    }

    @Test
    fun defaultOperationsIncludeAppConfigReenable() {
        assertTrue(AutoReenableEnforcer.defaultOperationNames().contains("app_config"))
    }

    @Test
    fun defaultOperationsIncludeUsageGuardSwitchRecovery() {
        assertTrue(AutoReenableEnforcer.defaultOperationNames().contains("usage_guard_switch"))
    }

    @Test
    fun defaultOperationsIncludeAccessibilityGuardRecovery() {
        assertTrue(
            AutoReenableEnforcer.defaultOperationNames().contains("accessibility_guard_switch")
        )
    }

    @Test
    fun shorterIntervalInterruptsOldWaitWithoutAnotherEnforcement() = runBlocking {
        val intervals = kotlinx.coroutines.flow.MutableStateFlow(240)
        val waits = mutableListOf<Long>()
        AutoReenableEnforcer.awaitNextCheck(intervals, { waits.add(it) }) { delayMs, changed ->
            if (delayMs == 14_400_000L) {
                intervals.value = 0
                changed()
                true
            } else false
        }
        assertEquals(listOf(14_400_000L, 15_000L), waits)
    }
}
