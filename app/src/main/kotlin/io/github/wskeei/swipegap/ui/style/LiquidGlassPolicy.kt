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

    sealed interface EffectiveGlassMode {
        data class LiquidGlass(val variant: GlassVariant) : EffectiveGlassMode
        data object NestedOnGlass : EffectiveGlassMode
        data object OpaqueAccessible : EffectiveGlassMode
    }

    data class AccessibilityState(
        val reduceTransparency: Boolean = false,
        val reduceMotion: Boolean = false,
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
