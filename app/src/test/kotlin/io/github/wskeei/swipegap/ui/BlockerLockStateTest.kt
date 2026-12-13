package io.github.wskeei.swipegap.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BlockerLockStateTest {
    @Test
    fun eachEditorKeepsItsOwnPresetAndCustomInput() {
        val app = BlockerLockState()
        val url = BlockerLockState()
        app.selectedLockDuration = 1440
        app.isCustomLockDuration = true
        app.customLockDaysText = "2"
        app.customLockHoursText = "3"
        assertEquals(51 * 3_600_000L, app.durationMillis())
        assertEquals(8 * 3_600_000L, url.durationMillis())
        app.isCustomLockDuration = false
        assertEquals(24 * 3_600_000L, app.durationMillis())
    }

    @Test
    fun missingOrNonPositiveCustomDurationDoesNotUseThePreset() {
        val state = BlockerLockState()
        state.isCustomLockDuration = true
        for (hours in listOf("", "0", "-1", "invalid")) {
            state.customLockHoursText = hours
            assertEquals(0L, state.durationMillis())
        }
    }
}
