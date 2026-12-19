package io.github.wskeei.swipegap.ui.style

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs

/**
 * Unified Apple Liquid Glass spring physics, gesture math, scroll-minimization policy,
 * and tiered haptic feedback system. Every motion spec automatically respects
 * [LiquidGlassPolicy.AccessibilityState.reduceMotion].
 */
object LiquidGlassMotion {

    /** Snappy tactile spring for switches, pill presses, and micro-confirmations. */
    fun <T> snappySpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.72f,
            stiffness = 520f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** Fluid gel-like spring for gliding tab/segmented lenses and capsule morphing. */
    fun <T> fluidSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.78f,
            stiffness = 420f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** Gentle settling spring for dialogs, bottom sheets, card expansions, and bar minimization. */
    fun <T> gentleSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.86f,
            stiffness = 300f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** Critically damped Apple iOS push/pop route transition spring. */
    fun pageTransitionOffsetSpec(
        reduceMotion: Boolean = false,
    ): FiniteAnimationSpec<IntOffset> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.96f,
            stiffness = 390f,
            visibilityThreshold = IntOffset(1, 1),
        )
    }

    fun pageFadeSpec(
        reduceMotion: Boolean = false,
    ): FiniteAnimationSpec<Float> = if (reduceMotion) {
        snap()
    } else {
        tween(durationMillis = 260)
    }

    fun <T> colorTween(
        reduceMotion: Boolean = false,
        durationMillis: Int = 180,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        tween(durationMillis = durationMillis)
    }

    fun floatSpring(
        dampingRatio: Float = Spring.DampingRatioNoBouncy,
        stiffness: Float = Spring.StiffnessMedium,
        reduceMotion: Boolean = false,
    ): SpringSpec<Float> = if (reduceMotion) {
        spring(stiffness = Spring.StiffnessHigh)
    } else {
        spring(dampingRatio = dampingRatio, stiffness = stiffness)
    }

    // ---- Pure Kotlin gesture & scroll-minimization policies (JVM-testable) ----

    /**
     * Resolves whether the floating bottom Tab Bar should minimize on vertical scroll.
     * Negative [accumulatedScrollY] indicates scrolling down through content (finger moving up);
     * positive indicates scrolling back up.
     */
    fun resolveTabBarMinimized(
        currentMinimized: Boolean,
        accumulatedScrollY: Float,
        minimizeThresholdPx: Float,
        expandThresholdPx: Float,
        reduceMotion: Boolean,
    ): Boolean {
        if (reduceMotion) return false
        return when {
            !currentMinimized && accumulatedScrollY <= -minimizeThresholdPx -> true
            currentMinimized && accumulatedScrollY >= expandThresholdPx -> false
            else -> currentMinimized
        }
    }

    /** Maps a horizontal pointer coordinate inside a segmented track or tab bar to an index. */
    fun resolveScrubIndex(
        pointerX: Float,
        trackWidthPx: Float,
        itemCount: Int,
    ): Int {
        if (itemCount <= 1 || trackWidthPx <= 0f) return 0
        val ratio = (pointerX / trackWidthPx).coerceIn(0f, 0.9999f)
        return (ratio * itemCount).toInt().coerceIn(0, itemCount - 1)
    }

    /**
     * Computes subtle Liquid Glass gel stretch (scaleX, scaleY) during active lens scrubbing.
     * Returns (1f, 1f) immediately when [reduceMotion] is true or not dragging.
     */
    fun resolveGelStretchScale(
        dragDeltaPx: Float,
        isDragging: Boolean,
        reduceMotion: Boolean,
    ): Pair<Float, Float> {
        if (!isDragging || reduceMotion) return 1f to 1f
        val speedFactor = (abs(dragDeltaPx) / 28f).coerceIn(0f, 1f)
        val scaleX = 1.03f + speedFactor * 0.05f
        val scaleY = 1.03f - speedFactor * 0.04f
        return scaleX to scaleY
    }

    /** Resolves final boolean state after dragging a capsule switch thumb. */
    fun resolveSwitchDragChecked(
        progress: Float,
        velocityX: Float,
        currentChecked: Boolean,
    ): Boolean = when {
        velocityX > 320f -> true
        velocityX < -320f -> false
        progress >= 0.5f -> true
        progress < 0.5f -> false
        else -> currentChecked
    }
}

/**
 * Tiered Apple-style tactile feedback helper honoring system haptic settings and API levels.
 */
object LiquidGlassHaptics {

    /** Crisp micro-tick when scrubbing across tab or segmented boundaries. */
    fun segmentTick(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    /** Light toggle snap for switches and pill selections. */
    fun toggle(view: View, checked: Boolean) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    /** Subtle confirmation pulse for primary actions or multi-select entry. */
    fun confirm(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    /** Distinct rejection pulse for locked controls or destructive warnings. */
    fun reject(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }
}
