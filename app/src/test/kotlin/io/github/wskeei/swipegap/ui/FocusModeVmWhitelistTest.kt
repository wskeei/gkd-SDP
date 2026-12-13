package io.github.wskeei.swipegap.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusModeVmWhitelistTest {
    @Test
    fun ensureSelfWhitelisted_addsSelfWhenMissing() {
        val result = FocusModeVm.ensureSelfWhitelisted(
            packages = listOf("com.example.app"),
            selfPackage = "io.github.wskeei.swipegap"
        )

        assertEquals(listOf("io.github.wskeei.swipegap", "com.example.app"), result)
    }

    @Test
    fun ensureSelfWhitelisted_keepsListWhenAlreadyContainsSelf() {
        val result = FocusModeVm.ensureSelfWhitelisted(
            packages = listOf("io.github.wskeei.swipegap", "com.example.app"),
            selfPackage = "io.github.wskeei.swipegap"
        )

        assertEquals(listOf("io.github.wskeei.swipegap", "com.example.app"), result)
    }
}
