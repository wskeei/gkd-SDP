package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette

/**
 * One scrub previews positions continuously but commits at most one selection, on release.
 * Position is measured in logical slots from the start of the track, independent of density.
 */
internal class GlassScrubGesture {
    private var target: Int? = null

    /** Return a haptic/preview update only on entry or on crossing a boundary. */
    fun cross(positionFromStart: Float, width: Float, count: Int): Int? {
        val next = LiquidGlassMotion.resolveScrubIndex(positionFromStart, width, count)
        if (next == target) return null
        target = next
        return next
    }

    fun finish(commit: Boolean, selected: Int): Int? {
        val final = target
        target = null
        return final?.takeIf { commit && it != selected }
    }
}

@Stable
internal class GlassScrubState(initialIndex: Int) {
    var dragging by mutableStateOf(false)
        private set
    var previewIndex by mutableIntStateOf(initialIndex)
        private set
    var position by mutableFloatStateOf(initialIndex.toFloat())
        private set
    var deltaPx by mutableFloatStateOf(0f)
        private set
    var releaseCount by mutableIntStateOf(0)
        private set
    var settlingFrom by mutableFloatStateOf(Float.NaN)
        private set
    val settled = Animatable(initialIndex.toFloat())
    private val gesture = GlassScrubGesture()

    fun move(x: Float, width: Float, count: Int, rtl: Boolean, delta: Float): Boolean {
        if (count <= 0 || width <= 0f) return false
        val logicalX = if (rtl) width - x else x
        val next = gesture.cross(logicalX, width, count)
        if (next != null) previewIndex = next
        dragging = true
        position = (logicalX / width * count - 0.5f).coerceIn(0f, (count - 1).toFloat())
        deltaPx = delta
        return next != null
    }

    fun finish(commit: Boolean, selected: Int, onSelect: (Int) -> Unit) {
        if (!dragging) return
        settlingFrom = position
        dragging = false
        releaseCount++
        gesture.finish(commit, selected)?.let(onSelect)
    }

    suspend fun settle(selected: Int, reduceMotion: Boolean) {
        if (dragging) return
        if (!settlingFrom.isNaN()) {
            settled.snapTo(settlingFrom)
            settlingFrom = Float.NaN
        }
        if (reduceMotion) {
            settled.snapTo(selected.toFloat())
        } else if (settled.value != selected.toFloat()) {
            settled.animateTo(selected.toFloat(), LiquidGlassMotion.fluidSpring())
        }
    }
}

@Composable
internal fun rememberGlassScrub(selected: Int, count: Int): GlassScrubState {
    val rtl = LocalLayoutDirection.current
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val state = remember(count, rtl) { GlassScrubState(selected) }
    LaunchedEffect(state, state.dragging, state.releaseCount, selected, reduceMotion) {
        state.settle(selected, reduceMotion)
    }
    return state
}

@Composable
internal fun Modifier.glassScrubTrack(
    state: GlassScrubState,
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val view = LocalView.current
    val latestSelect by rememberUpdatedState(onSelect)
    val latestSelected by rememberUpdatedState(selected)
    return pointerInput(state, view) {
        detectHorizontalDragGestures(
            onDragStart = { point ->
                if (state.move(point.x, size.width.toFloat(), count, rtl, 0f)) {
                    LiquidGlassHaptics.segmentTick(view)
                }
            },
            onHorizontalDrag = { change, amount ->
                change.consume()
                if (state.move(change.position.x, size.width.toFloat(), count, rtl, amount)) {
                    LiquidGlassHaptics.segmentTick(view)
                }
            },
            onDragEnd = { state.finish(true, latestSelected, latestSelect) },
            onDragCancel = { state.finish(false, latestSelected, latestSelect) },
        )
    }
}

@Composable
internal fun Modifier.glassScrubLens(state: GlassScrubState, slotWidthPx: Float): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val engagement by animateFloatAsState(
        targetValue = if (state.dragging && !reduceMotion) 1f else 0f,
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "scrub_lens_engagement",
    )
    // Read per-pointer positions and per-frame animation values only in the layer phase.
    return graphicsLayer {
        val position = when {
            state.dragging -> state.position
            !state.settlingFrom.isNaN() -> state.settlingFrom
            else -> state.settled.value
        }
        translationX = position * slotWidthPx * (if (rtl) -1f else 1f)
        val (sx, sy) = LiquidGlassMotion.resolveGelStretchScale(state.deltaPx, engagement != 0f, reduceMotion)
        scaleX = 1f + (sx - 1f) * engagement
        scaleY = 1f + (sy - 1f) * engagement
    }
}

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
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val density = LocalDensity.current
    val trackPadding = 3.dp

    val scrub = rememberGlassScrub(safeIndex, items.size)
    val isScrubbing = scrub.dragging
    val activeIndex = if (isScrubbing) scrub.previewIndex else safeIndex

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
            .glassScrubTrack(scrub, items.size, safeIndex) { index -> onSelect(index, items[index]) },
    ) {
        val segmentWidth = maxWidth / items.size
        val segmentWidthPx = with(density) { segmentWidth.toPx() }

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
                .width(segmentWidth)
                .fillMaxHeight()
                .glassScrubLens(scrub, segmentWidthPx)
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
                            selected = index == safeIndex
                            stateDescription = if (index == safeIndex) pageResources.getString(R.string.i18n_pages_selected, label) else pageResources.getString(R.string.i18n_pages_not_selected, label)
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
