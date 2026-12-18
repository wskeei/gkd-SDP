package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.throttle

private val SwitchTrackWidth = 54.dp
private val SwitchTrackHeight = 30.dp
private val SwitchTrackPadding = 3.dp
private val SwitchThumbRestWidth = 28.dp
private val SwitchThumbPressedWidth = 33.dp
private val SwitchThumbHeight = 24.dp

/**
 * Apple iOS 26 Liquid Glass capsule toggle switch:
 * Elongated capsule track with spring-gliding luminous pill thumb that subtly stretches on touch.
 * Preserves existing PerfSwitch API, throttling, thumbContent (lock/reset icons), and semantics.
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
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by actualInteractionSource.collectIsPressedAsState()
    val throttledChange = onCheckedChange?.let { throttle(it) }

    val targetTrackColor = when {
        !enabled && checked -> palette.activeSwitchTrack.copy(alpha = 0.42f)
        !enabled && !checked -> palette.inactiveSwitchTrack.copy(alpha = 0.45f)
        checked -> palette.activeSwitchTrack
        else -> palette.inactiveSwitchTrack
    }
    val trackColor by animateColorAsState(
        targetValue = targetTrackColor,
        animationSpec = tween(durationMillis = if (a11y.reduceMotion) 0 else 200),
        label = "liquid_switch_track",
    )

    val thumbWidth by animateDpAsState(
        targetValue = if (pressed && enabled && !a11y.reduceMotion) {
            SwitchThumbPressedWidth
        } else {
            SwitchThumbRestWidth
        },
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 520f,
        ),
        label = "liquid_switch_thumb_width",
    )

    val maxTravel = SwitchTrackWidth - SwitchTrackPadding * 2 - thumbWidth
    val thumbOffsetX by animateDpAsState(
        targetValue = if (checked) maxTravel else 0.dp,
        animationSpec = if (a11y.reduceMotion) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(
                dampingRatio = 0.74f,
                stiffness = 480f,
            )
        },
        label = "liquid_switch_thumb_offset",
    )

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
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = actualInteractionSource,
                indication = null,
                onValueChange = throttledChange,
            )
    } else {
        modifier
    }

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
                color = if (checked) {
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
                .offset(x = thumbOffsetX)
                .size(width = thumbWidth, height = SwitchThumbHeight)
                .shadow(
                    elevation = if (enabled) 3.dp else 0.dp,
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
                    LocalContentColor provides if (checked) {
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
