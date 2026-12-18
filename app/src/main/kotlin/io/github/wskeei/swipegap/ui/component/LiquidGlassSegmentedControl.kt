package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import kotlin.math.roundToInt

/**
 * Apple iOS 26 Liquid Glass segmented control:
 * Capsule track with a fluid gliding specular-highlighted active capsule lens that supports both
 * tap selection and direct horizontal drag-to-scrub with lens lift and segment haptic feedback.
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
    val view = LocalView.current
    val density = LocalDensity.current
    val trackPadding = 3.dp

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPointerX by remember { mutableFloatStateOf(0f) }
    var scrubDeltaX by remember { mutableFloatStateOf(0f) }
    var scrubIndex by remember { mutableIntStateOf(safeIndex) }
    val latestItems by rememberUpdatedState(items)
    val latestSafeIndex by rememberUpdatedState(safeIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(safeIndex, isScrubbing) {
        if (!isScrubbing) {
            scrubIndex = safeIndex
        }
    }

    val (targetStretchX, targetStretchY) = LiquidGlassMotion.resolveGelStretchScale(
        dragDeltaPx = scrubDeltaX,
        isDragging = isScrubbing,
        reduceMotion = a11y.reduceMotion,
    )
    val thumbScaleX by animateFloatAsState(
        targetValue = targetStretchX,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "segmented_scale_x",
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = targetStretchY,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "segmented_scale_y",
    )

    val activeIndex = if (isScrubbing) scrubIndex else safeIndex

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
            .padding(trackPadding)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        val currentItems = latestItems
                        if (currentItems.isEmpty()) return@detectHorizontalDragGestures
                        isScrubbing = true
                        scrubPointerX = startOffset.x
                        scrubDeltaX = 0f
                        val idx = LiquidGlassMotion.resolveScrubIndex(
                            pointerX = startOffset.x,
                            trackWidthPx = size.width.toFloat(),
                            itemCount = currentItems.size,
                        )
                        scrubIndex = idx
                        LiquidGlassHaptics.segmentTick(view)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val currentItems = latestItems
                        if (currentItems.isEmpty()) return@detectHorizontalDragGestures
                        change.consume()
                        scrubPointerX = (scrubPointerX + dragAmount).coerceIn(0f, size.width.toFloat())
                        scrubDeltaX = dragAmount
                        val nextIdx = LiquidGlassMotion.resolveScrubIndex(
                            pointerX = scrubPointerX,
                            trackWidthPx = size.width.toFloat(),
                            itemCount = currentItems.size,
                        )
                        if (nextIdx != scrubIndex) {
                            scrubIndex = nextIdx
                            LiquidGlassHaptics.segmentTick(view)
                            latestOnSelect(nextIdx, currentItems[nextIdx])
                        }
                    },
                    onDragEnd = {
                        val currentItems = latestItems
                        isScrubbing = false
                        scrubDeltaX = 0f
                        if (currentItems.isNotEmpty()) {
                            val target = scrubIndex.coerceIn(0, currentItems.lastIndex)
                            if (target != latestSafeIndex) {
                                latestOnSelect(target, currentItems[target])
                            }
                        }
                    },
                    onDragCancel = {
                        isScrubbing = false
                        scrubDeltaX = 0f
                    },
                )
            },
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val segmentWidth = maxWidth / items.size
        val segmentWidthPx = trackWidthPx / items.size
        val targetOffsetPx = if (isScrubbing) {
            (scrubPointerX - segmentWidthPx * 0.5f).coerceIn(
                0f,
                (trackWidthPx - segmentWidthPx).coerceAtLeast(0f),
            )
        } else {
            segmentWidthPx * safeIndex
        }
        val animatedOffsetPx by animateFloatAsState(
            targetValue = targetOffsetPx,
            animationSpec = if (isScrubbing) {
                LiquidGlassMotion.snappySpring(a11y.reduceMotion)
            } else {
                LiquidGlassMotion.fluidSpring(a11y.reduceMotion)
            },
            label = "segmented_thumb_offset_px",
        )

        val thumbBrush = remember(palette, a11y.reduceTransparency) {
            if (a11y.reduceTransparency) {
                Brush.verticalGradient(listOf(palette.opaqueAccessibleFill, palette.opaqueAccessibleFill))
            } else {
                Brush.verticalGradient(listOf(palette.segmentedThumbTop, palette.segmentedThumbBottom))
            }
        }
        val thumbRim = remember(palette, isScrubbing) {
            Brush.linearGradient(
                colors = listOf(
                    if (isScrubbing) Color.White else palette.specularTopHighlight,
                    palette.specularMidHighlight,
                    palette.specularBottomBounce,
                )
            )
        }

        // Gliding specular active capsule
        Box(
            modifier = Modifier
                .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                .width(segmentWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = thumbScaleX
                    scaleY = thumbScaleY
                }
                .shadow(
                    elevation = if (isScrubbing) 7.dp else if (palette.isDark) 4.dp else 3.dp,
                    shape = CircleShape,
                    ambientColor = palette.ambientShadow,
                    spotColor = palette.ambientShadow,
                )
                .clip(CircleShape)
                .background(thumbBrush)
                .border(
                    border = BorderStroke(
                        width = if (isScrubbing) 1.dp else 0.75.dp,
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
                val isSelected = index == activeIndex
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
                            onClick = {
                                if (index != safeIndex) {
                                    LiquidGlassHaptics.segmentTick(view)
                                }
                                onSelect(index, item)
                            },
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
