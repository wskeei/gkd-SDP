package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.throttle
import kotlin.math.roundToInt

private val SwitchTrackWidth = 54.dp
private val SwitchTrackHeight = 30.dp
private val SwitchTrackPadding = 3.dp
private val SwitchThumbRestWidth = 28.dp
private val SwitchThumbPressedWidth = 33.dp
private val SwitchThumbHeight = 24.dp

/**
 * Apple iOS 26 Liquid Glass capsule toggle switch:
 * Elongated capsule track with spring-gliding luminous pill thumb that stretches on press,
 * supports direct horizontal drag-to-toggle with live color interpolation and tactile haptics,
 * while strictly preserving PerfSwitch API, throttling, thumbContent, and null-callback passthrough.
 */
@Composable
fun PerfSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    key: Any? = null,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) = androidx.compose.runtime.key(key) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val density = LocalDensity.current
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by actualInteractionSource.collectIsPressedAsState()
    val throttledChange = onCheckedChange?.let { throttle(it) }

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var lastHalfState by remember(checked) { mutableStateOf(checked) }
    var lastVelocityX by remember { mutableFloatStateOf(0f) }

    val activeTrackColor = if (enabled) palette.activeSwitchTrack else palette.activeSwitchTrack.copy(alpha = 0.42f)
    val inactiveTrackColor = if (enabled) palette.inactiveSwitchTrack else palette.inactiveSwitchTrack.copy(alpha = 0.45f)

    val animatedTrackColor by animateColorAsState(
        targetValue = if (checked) activeTrackColor else inactiveTrackColor,
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, durationMillis = 200),
        label = "liquid_switch_track",
    )
    val trackColor = if (isDragging) {
        lerp(inactiveTrackColor, activeTrackColor, dragProgress.coerceIn(0f, 1f))
    } else {
        animatedTrackColor
    }

    val thumbWidth by animateDpAsState(
        targetValue = if ((pressed || isDragging) && enabled && !a11y.reduceMotion) {
            SwitchThumbPressedWidth
        } else {
            SwitchThumbRestWidth
        },
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "liquid_switch_thumb_width",
    )

    val maxTravelDp = SwitchTrackWidth - SwitchTrackPadding * 2 - thumbWidth
    val maxTravelPx = with(density) { maxTravelDp.toPx().coerceAtLeast(1f) }
    val animatedOffsetDp by animateDpAsState(
        targetValue = if (checked) maxTravelDp else 0.dp,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "liquid_switch_thumb_offset",
    )
    val effectiveOffsetPx = if (isDragging) {
        (dragProgress.coerceIn(0f, 1f) * maxTravelPx).roundToInt()
    } else {
        with(density) { animatedOffsetDp.roundToPx() }
    }

    val thumbRimBrush = remember(palette) {
        Brush.linearGradient(
            colors = listOf(
                Color.White,
                Color.White.copy(alpha = 0.7f),
                Color.Black.copy(alpha = 0.08f),
            )
        )
    }

    val interactiveModifier = if (throttledChange != null) {
        modifier
            .minimumInteractiveComponentSize()
            .then(
                if (enabled) {
                    Modifier.pointerInput(checked, maxTravelPx, throttledChange) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDragging = true
                                dragProgress = if (checked) 1f else 0f
                                lastHalfState = checked
                                lastVelocityX = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                lastVelocityX = dragAmount * 60f
                                val nextProgress = (dragProgress + dragAmount / maxTravelPx).coerceIn(0f, 1f)
                                dragProgress = nextProgress
                                val crossedHalf = nextProgress >= 0.5f
                                if (crossedHalf != lastHalfState) {
                                    lastHalfState = crossedHalf
                                    LiquidGlassHaptics.segmentTick(view)
                                }
                            },
                            onDragEnd = {
                                val nextChecked = LiquidGlassMotion.resolveSwitchDragChecked(
                                    progress = dragProgress,
                                    velocityX = lastVelocityX,
                                    currentChecked = checked,
                                )
                                isDragging = false
                                if (nextChecked != checked) {
                                    LiquidGlassHaptics.toggle(view, nextChecked)
                                    throttledChange(nextChecked)
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                            },
                        )
                    }
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = actualInteractionSource,
                indication = null,
                onValueChange = { next ->
                    LiquidGlassHaptics.toggle(view, next)
                    throttledChange(next)
                },
            )
    } else {
        modifier
    }

    val effectiveCheckedForVisuals = if (isDragging) dragProgress >= 0.5f else checked

    Box(
        modifier = interactiveModifier
            .semantics {
                stateDescription = if (checked) "已开启" else "已关闭"
            }
            .size(width = SwitchTrackWidth, height = SwitchTrackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 0.5.dp,
                color = if (effectiveCheckedForVisuals) {
                    Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.24f)
                } else {
                    palette.cardHairlineBorder
                },
                shape = CircleShape,
            )
            .padding(SwitchTrackPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(effectiveOffsetPx, 0) }
                .size(width = thumbWidth, height = SwitchThumbHeight)
                .shadow(
                    elevation = if (enabled) (if (isDragging) 5.dp else 3.dp) else 0.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.24f),
                )
                .clip(CircleShape)
                .background(
                    if (enabled) palette.switchThumb else palette.switchThumb.copy(alpha = 0.75f)
                )
                .border(
                    border = BorderStroke(0.75.dp, thumbRimBrush),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbContent != null) {
                CompositionLocalProvider(
                    LocalContentColor provides if (effectiveCheckedForVisuals) {
                        palette.activeSwitchTrack
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    thumbContent()
                }
            }
        }
    }
}
