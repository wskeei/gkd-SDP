package io.github.wskeei.swipegap.service

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardRequestLayoutContractTest {
    @Test
    fun requestFormKeepsElapsedInsightAboveTagsAndRatioInsideDurationSection() {
        val source = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/service/UsageGuardRequestOverlayService.kt",
        ).readText()
        val form = source.substringAfter("private fun UsageGuardRequestContent(")

        val elapsed = form.indexOf("SelfControlElapsedCard(")
        val tags = form.indexOf("Text(app.getString(R.string.i18n_overlay_choose_tags)")
        val reason = form.indexOf("label = { Text(app.getString(R.string.i18n_overlay_request_reason)) }")
        val duration = form.indexOf("Text(app.getString(R.string.i18n_overlay_requested_time)")
        val ratio = form.indexOf("UsageDurationRatioFeedback(")
        val submit = form.indexOf("Text(app.getString(R.string.i18n_overlay_start_using_app))")
        val cancel = form.indexOf("Text(app.getString(R.string.i18n_overlay_cancel))")

        assertTrue(elapsed >= 0)
        assertTrue(elapsed < tags)
        assertTrue(tags < reason)
        assertTrue(reason < duration)
        assertTrue(duration < ratio)
        assertTrue(ratio < submit)
        assertTrue(submit < cancel)
        assertFalse(form.contains("UsageRequestRhythmSummary"))
    }

    @Test
    fun requestFormConsumesImeInsetsAndRelocatesEveryInputField() {
        val source = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/service/UsageGuardRequestOverlayService.kt",
        ).readText()
        val form = source.substringAfter("private fun UsageGuardRequestContent(")
        val windowParams = source
            .substringAfter("val params = WindowManager.LayoutParams(")
            .substringBefore("runCatching { windowManager.addView")

        val imePadding = form.indexOf(".imePadding()")
        val verticalScroll = form.indexOf(".verticalScroll(formScrollState)")
        assertTrue(imePadding >= 0)
        assertTrue(imePadding < verticalScroll)

        assertTrue(form.contains("val newTagInputModifier = rememberImeAwareBringIntoViewModifier()"))
        assertTrue(form.contains("val reasonInputModifier = rememberImeAwareBringIntoViewModifier()"))
        assertTrue(form.contains("val customDurationInputModifier = rememberImeAwareBringIntoViewModifier()"))
        assertTrue(form.contains(".then(newTagInputModifier)"))
        assertTrue(form.contains(".then(reasonInputModifier)"))
        assertTrue(form.contains(".then(customDurationInputModifier)"))

        assertTrue(source.contains("val imeVisible = WindowInsets.isImeVisible"))
        assertTrue(source.contains("LaunchedEffect(isFocused, imeVisible)"))
        assertTrue(source.contains("requester.bringIntoView()"))

        assertTrue(windowParams.contains("USAGE_GUARD_REQUEST_OVERLAY_FLAGS"))
        assertTrue(
            windowParams.contains(
                "softInputMode = USAGE_GUARD_REQUEST_OVERLAY_SOFT_INPUT_MODE",
            ),
        )
        assertFalse(windowParams.contains("FLAG_LAYOUT_NO_LIMITS"))
    }

    private fun sourceFile(relativePath: String): File {
        var directory = File(System.getProperty("user.dir"))
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }
}
