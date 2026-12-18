package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette

/**
 * Apple iOS 26 Liquid Glass segmented control:
 * Capsule track with a fluid gliding specular-highlighted active capsule lens.
 */
@Composable
fun <T> LiquidGlassSegmentedControl(
    items: List<T>,
    selectedIndex: Int,
    labelProvider: (T) -> String,
    onSelect: (Int, T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val trackPadding = 3.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(CircleShape)
            .background(
                if (a11y.reduceTransparency) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    palette.segmentedTrack
                }
            )
            .border(
                width = 0.5.dp,
                color = palette.cardHairlineBorder,
                shape = CircleShape,
            )
            .padding(trackPadding),
    ) {
        val segmentWidth = maxWidth / items.size
        val targetOffset = segmentWidth * safeIndex
        val animatedOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = if (a11y.reduceMotion) {
                spring(stiffness = Spring.StiffnessHigh)
            } else {
                spring(
                    dampingRatio = 0.78f,
                    stiffness = 440f,
                )
            },
            label = "segmented_thumb_offset",
        )

        val thumbBrush = remember(palette, a11y.reduceTransparency) {
            if (a11y.reduceTransparency) {
                Brush.verticalGradient(listOf(palette.opaqueAccessibleFill, palette.opaqueAccessibleFill))
            } else {
                Brush.verticalGradient(listOf(palette.segmentedThumbTop, palette.segmentedThumbBottom))
            }
        }
        val thumbRim = remember(palette) {
            Brush.linearGradient(
                colors = listOf(
                    palette.specularTopHighlight,
                    palette.specularMidHighlight,
                    palette.specularBottomBounce,
                )
            )
        }

        // Gliding specular active capsule
        Box(
            modifier = Modifier
                .offset(x = animatedOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = if (palette.isDark) 4.dp else 3.dp,
                    shape = CircleShape,
                    ambientColor = palette.ambientShadow,
                    spotColor = palette.ambientShadow,
                )
                .clip(CircleShape)
                .background(thumbBrush)
                .border(
                    border = BorderStroke(
                        width = 0.75.dp,
                        brush = if (a11y.reduceTransparency) {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.outlineVariant,
                                    MaterialTheme.colorScheme.outlineVariant,
                                )
                            )
                        } else {
                            thumbRim
                        },
                    ),
                    shape = CircleShape,
                ),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                val isSelected = index == safeIndex
                val label = labelProvider(item)
                val interactionSource = remember(index) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            selected = isSelected
                            stateDescription = if (isSelected) "$label，已选择" else "$label，未选择"
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onSelect(index, item) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
