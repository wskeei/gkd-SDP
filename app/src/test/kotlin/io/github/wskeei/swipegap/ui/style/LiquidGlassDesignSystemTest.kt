package io.github.wskeei.swipegap.ui.style

import androidx.compose.ui.graphics.toArgb
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassDesignSystemTest {

    @Test
    fun concentricRadiusMatchesOuterMinusInsetAndClampsToMinimum() {
        assertEquals(16f, LiquidGlassGeometry.concentricRadiusDp(outerRadiusDp = 24f, insetPaddingDp = 8f), 0.001f)
        assertEquals(26f, LiquidGlassGeometry.concentricRadiusDp(outerRadiusDp = 31f, insetPaddingDp = 5f), 0.001f)
        assertEquals(
            LiquidGlassGeometry.MinConcentricRadiusDp,
            LiquidGlassGeometry.concentricRadiusDp(outerRadiusDp = 12f, insetPaddingDp = 16f),
            0.001f,
        )
        assertEquals(31f, LiquidGlassGeometry.capsuleRadiusDp(heightDp = 62f), 0.001f)
    }

    @Test
    fun noGlassOnGlassRuleDowngradesNestedControls() {
        val topLevel = LiquidGlassPolicy.resolveEffectiveGlassMode(
            requested = LiquidGlassPolicy.GlassVariant.Regular,
            isInsideGlassContainer = false,
            reduceTransparency = false,
        )
        assertEquals(
            LiquidGlassPolicy.EffectiveGlassMode.LiquidGlass(LiquidGlassPolicy.GlassVariant.Regular),
            topLevel,
        )

        val nested = LiquidGlassPolicy.resolveEffectiveGlassMode(
            requested = LiquidGlassPolicy.GlassVariant.Tinted,
            isInsideGlassContainer = true,
            reduceTransparency = false,
        )
        assertEquals(LiquidGlassPolicy.EffectiveGlassMode.NestedOnGlass, nested)
    }

    @Test
    fun reduceTransparencyOverridesGlassToOpaqueAccessible() {
        val regular = LiquidGlassPolicy.resolveEffectiveGlassMode(
            requested = LiquidGlassPolicy.GlassVariant.Regular,
            isInsideGlassContainer = false,
            reduceTransparency = true,
        )
        val nested = LiquidGlassPolicy.resolveEffectiveGlassMode(
            requested = LiquidGlassPolicy.GlassVariant.Clear,
            isInsideGlassContainer = true,
            reduceTransparency = true,
        )
        assertEquals(LiquidGlassPolicy.EffectiveGlassMode.OpaqueAccessible, regular)
        assertEquals(LiquidGlassPolicy.EffectiveGlassMode.OpaqueAccessible, nested)
    }

    @Test
    fun reduceMotionRespectsUserAndSystemAnimatorScale() {
        assertFalse(LiquidGlassPolicy.resolveReduceMotion(userReduceMotion = false, systemAnimatorDurationScale = 1f))
        assertTrue(LiquidGlassPolicy.resolveReduceMotion(userReduceMotion = true, systemAnimatorDurationScale = 1f))
        assertTrue(LiquidGlassPolicy.resolveReduceMotion(userReduceMotion = false, systemAnimatorDurationScale = 0f))

        assertEquals(
            LiquidGlassPolicy.PressedGelScale,
            LiquidGlassPolicy.pressScaleTarget(pressed = true, reduceMotion = false),
            0.0001f,
        )
        assertEquals(
            LiquidGlassPolicy.RestScale,
            LiquidGlassPolicy.pressScaleTarget(pressed = true, reduceMotion = true),
            0.0001f,
        )
    }

    @Test
    fun lightAndDarkTextContrastMeetsAppleHigMinimum() {
        // Light content layer
        val lightPrimaryOnCard = LiquidGlassPolicy.contrastRatio(
            LiquidGlassColors.LightLabelPrimary.toArgb(),
            LiquidGlassColors.LightCard.toArgb(),
        )
        val lightSecondaryOnCard = LiquidGlassPolicy.contrastRatio(
            LiquidGlassColors.LightLabelSecondary.toArgb(),
            LiquidGlassColors.LightCard.toArgb(),
        )
        val lightSecondaryOnCanvas = LiquidGlassPolicy.contrastRatio(
            LiquidGlassColors.LightLabelSecondary.toArgb(),
            LiquidGlassColors.LightCanvas.toArgb(),
        )
        assertTrue("Light primary on card ($lightPrimaryOnCard) < 4.5", lightPrimaryOnCard >= LiquidGlassPolicy.MinAccessibleTextContrast)
        assertTrue("Light secondary on card ($lightSecondaryOnCard) < 4.5", lightSecondaryOnCard >= LiquidGlassPolicy.MinAccessibleTextContrast)
        assertTrue("Light secondary on canvas ($lightSecondaryOnCanvas) < 4.5", lightSecondaryOnCanvas >= LiquidGlassPolicy.MinAccessibleTextContrast)

        // Light regular glass composited over light canvas
        val lightGlassComposite = LiquidGlassPolicy.compositeOver(
            LightLiquidGlassPalette.regularTopFill.toArgb(),
            LiquidGlassColors.LightCanvas.toArgb(),
        )
        val lightInkOnGlass = LiquidGlassPolicy.contrastRatio(
            LiquidGlassColors.LightLabelPrimary.toArgb(),
            lightGlassComposite,
        )
        assertTrue("Light ink on glass ($lightInkOnGlass) < 4.5", lightInkOnGlass >= LiquidGlassPolicy.MinAccessibleTextContrast)

        // Dark content layer
        val darkPrimaryOnCard = LiquidGlassPolicy.contrastRatio(
            LiquidGlassColors.DarkLabelPrimary.toArgb(),
            LiquidGlassColors.DarkCard.toArgb(),
        )
        val darkSecondaryOnCard = LiquidGlassPolicy.contrastRatio(
            LiquidGlassColors.DarkLabelSecondary.toArgb(),
            LiquidGlassColors.DarkCard.toArgb(),
        )
        assertTrue("Dark primary on card ($darkPrimaryOnCard) < 4.5", darkPrimaryOnCard >= LiquidGlassPolicy.MinAccessibleTextContrast)
        assertTrue("Dark secondary on card ($darkSecondaryOnCard) < 4.5", darkSecondaryOnCard >= LiquidGlassPolicy.MinAccessibleTextContrast)

        // Dark regular glass composited over dark canvas
        val darkGlassComposite = LiquidGlassPolicy.compositeOver(
            DarkLiquidGlassPalette.regularTopFill.toArgb(),
            LiquidGlassColors.DarkCanvas.toArgb(),
        )
        val darkInkOnGlass = LiquidGlassPolicy.contrastRatio(
            LiquidGlassColors.DarkLabelPrimary.toArgb(),
            darkGlassComposite,
        )
        assertTrue("Dark ink on glass ($darkInkOnGlass) < 4.5", darkInkOnGlass >= LiquidGlassPolicy.MinAccessibleTextContrast)
    }

    @Test
    fun dynamicColorHarmonizationPreservesNeutralGlassSurfaces() {
        val harmonized = LiquidGlassColors.harmonizeDynamicColorScheme(
            base = LiquidGlassColors.LightColorScheme,
            dynamic = LiquidGlassColors.DarkColorScheme,
        )
        // Adopts dynamic primary accent
        assertEquals(LiquidGlassColors.DarkColorScheme.primary, harmonized.primary)
        // Preserves Apple Liquid Glass neutral canvas & elevated card surface
        assertEquals(LiquidGlassColors.LightCanvas, harmonized.background)
        assertEquals(LiquidGlassColors.LightCard, harmonized.surfaceContainer)
        assertEquals(LiquidGlassColors.LightLabelPrimary, harmonized.onSurface)
    }

    @Test
    fun opticalBlurTierDegradesCleanlyAcrossSdkPowerAndAccessibility() {
        assertEquals(
            LiquidGlassPolicy.OpticalBlurTier.AgslRefractionBackdrop,
            LiquidGlassPolicy.resolveOpticalBlurTier(
                sdkInt = 35,
                reduceTransparency = false,
                powerSaveMode = false,
                isInsideGlassContainer = false,
                hasBackdropSource = true,
            ),
        )
        assertEquals(
            LiquidGlassPolicy.OpticalBlurTier.RenderEffectBackdrop,
            LiquidGlassPolicy.resolveOpticalBlurTier(
                sdkInt = 31,
                reduceTransparency = false,
                powerSaveMode = false,
                isInsideGlassContainer = false,
                hasBackdropSource = true,
            ),
        )
        assertEquals(
            LiquidGlassPolicy.OpticalBlurTier.StaticLayeredGlass,
            LiquidGlassPolicy.resolveOpticalBlurTier(
                sdkInt = 30,
                reduceTransparency = false,
                powerSaveMode = false,
                isInsideGlassContainer = false,
                hasBackdropSource = true,
            ),
        )
        assertEquals(
            LiquidGlassPolicy.OpticalBlurTier.StaticLayeredGlass,
            LiquidGlassPolicy.resolveOpticalBlurTier(
                sdkInt = 35,
                reduceTransparency = false,
                powerSaveMode = true,
                isInsideGlassContainer = false,
                hasBackdropSource = true,
            ),
        )
        assertEquals(
            LiquidGlassPolicy.OpticalBlurTier.OpaqueAccessible,
            LiquidGlassPolicy.resolveOpticalBlurTier(
                sdkInt = 35,
                reduceTransparency = true,
                powerSaveMode = false,
                isInsideGlassContainer = false,
                hasBackdropSource = true,
            ),
        )
    }

    @Test
    fun opticalPresetsAndAdaptiveLuminosityFollowAppleHigStandards() {
        val tabLight = LiquidGlassPolicy.resolveOpticalPreset(
            role = LiquidGlassPolicy.OpticalSurfaceRole.TabBar,
            isDark = false,
        )
        val tabDark = LiquidGlassPolicy.resolveOpticalPreset(
            role = LiquidGlassPolicy.OpticalSurfaceRole.TabBar,
            isDark = true,
        )
        assertTrue(tabLight.blurRadiusDp in 20f..24f)
        assertTrue(tabLight.saturationBoost in 1.45f..1.75f)
        assertTrue(tabDark.saturationBoost in 1.35f..1.60f)
        assertTrue(tabLight.dispersionPx <= 1.5f)
        assertTrue(tabLight.downsampleScale <= 0.5f)

        // Dark backdrop behind light glass raises veil opacity to preserve text contrast
        val lightOnDarkBg = LiquidGlassPolicy.resolveAdaptiveTintAlpha(
            baseAlpha = 0.60f,
            backdropLuminance = 0.05f,
            isDark = false,
        )
        val lightOnBrightBg = LiquidGlassPolicy.resolveAdaptiveTintAlpha(
            baseAlpha = 0.60f,
            backdropLuminance = 0.95f,
            isDark = false,
        )
        assertTrue(lightOnDarkBg > lightOnBrightBg)

        // Bright backdrop behind dark glass raises veil opacity to preserve light ink contrast
        val darkOnBrightBg = LiquidGlassPolicy.resolveAdaptiveTintAlpha(
            baseAlpha = 0.54f,
            backdropLuminance = 0.95f,
            isDark = true,
        )
        val darkOnDarkBg = LiquidGlassPolicy.resolveAdaptiveTintAlpha(
            baseAlpha = 0.54f,
            backdropLuminance = 0.05f,
            isDark = true,
        )
        assertTrue(darkOnBrightBg > darkOnDarkBg)
    }

    @Test
    fun crossWindowBlurAndTiltHighlightRespectPlatformAndAccessibilityGuards() {
        assertEquals(
            0,
            LiquidGlassPolicy.resolveWindowBlurBehindRadiusPx(
                density = 3f,
                isCrossWindowBlurEnabled = false,
                reduceTransparency = false,
                powerSaveMode = false,
                sdkInt = 35,
            ),
        )
        assertEquals(
            0,
            LiquidGlassPolicy.resolveWindowBlurBehindRadiusPx(
                density = 3f,
                isCrossWindowBlurEnabled = true,
                reduceTransparency = true,
                powerSaveMode = false,
                sdkInt = 35,
            ),
        )
        assertEquals(
            0,
            LiquidGlassPolicy.resolveWindowBlurBehindRadiusPx(
                density = 3f,
                isCrossWindowBlurEnabled = true,
                reduceTransparency = false,
                powerSaveMode = false,
                sdkInt = 30,
            ),
        )
        val enabledPx = LiquidGlassPolicy.resolveWindowBlurBehindRadiusPx(
            density = 3f,
            isCrossWindowBlurEnabled = true,
            reduceTransparency = false,
            powerSaveMode = false,
            sdkInt = 35,
        )
        assertTrue("Expected clamped 24..48px, got $enabledPx", enabledPx in 24..48)

        assertTrue(
            LiquidGlassPolicy.shouldEnableTiltHighlight(
                reduceMotion = false,
                reduceTransparency = false,
                powerSaveMode = false,
            ),
        )
        assertFalse(
            LiquidGlassPolicy.shouldEnableTiltHighlight(
                reduceMotion = true,
                reduceTransparency = false,
                powerSaveMode = false,
            ),
        )
        assertFalse(
            LiquidGlassPolicy.shouldEnableTiltHighlight(
                reduceMotion = false,
                reduceTransparency = false,
                powerSaveMode = true,
            ),
        )
    }

    @Test
    fun motionScrollMinimizationAndScrubPoliciesBehavePredictably() {
        // Scrolls down past threshold -> minimizes
        assertTrue(
            LiquidGlassMotion.resolveTabBarMinimized(
                currentMinimized = false,
                accumulatedScrollY = -50f,
                minimizeThresholdPx = 42f,
                expandThresholdPx = 18f,
                reduceMotion = false,
            ),
        )
        // Reduce Motion disables tab bar minimization
        assertFalse(
            LiquidGlassMotion.resolveTabBarMinimized(
                currentMinimized = false,
                accumulatedScrollY = -100f,
                minimizeThresholdPx = 42f,
                expandThresholdPx = 18f,
                reduceMotion = true,
            ),
        )
        // Scrolls up past expand threshold -> restores
        assertFalse(
            LiquidGlassMotion.resolveTabBarMinimized(
                currentMinimized = true,
                accumulatedScrollY = 24f,
                minimizeThresholdPx = 42f,
                expandThresholdPx = 18f,
                reduceMotion = false,
            ),
        )

        // Scrubbing maps coordinates to valid clamped indices
        assertEquals(0, LiquidGlassMotion.resolveScrubIndex(pointerX = -10f, trackWidthPx = 500f, itemCount = 5))
        assertEquals(2, LiquidGlassMotion.resolveScrubIndex(pointerX = 250f, trackWidthPx = 500f, itemCount = 5))
        assertEquals(4, LiquidGlassMotion.resolveScrubIndex(pointerX = 999f, trackWidthPx = 500f, itemCount = 5))

        // Gel stretch activates during drag and flattens under Reduce Motion
        val (sx, sy) = LiquidGlassMotion.resolveGelStretchScale(dragDeltaPx = 28f, isDragging = true, reduceMotion = false)
        assertTrue(sx > 1.05f && sy < 1.0f)
        assertEquals(1f to 1f, LiquidGlassMotion.resolveGelStretchScale(dragDeltaPx = 28f, isDragging = true, reduceMotion = true))

        // Switch drag resolves by velocity or midpoint progress
        assertTrue(LiquidGlassMotion.resolveSwitchDragChecked(progress = 0.2f, velocityX = 400f, currentChecked = false))
        assertFalse(LiquidGlassMotion.resolveSwitchDragChecked(progress = 0.8f, velocityX = -400f, currentChecked = true))
        assertTrue(LiquidGlassMotion.resolveSwitchDragChecked(progress = 0.6f, velocityX = 0f, currentChecked = false))
        assertFalse(LiquidGlassMotion.resolveSwitchDragChecked(progress = 0.4f, velocityX = 0f, currentChecked = true))
    }

    @Test
    fun layoutPolicyHandlesLargeTitleCollapseAndAdaptiveMaxWidths() {
        assertEquals(
            0f,
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = 0f,
                collapseRangePx = 100f,
                reduceMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            0.5f,
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = 50f,
                collapseRangePx = 100f,
                reduceMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = 240f,
                collapseRangePx = 100f,
                reduceMotion = false,
            ),
            0.001f,
        )
        // Reduce Motion snaps cleanly at the midpoint
        assertEquals(
            0f,
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = 30f,
                collapseRangePx = 100f,
                reduceMotion = true,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = 60f,
                collapseRangePx = 100f,
                reduceMotion = true,
            ),
            0.001f,
        )

        // Adaptive max width caps landscape & tablet chrome
        assertEquals(
            LiquidGlassLayoutPolicy.MaxFloatingTabBarWidthDp,
            LiquidGlassLayoutPolicy.clampWidthDp(
                availableWidthDp = 960f,
                maxWidthDp = LiquidGlassLayoutPolicy.MaxFloatingTabBarWidthDp,
            ),
            0.001f,
        )
        assertEquals(
            360f,
            LiquidGlassLayoutPolicy.clampWidthDp(
                availableWidthDp = 360f,
                maxWidthDp = LiquidGlassLayoutPolicy.MaxReadableContentWidthDp,
            ),
            0.001f,
        )
    }
}
