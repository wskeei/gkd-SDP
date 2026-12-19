package io.github.wskeei.swipegap.service

import android.view.WindowManager
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageGuardRequestOverlayWindowContractTest {
    @Test
    fun requestOverlayIsSecureFocusableAndResizableForIme() {
        val requiredFlags = listOf(
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        requiredFlags.forEach { flag ->
            assertEquals(flag, USAGE_GUARD_REQUEST_OVERLAY_FLAGS and flag)
        }

        val forbiddenFlags = listOf(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        )
        forbiddenFlags.forEach { flag ->
            assertEquals(0, USAGE_GUARD_REQUEST_OVERLAY_FLAGS and flag)
        }

        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            USAGE_GUARD_REQUEST_OVERLAY_SOFT_INPUT_MODE,
        )
    }

    @Test
    fun appBlockerKeepsTouchesButLeavesLauncherFocusObservable() {
        val params = java.io.File(
            "src/main/kotlin/io/github/wskeei/swipegap/service/AppBlockerOverlayService.kt",
        ).readText().substringAfter("val params = WindowManager.LayoutParams(")
            .substringBefore("PixelFormat.OPAQUE")
        assertEquals(true, params.contains("FLAG_NOT_FOCUSABLE"))
        assertEquals(true, params.contains("FLAG_SECURE"))
        assertEquals(false, params.contains("FLAG_NOT_TOUCHABLE"))
    }

    @Test
    fun blockingSurfacesCoverTheEdgesAndInsetOnlyTheirContent() {
        val directory = java.io.File("src/main/kotlin/io/github/wskeei/swipegap/service")
        for (kind in listOf("UsageGuardRequest", "UsageGuardTimeout", "AppBlocker")) {
            val code = directory.resolve("${kind}OverlayService.kt").readText()
            assertEquals(kind, true, code.contains("coverDisplayEdges()"))
            assertEquals(kind, true, code.contains("PixelFormat.OPAQUE"))
            if (kind == "UsageGuardRequest") {
                for (edge in listOf("WindowInsets.statusBars", "WindowInsets.displayCutout", ".imePadding()", ".navigationBarsPadding()")) {
                    assertEquals(edge, true, code.contains(edge))
                }
            } else {
                assertEquals(kind, true, code.contains("windowInsetsPadding(WindowInsets.safeDrawing)"))
            }
        }
    }
}
