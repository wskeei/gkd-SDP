package io.github.wskeei.swipegap.ui.style

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Apple Liquid Glass HIG shape architecture:
 * - Capsules (corner radius = height / 2) for floating navigation bars, controls, and pills
 * - Concentric shapes (innerRadius = max(outerRadius - inset, minRadius)) for nested surfaces
 * - Fixed shapes for consistent structural containers
 */
object LiquidGlassGeometry {
    const val MinConcentricRadiusDp = 8f

    fun concentricRadiusDp(
        outerRadiusDp: Float,
        insetPaddingDp: Float,
        minRadiusDp: Float = MinConcentricRadiusDp,
    ): Float {
        require(outerRadiusDp >= 0f) { "outerRadiusDp must be non-negative" }
        require(insetPaddingDp >= 0f) { "insetPaddingDp must be non-negative" }
        require(minRadiusDp >= 0f) { "minRadiusDp must be non-negative" }
        return (outerRadiusDp - insetPaddingDp).coerceAtLeast(minRadiusDp)
    }

    fun capsuleRadiusDp(heightDp: Float): Float {
        require(heightDp >= 0f) { "heightDp must be non-negative" }
        return heightDp * 0.5f
    }

    fun concentricDp(
        outerRadius: Dp,
        insetPadding: Dp,
        minRadius: Dp = MinConcentricRadiusDp.dp,
    ): Dp = concentricRadiusDp(
        outerRadiusDp = outerRadius.value,
        insetPaddingDp = insetPadding.value,
        minRadiusDp = minRadius.value,
    ).dp

    fun concentricShape(
        outerRadius: Dp,
        insetPadding: Dp,
        minRadius: Dp = MinConcentricRadiusDp.dp,
    ): RoundedCornerShape = RoundedCornerShape(
        concentricDp(
            outerRadius = outerRadius,
            insetPadding = insetPadding,
            minRadius = minRadius,
        )
    )
}

object LiquidGlassShapes {
    val Capsule = CircleShape

    val CardRadius = 24.dp
    val TileRadius = 20.dp
    val DialogRadius = 28.dp
    val SheetRadius = 32.dp
    val MenuRadius = 20.dp
    val ControlRadius = 14.dp
    val SmallControlRadius = 10.dp

    val Card = RoundedCornerShape(CardRadius)
    val Tile = RoundedCornerShape(TileRadius)
    val Dialog = RoundedCornerShape(DialogRadius)
    val SheetTop = RoundedCornerShape(topStart = SheetRadius, topEnd = SheetRadius)
    val Menu = RoundedCornerShape(MenuRadius)
    val Control = RoundedCornerShape(ControlRadius)
    val SmallControl = RoundedCornerShape(SmallControlRadius)

    val MaterialShapes = Shapes(
        extraSmall = RoundedCornerShape(SmallControlRadius),
        small = RoundedCornerShape(ControlRadius),
        medium = RoundedCornerShape(TileRadius),
        large = RoundedCornerShape(CardRadius),
        extraLarge = RoundedCornerShape(DialogRadius),
    )
}
