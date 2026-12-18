package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors

/**
 * Pure Kotlin layout & large-title collapse helpers aligned with Apple HIG adaptive widths.
 */
object LiquidGlassLayoutPolicy {
    const val MaxFloatingTabBarWidthDp = 420f
    const val MaxReadableContentWidthDp = 680f

    /**
     * Maps vertical scroll offset (px) into a `[0f, 1f]` collapse progress for Apple-style
     * Large Navigation Title -> inline TopAppBar title transitions.
     */
    fun resolveLargeTitleCollapseFraction(
        scrollOffsetPx: Float,
        collapseRangePx: Float,
        reduceMotion: Boolean,
    ): Float {
        if (collapseRangePx <= 0f) return 1f
        val progress = (scrollOffsetPx / collapseRangePx).coerceIn(0f, 1f)
        return if (reduceMotion) {
            if (progress >= 0.5f) 1f else 0f
        } else {
            progress
        }
    }

    /** Caps floating chrome or content width cleanly on tablets, foldables, and landscape screens. */
    fun clampWidthDp(availableWidthDp: Float, maxWidthDp: Float): Float =
        availableWidthDp.coerceAtLeast(0f).coerceAtMost(maxWidthDp)
}

/**
 * Applies Apple HIG adaptive reading width constraint (`widthIn(max = 680.dp)`) for cards and
 * inset-grouped forms so content remains balanced on landscape phones, foldables, and tablets.
 */
fun Modifier.liquidGlassContentWidth(
    maxWidth: Dp = LiquidGlassLayoutPolicy.MaxReadableContentWidthDp.dp,
): Modifier = this
    .widthIn(max = maxWidth)
    .fillMaxWidth()

/**
 * Apple iOS 26 bold left-aligned Large Navigation Title placed at the top of primary scrollable
 * pages. Fades out smoothly as [collapseFraction] rises from `0f` -> `1f` while the inline
 * [PerfTopAppBar] title fades in.
 */
@Composable
fun LiquidGlassLargeTitle(
    title: String,
    collapseFraction: () -> Float,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp)
            .graphicsLayer {
                val fraction = collapseFraction()
                alpha = (1f - fraction * 1.35f).coerceIn(0f, 1f)
                val scale = 1f - fraction * 0.04f
                scaleX = scale
                scaleY = scale
            },
    )
}

/**
 * Apple HIG inset-grouped content section:
 * Content layer remains crisp, elevated, and opaque (never glass-on-glass) so lists and controls
 * stay effortlessly legible while scrolling behind floating Liquid Glass bars.
 */
@Composable
fun LiquidGlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = itemHorizontalPadding + 4.dp,
                end = itemHorizontalPadding + 4.dp,
                top = 14.dp,
                bottom = 6.dp,
            ),
    )
}

@Composable
fun LiquidGlassGroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
fun LiquidGlassInsetDivider(
    startIndent: Dp = 16.dp,
    endIndent: Dp = 16.dp,
) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent, end = endIndent),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}
