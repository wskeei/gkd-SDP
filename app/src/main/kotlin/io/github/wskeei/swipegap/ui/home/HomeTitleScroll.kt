package io.github.wskeei.swipegap.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility

/** Observe only the two title layers, not the scaffold or the scrolling content. */
@Composable
internal fun rememberHomeTitleCollapse(offsetPx: (rangePx: Float) -> Float): State<Float> {
    val rangePx = with(LocalDensity.current) { 44.dp.toPx() }
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    return remember(rangePx, reduceMotion, offsetPx) {
        derivedStateOf(structuralEqualityPolicy()) {
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = offsetPx(rangePx),
                collapseRangePx = rangePx,
                reduceMotion = reduceMotion,
            )
        }
    }
}
