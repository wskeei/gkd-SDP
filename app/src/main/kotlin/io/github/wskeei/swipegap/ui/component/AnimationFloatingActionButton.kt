package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationConstants.DefaultDurationMillis
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.throttle

/**
 * Apple Liquid Glass circular tinted floating action orb with specular meniscus rim
 * and gel-like spring press feedback.
 */
@Composable
fun AnimationFloatingActionButton(
    visible: Boolean,
    onClick: () -> Unit,
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    contentDescription: String? = getIconDefaultDesc(imageVector),
) {
    val density = LocalDensity.current
    val a11y = LocalLiquidGlassAccessibility.current
    val maxTranslationX = remember(density.density) { density.run { 24.dp.toPx() } }
    var innerVisible by remember { mutableStateOf(visible) }
    val percent = remember { Animatable(if (visible) 1f else 0f) }

    LaunchedEffect(visible, a11y.reduceMotion) {
        if (visible != innerVisible) {
            if (visible) {
                innerVisible = true
                if (a11y.reduceMotion) {
                    percent.snapTo(1f)
                } else {
                    percent.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = 380f,
                        ),
                    )
                }
            } else {
                if (a11y.reduceMotion) {
                    percent.snapTo(0f)
                } else {
                    percent.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = DefaultDurationMillis),
                    )
                }
                innerVisible = false
            }
        }
    }
    if (innerVisible) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = LiquidGlassPolicy.pressScaleTarget(
                pressed = pressed,
                reduceMotion = a11y.reduceMotion,
            ),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "glass_fab_scale",
        )
        val pressGlow by animateFloatAsState(
            targetValue = if (pressed) 1f else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "glass_fab_glow",
        )

        TooltipIconButtonBox(contentDescription) {
            LiquidGlassContainer(
                modifier = modifier
                    .size(56.dp)
                    .graphicsLayer {
                        val p = percent.value.coerceIn(0f, 1f)
                        alpha = p
                        translationX = (1f - p) * maxTranslationX
                        val combinedScale = (0.85f + 0.15f * p) * pressScale
                        scaleX = combinedScale
                        scaleY = combinedScale
                    }
                    .semantics {
                        if (contentDescription != null) {
                            this.contentDescription = contentDescription
                        }
                        if (onClickLabel != null) {
                            this.onClick(label = onClickLabel, action = null)
                        }
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = throttle(onClick),
                    ),
                shape = CircleShape,
                variant = LiquidGlassPolicy.GlassVariant.Tinted,
                tintColor = MaterialTheme.colorScheme.primary,
                elevation = 12.dp,
                pressHighlight = { pressGlow },
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) {
                    PerfIcon(
                        imageVector = imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
