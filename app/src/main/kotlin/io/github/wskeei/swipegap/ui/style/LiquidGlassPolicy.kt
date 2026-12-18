package io.github.wskeei.swipegap.ui.style

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure domain policy encoding Apple's official Liquid Glass HIG rules:
 * 1. Functional layer separation (Liquid Glass for navigation/controls, not content cells)
 * 2. No glass-on-glass stacking (nested controls inside glass downgrade to tonal fills)
 * 3. Accessibility compliance (Reduce Transparency, Reduce Motion, >= 4.5:1 WCAG AA contrast)
 */
object LiquidGlassPolicy {

    const val MinAccessibleTextContrast = 4.5
    const val PressedGelScale = 0.965f
    const val RestScale = 1f

    enum class GlassVariant {
        /** Primary floating navigation bars, tab bars, sheets, and alerts. */
        Regular,

        /** High-clarity floating chrome over dense or colorful backdrops. */
        Clear,

        /** Semantic accent glass for primary actions such as active pills or FABs. */
        Tinted,
    }

    enum class OpticalSurfaceRole {
        TabBar,
        TopBarChrome,
        ScrollEdge,
        ModalSurface,
    }

    enum class OpticalBlurTier {
        /** Android 13+ (API 33+): offscreen backdrop + hardware blur + AGSL vibrancy/refraction. */
        AgslRefractionBackdrop,

        /** Android 12/12L (API 31-32): offscreen backdrop + RenderEffect blur + saturation matrix. */
        RenderEffectBackdrop,

        /** Android 8-11 (API 26-30) or power-save / no backdrop source: layered analytical glass. */
        StaticLayeredGlass,

        /** Reduce Transparency enabled: opaque high-contrast accessible surface. */
        OpaqueAccessible,
    }

    data class OpticalPreset(
        val blurRadiusDp: Float,
        val saturationBoost: Float,
        val refractionBandDp: Float,
        val dispersionPx: Float,
        val backdropTintAlpha: Float,
        val downsampleScale: Float,
    )

    sealed interface EffectiveGlassMode {
        data class LiquidGlass(val variant: GlassVariant) : EffectiveGlassMode
        data object NestedOnGlass : EffectiveGlassMode
        data object OpaqueAccessible : EffectiveGlassMode
    }

    data class AccessibilityState(
        val reduceTransparency: Boolean = false,
        val reduceMotion: Boolean = false,
        val powerSaveMode: Boolean = false,
    )

    fun resolveEffectiveGlassMode(
        requested: GlassVariant,
        isInsideGlassContainer: Boolean,
        reduceTransparency: Boolean,
    ): EffectiveGlassMode = when {
        reduceTransparency -> EffectiveGlassMode.OpaqueAccessible
        isInsideGlassContainer -> EffectiveGlassMode.NestedOnGlass
        else -> EffectiveGlassMode.LiquidGlass(requested)
    }

    fun resolveOpticalBlurTier(
        sdkInt: Int,
        reduceTransparency: Boolean,
        powerSaveMode: Boolean,
        isInsideGlassContainer: Boolean,
        hasBackdropSource: Boolean,
    ): OpticalBlurTier = when {
        reduceTransparency -> OpticalBlurTier.OpaqueAccessible
        isInsideGlassContainer || powerSaveMode || !hasBackdropSource -> OpticalBlurTier.StaticLayeredGlass
        sdkInt >= 33 -> OpticalBlurTier.AgslRefractionBackdrop
        sdkInt >= 31 -> OpticalBlurTier.RenderEffectBackdrop
        else -> OpticalBlurTier.StaticLayeredGlass
    }

    fun resolveOpticalPreset(
        role: OpticalSurfaceRole,
        isDark: Boolean,
    ): OpticalPreset = when (role) {
        OpticalSurfaceRole.TabBar -> OpticalPreset(
            blurRadiusDp = 22f,
            saturationBoost = if (isDark) 1.50f else 1.65f,
            refractionBandDp = 10f,
            dispersionPx = 1.15f,
            backdropTintAlpha = if (isDark) 0.54f else 0.62f,
            downsampleScale = 0.4f,
        )

        OpticalSurfaceRole.TopBarChrome -> OpticalPreset(
            blurRadiusDp = 18f,
            saturationBoost = if (isDark) 1.45f else 1.55f,
            refractionBandDp = 8f,
            dispersionPx = 0.95f,
            backdropTintAlpha = if (isDark) 0.52f else 0.60f,
            downsampleScale = 0.375f,
        )

        OpticalSurfaceRole.ScrollEdge -> OpticalPreset(
            blurRadiusDp = 18f,
            saturationBoost = if (isDark) 1.18f else 1.22f,
            refractionBandDp = 0f,
            dispersionPx = 0f,
            backdropTintAlpha = if (isDark) 0.42f else 0.48f,
            // 18dp Gaussian suppresses high frequencies; keep content/labels at native resolution.
            downsampleScale = 0.375f,
        )

        OpticalSurfaceRole.ModalSurface -> OpticalPreset(
            blurRadiusDp = 26f,
            saturationBoost = if (isDark) 1.35f else 1.45f,
            refractionBandDp = 6f,
            dispersionPx = 0.8f,
            backdropTintAlpha = if (isDark) 0.72f else 0.78f,
            downsampleScale = 0.45f,
        )
    }

    /**
     * Dynamically adapts glass veil opacity based on local backdrop luminance so foreground
     * ink maintains >= 4.5:1 WCAG contrast even when bright charts or dark cards scroll behind it.
     */
    fun resolveAdaptiveTintAlpha(
        baseAlpha: Float,
        backdropLuminance: Float,
        isDark: Boolean,
    ): Float {
        val clampedLum = backdropLuminance.coerceIn(0f, 1f)
        val boost = if (isDark) {
            // Bright backdrop behind dark glass -> raise veil opacity to preserve light ink contrast
            clampedLum * 0.24f
        } else {
            // Dark backdrop behind light glass -> raise veil opacity to preserve dark ink contrast
            (1f - clampedLum) * 0.22f
        }
        return (baseAlpha + boost).coerceIn(0.35f, 0.92f)
    }

    /**
     * Resolves Android 12+ cross-window blur-behind radius for OverlayServices.
     * Always returns 0 when unsupported, disabled by OEM, in Reduce Transparency, or in Power Save.
     */
    fun resolveWindowBlurBehindRadiusPx(
        density: Float,
        isCrossWindowBlurEnabled: Boolean,
        reduceTransparency: Boolean,
        powerSaveMode: Boolean,
        sdkInt: Int,
    ): Int {
        if (sdkInt < 31 || !isCrossWindowBlurEnabled || reduceTransparency || powerSaveMode) {
            return 0
        }
        val scaled = (16f * density).toInt()
        return scaled.coerceIn(24, 48)
    }

    fun shouldEnableTiltHighlight(
        reduceMotion: Boolean,
        reduceTransparency: Boolean,
        powerSaveMode: Boolean,
    ): Boolean = !reduceMotion && !reduceTransparency && !powerSaveMode

    fun resolveReduceMotion(
        userReduceMotion: Boolean,
        systemAnimatorDurationScale: Float,
    ): Boolean = userReduceMotion || systemAnimatorDurationScale <= 0f

    fun pressScaleTarget(
        pressed: Boolean,
        reduceMotion: Boolean,
    ): Float = if (pressed && !reduceMotion) PressedGelScale else RestScale

    /**
     * Computes WCAG 2.1 contrast ratio between two opaque ARGB colors.
     * Used to verify Apple HIG >= 4.5:1 readability across light and dark glass surfaces.
     */
    fun contrastRatio(foregroundArgb: Int, backgroundArgb: Int): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Composites a translucent foreground ARGB color over an opaque background ARGB color.
     */
    fun compositeOver(foregroundArgb: Int, backgroundArgb: Int): Int {
        val alpha = ((foregroundArgb ushr 24) and 0xFF) / 255.0
        val invAlpha = 1.0 - alpha
        val fr = (foregroundArgb ushr 16) and 0xFF
        val fg = (foregroundArgb ushr 8) and 0xFF
        val fb = foregroundArgb and 0xFF
        val br = (backgroundArgb ushr 16) and 0xFF
        val bg = (backgroundArgb ushr 8) and 0xFF
        val bb = backgroundArgb and 0xFF
        val r = (fr * alpha + br * invAlpha).toInt().coerceIn(0, 255)
        val g = (fg * alpha + bg * invAlpha).toInt().coerceIn(0, 255)
        val b = (fb * alpha + bb * invAlpha).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun relativeLuminance(argb: Int): Double {
        val r = linearizeChannel((argb ushr 16) and 0xFF)
        val g = linearizeChannel((argb ushr 8) and 0xFF)
        val b = linearizeChannel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(channel: Int): Double {
        val normalized = channel / 255.0
        return if (normalized <= 0.04045) {
            normalized / 12.92
        } else {
            ((normalized + 0.055) / 1.055).pow(2.4)
        }
    }
}
