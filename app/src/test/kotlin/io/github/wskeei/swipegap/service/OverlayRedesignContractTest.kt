package io.github.wskeei.swipegap.service

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayRedesignContractTest {

    @Test
    fun fullScreenOverlaysRespectSafeDrawingInsetsAndScroll() {
        val safeDrawingOverlays = listOf(
            "AppBlockerOverlayService.kt",
            "InterceptOverlayService.kt",
            "FocusOverlayService.kt",
            "UsageGuardTimeoutOverlayService.kt",
            "AccessibilityGuardOverlayService.kt",
        )
        safeDrawingOverlays.forEach { fileName ->
            val src = serviceSource(fileName)
            assertTrue(
                "$fileName should apply WindowInsets.safeDrawing",
                src.contains("windowInsetsPadding(WindowInsets.safeDrawing)"),
            )
            assertTrue(
                "$fileName should allow vertical scrolling for small screens and large fonts",
                src.contains("verticalScroll("),
            )
        }

        val requestSrc = serviceSource("UsageGuardRequestOverlayService.kt")
        assertTrue(requestSrc.contains("windowInsetsPadding(WindowInsets.statusBars)"))
        assertTrue(requestSrc.contains("windowInsetsPadding(WindowInsets.displayCutout)"))
        assertTrue(requestSrc.contains(".navigationBarsPadding()"))
    }

    @Test
    fun timeoutOverlayProtectsReasonWithFlagSecureAndPersistsOnAppScope() {
        val src = serviceSource("UsageGuardTimeoutOverlayService.kt")

        assertTrue(src.contains("WindowManager.LayoutParams.FLAG_SECURE"))
        assertTrue(src.contains("UsageGuardEngine.markRecordHomeButton(recordId)"))
        assertFalse(src.contains("withContext(Dispatchers.Main)"))
        assertTrue(src.contains("goHomeHandled.compareAndSet(false, true)"))
    }

    @Test
    fun countdownOverlayPreservesDraggedPositionAcrossControlDialog() {
        val src = serviceSource("UsageGuardCountdownOverlayService.kt")

        assertTrue(src.contains("private var savedPillPosition:"))
        assertTrue(src.contains("restorePillLayoutParams(params)"))
        assertTrue(src.contains("windowInsetsPadding(WindowInsets.safeDrawing)"))
        assertTrue(src.contains("R.string.i18n_overlay_reason_for_this_request"))
    }

    @Test
    fun interceptOverlayUsesSafeExitHandlerAndPauseOnInteract() {
        val interceptSrc = serviceSource("InterceptOverlayService.kt")
        val blockerSrc = serviceSource("AppBlockerOverlayService.kt")

        assertTrue(interceptSrc.contains("AppBlockerExit("))
        assertTrue(interceptSrc.contains("autoExitPaused = true"))
        assertTrue(blockerSrc.contains("autoExitPaused = true"))
    }

    @Test
    fun focusOverlayUsesLifecycleScopeInsteadOfLeakedHandlerAndProvidesHomeExit() {
        val src = serviceSource("FocusOverlayService.kt")

        assertFalse(src.contains("Handler(Looper.getMainLooper())"))
        assertTrue(src.contains("AppBlockerExit("))
        assertTrue(src.contains("R.string.i18n_overlay_go_home"))
    }

    @Test
    fun requestOverlayGuardsDuplicateCancelAndCanonicalizesTags() {
        val src = serviceSource("UsageGuardRequestOverlayService.kt")

        assertTrue(src.contains("cancelHandled.compareAndSet(false, true)"))
        assertTrue(src.contains("OverlayDesignPolicy.resolveCanonicalTagName"))
        assertTrue(src.contains("OverlayDesignPolicy.sanitizeCustomMinutesInput"))
    }

    private fun serviceSource(fileName: String): String {
        val relativePath = "app/src/main/kotlin/io/github/wskeei/swipegap/service/$fileName"
        var directory = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate.readText()
            directory = directory.parentFile ?: return File(relativePath).readText()
        }
        return File(relativePath).readText()
    }
}
