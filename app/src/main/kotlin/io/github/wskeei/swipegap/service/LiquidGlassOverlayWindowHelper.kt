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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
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
        val radiusPx = computeBlurRadiusPx(context, windowManager)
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
 * Reduce Transparency is enabled.
 */
@Composable
fun LiquidGlassOverlayBackdrop(
    isWindowBlurActive: Boolean,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val useTranslucentScrim = isWindowBlurActive && !a11y.reduceTransparency
    val backdropColor = if (useTranslucentScrim) {
        MaterialTheme.colorScheme.background.copy(alpha = if (palette.isDark) 0.66f else 0.72f)
    } else {
        MaterialTheme.colorScheme.background
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropColor),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Elevated Apple Liquid Glass modal card for system overlay dialogs and intercept screens.
 */
@Composable
fun LiquidGlassOverlayCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val fill = if (a11y.reduceTransparency) {
        palette.opaqueAccessibleFill
    } else {
        palette.regularTopFill
    }

    Surface(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .clip(LiquidGlassShapes.Dialog)
            .border(
                border = BorderStroke(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.specularTopHighlight,
                            palette.cardHairlineBorder,
                        ),
                    ),
                ),
                shape = LiquidGlassShapes.Dialog,
            ),
        shape = LiquidGlassShapes.Dialog,
        color = fill,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}
