package io.github.wskeei.swipegap.service

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalInsideLiquidGlass
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.function.Consumer

/**
 * Runtime-safe Android 12+ cross-window blur controller for system OverlayServices.
 *
 * Guarantees:
 * - Strictly additive to `WindowManager.LayoutParams.flags`: NEVER clears or alters `FLAG_SECURE`,
 *   focusability, IME resize mode, or any existing window contract flag.
 * - Probes `windowManager.isCrossWindowBlurEnabled` + `Reduce Transparency` + `Power Save Mode`.
 * - Listens to OEM/system `CrossWindowBlurEnabledListener` changes and safely updates the window
 *   and Compose scrim fallback state so overlays remain >= 4.5:1 readable even if blur is revoked.
 */
class LiquidGlassOverlayBlurController {
    private val _isWindowBlurActiveFlow = MutableStateFlow(false)
    val isWindowBlurActiveFlow: StateFlow<Boolean> = _isWindowBlurActiveFlow.asStateFlow()

    private var blurListener: Consumer<Boolean>? = null

    fun applyToParams(
        context: Context,
        windowManager: WindowManager,
        params: WindowManager.LayoutParams,
    ): Boolean {
        val radiusPx = if (params.format == android.graphics.PixelFormat.OPAQUE) 0 else computeBlurRadiusPx(context, windowManager)
        applyRadiusToParams(params, radiusPx)
        val active = radiusPx > 0
        _isWindowBlurActiveFlow.value = active
        return active
    }

    fun attachListener(
        context: Context,
        windowManager: WindowManager,
        viewProvider: () -> View?,
        paramsProvider: () -> WindowManager.LayoutParams?,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        detach(windowManager)
        if (paramsProvider()?.format == android.graphics.PixelFormat.OPAQUE) return
        val listener = Consumer<Boolean> { crossWindowBlurEnabled ->
            val radiusPx = computeBlurRadiusPx(
                context = context,
                crossWindowBlurEnabled = crossWindowBlurEnabled,
            )
            _isWindowBlurActiveFlow.value = radiusPx > 0
            val view = viewProvider()
            val params = paramsProvider()
            if (view != null && params != null) {
                applyRadiusToParams(params, radiusPx)
                if (view.isAttachedToWindow) {
                    runCatching { windowManager.updateViewLayout(view, params) }
                }
            }
        }
        blurListener = listener
        runCatching {
            windowManager.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
        }.onFailure {
            blurListener = null
        }
    }

    fun detach(windowManager: WindowManager) {
        val listener = blurListener ?: return
        blurListener = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { windowManager.removeCrossWindowBlurEnabledListener(listener) }
        }
        _isWindowBlurActiveFlow.value = false
    }

    private fun computeBlurRadiusPx(
        context: Context,
        windowManager: WindowManager,
    ): Int {
        val crossWindowEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
        } else {
            false
        }
        return computeBlurRadiusPx(context, crossWindowEnabled)
    }

    private fun computeBlurRadiusPx(
        context: Context,
        crossWindowBlurEnabled: Boolean,
    ): Int {
        val powerSaveMode = runCatching {
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        }.getOrDefault(false)
        return LiquidGlassPolicy.resolveWindowBlurBehindRadiusPx(
            density = context.resources.displayMetrics.density,
            isCrossWindowBlurEnabled = crossWindowBlurEnabled,
            reduceTransparency = storeFlow.value.reduceTransparency,
            powerSaveMode = powerSaveMode,
            sdkInt = Build.VERSION.SDK_INT,
        )
    }

    private fun applyRadiusToParams(
        params: WindowManager.LayoutParams,
        radiusPx: Int,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (radiusPx > 0) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            params.blurBehindRadius = radiusPx
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            params.blurBehindRadius = 0
        }
    }
}

/**
 * Full-screen Liquid Glass overlay backdrop that reveals Android 12+ cross-window blur when active
 * and automatically upgrades to a crisp high-contrast opaque canvas when blur is unavailable or
 * Reduce Transparency is enabled. Adds a restrained top ambient tint glow for optical depth.
 */
@Composable
fun LiquidGlassOverlayBackdrop(
    isWindowBlurActive: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val useTranslucentScrim = isWindowBlurActive && !a11y.reduceTransparency
    val backdropColor = if (useTranslucentScrim) {
        MaterialTheme.colorScheme.background.copy(alpha = if (palette.isDark) 0.62f else 0.70f)
    } else {
        MaterialTheme.colorScheme.background
    }
    val glowAlpha = when {
        a11y.reduceTransparency -> 0f
        palette.isDark -> 0.14f
        else -> 0.08f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropColor)
            .drawWithCache {
                val glow = if (glowAlpha > 0f && size.width > 1f && size.height > 1f) {
                    val radius = maxOf(size.width, size.height) * 0.72f
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = glowAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.16f),
                        radius = radius,
                    )
                } else null
                onDrawBehind { if (glow != null) drawRect(glow) }
            },
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Elevated Apple Liquid Glass modal card for system overlay dialogs and intercept screens.
 * Uses multi-layer optical glass shading (vertical fill gradient, top inner meniscus glow,
 * directional Fresnel rim highlight) and publishes [LocalInsideLiquidGlass] so nested panels
 * automatically stay crisp without double-glass clutter.
 */
@Composable
fun LiquidGlassOverlayCard(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 520.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val shape = LiquidGlassShapes.Dialog

    val bodyBrush = remember(palette, a11y.reduceTransparency) {
        if (a11y.reduceTransparency) {
            Brush.verticalGradient(
                listOf(palette.opaqueAccessibleFill, palette.opaqueAccessibleFill),
            )
        } else {
            Brush.verticalGradient(
                listOf(palette.regularTopFill, palette.regularBottomFill),
            )
        }
    }
    val rimBrush = remember(palette, a11y.reduceTransparency) {
        if (a11y.reduceTransparency) {
            Brush.linearGradient(
                listOf(palette.cardHairlineBorder, palette.cardHairlineBorder),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    palette.specularTopHighlight,
                    palette.specularMidHighlight,
                    palette.specularBottomBounce,
                ),
            )
        }
    }
    val innerGlowAlpha = if (a11y.reduceTransparency) 0f else palette.innerTopGlow.alpha * 0.65f

    Box(
        modifier = modifier
            .widthIn(max = maxWidth)
            .fillMaxWidth()
            .shadow(
                elevation = if (palette.isDark) 24.dp else 18.dp,
                shape = shape,
                clip = true,
                ambientColor = palette.ambientShadow,
                spotColor = palette.ambientShadow,
            )
            .background(bodyBrush)
            .drawWithCache {
                val glow = if (innerGlowAlpha > 0f && size.height > 2f) {
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.innerTopGlow.copy(alpha = innerGlowAlpha),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.24f).coerceAtLeast(1f),
                    )
                } else null
                onDrawBehind { if (glow != null) drawRect(glow) }
            }
            .border(
                border = BorderStroke(
                    width = if (a11y.reduceTransparency) 1.dp else 0.85.dp,
                    brush = rimBrush,
                ),
                shape = shape,
            ),
    ) {
        CompositionLocalProvider(
            LocalInsideLiquidGlass provides true,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}
