package io.github.wskeei.swipegap.service

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassOverlayBlurContractTest {

    @Test
    fun blurControllerNeverClearsFlagSecureAndGuardsApi31Apis() {
        val helper = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/service/LiquidGlassOverlayWindowHelper.kt",
        ).readText()

        assertFalse(helper.contains("FLAG_SECURE.inv()"))
        assertTrue(helper.contains("Build.VERSION.SDK_INT < Build.VERSION_CODES.S"))
        assertTrue(helper.contains("addCrossWindowBlurEnabledListener"))
        assertTrue(helper.contains("removeCrossWindowBlurEnabledListener"))
        assertTrue(helper.contains("FLAG_BLUR_BEHIND"))
        assertTrue(helper.contains("blurBehindRadius"))
    }

    @Test
    fun fullScreenOverlaysDetachBlurListenerOnDestroy() {
        val services = listOf(
            "AppBlockerOverlayService.kt",
            "FocusOverlayService.kt",
            "InterceptOverlayService.kt",
            "AccessibilityGuardOverlayService.kt",
            "UsageGuardTimeoutOverlayService.kt",
            "UsageGuardRequestOverlayService.kt",
        )
        services.forEach { fileName ->
            val src = sourceFile(
                "app/src/main/kotlin/io/github/wskeei/swipegap/service/$fileName",
            ).readText()
            assertTrue("$fileName should apply LiquidGlassOverlayBlurController", src.contains("blurController.applyToParams("))
            assertTrue("$fileName should attach cross-window blur listener", src.contains("blurController.attachListener("))
            assertTrue("$fileName should detach blur listener on destroy", src.contains("blurController.detach(windowManager)"))
        }
    }

    @Test
    fun countdownOverlayPreservesFlagSecureAndAvoidsTalkBackLiveRegionSpam() {
        val src = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/service/UsageGuardCountdownOverlayService.kt",
        ).readText()
        assertTrue(src.contains("USAGE_GUARD_COUNTDOWN_OVERLAY_FLAGS"))
        assertTrue(src.contains("FLAG_SECURE"))
        assertFalse(src.contains("liveRegion"))
    }

    private fun sourceFile(relativePath: String): File {
        var directory = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }
}
