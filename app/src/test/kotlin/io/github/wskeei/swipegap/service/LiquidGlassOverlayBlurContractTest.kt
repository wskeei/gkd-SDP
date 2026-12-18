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
        assertTrue(src.contains("shadowElevation = 0.dp"))
    }

    @Test
    fun liquidGlassRuntimeContractsPreventBackdropRecursionAndGestureRegressions() {
        val homePage = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomePage.kt",
        ).readText()
        val scaffold = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/LiquidGlassScaffold.kt",
        ).readText()
        val material = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/style/LiquidGlassMaterial.kt",
        ).readText()
        val theme = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/style/Theme.kt",
        ).readText()
        val perfSwitch = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/PerfSwitch.kt",
        ).readText()
        val segmented = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/LiquidGlassSegmentedControl.kt",
        ).readText()
        val appBarField = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/AppBarTextField.kt",
        ).readText()
        val controls = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/LiquidGlassControls.kt",
        ).readText()

        // No cyclic GraphicsLayer self-recursion inside captured content subtrees
        assertTrue(homePage.contains("LocalLiquidGlassBackdrop provides null"))
        assertTrue(scaffold.contains("LocalLiquidGlassBackdrop provides null"))

        // Tilt sensor unregisters on background pause
        assertTrue(material.contains("Lifecycle.Event.ON_PAUSE"))
        assertTrue(material.contains("Lifecycle.Event.ON_RESUME"))

        // System "Remove animations" setting is observed dynamically
        assertTrue(theme.contains("registerContentObserver"))
        assertTrue(theme.contains("ANIMATOR_DURATION_SCALE"))

        // Gesture stability: no animated/changing state keys breaking active drags
        assertFalse(perfSwitch.contains("pointerInput(checked, maxTravelPx"))
        assertFalse(homePage.contains("remember(selectedIndex) { mutableIntStateOf(selectedIndex) }"))
        assertFalse(segmented.contains("remember(safeIndex) { mutableIntStateOf(safeIndex) }"))
        assertTrue(homePage.contains("override fun onPostScroll("))

        // Search field passes caller modifier (e.g. autoFocus) directly to BasicTextField
        assertTrue(appBarField.contains("modifier = modifier.fillMaxWidth()"))

        // Destructive button uses rejection haptics
        assertTrue(controls.contains("destructiveHaptic = true"))
        assertTrue(controls.contains("LiquidGlassHaptics.reject(view)"))
    }

    @Test
    fun glassConsolidatesLayerWorkWithoutDroppingMasksOrLiveLighting() {
        val material = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/style/LiquidGlassMaterial.kt",
        ).readText()
        val shadow = material.substringAfter("private fun Modifier.clippedGlassShadow(")
            .substringBefore("/**")
        assertTrue(shadow.contains("clip = true"))
        assertTrue(shadow.contains("clip(shape)"))
        val edge = material.substringAfter("fun LiquidGlassScrollEdge(")
        assertTrue(edge.substringBefore(".drawWithCache").split(".graphicsLayer {").size == 2)
        assertTrue(edge.contains("CompositingStrategy.Offscreen"))
        assertTrue(edge.contains("BlendMode.DstIn"))
        val standalone = material.substringAfter("val analyticalBrush =")
            .substringBefore("fun LiquidGlassContainer(")
        val draw = standalone.substringAfter("onDrawBehind {")
        listOf("uSize", "uRadius", "uTopColor", "uBottomColor", "uIsDark").forEach {
            assertTrue(standalone.substringBefore("onDrawBehind {").contains(it))
            assertFalse(draw.contains(it))
        }
        assertTrue(draw.contains("uTilt"))
        assertTrue(draw.contains("uPressBoost"))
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
