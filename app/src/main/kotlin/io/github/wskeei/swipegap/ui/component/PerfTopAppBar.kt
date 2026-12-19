package io.github.wskeei.swipegap.ui.component

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.ui.style.LiquidGlassScrollEdge

/**
 * Signals to icon buttons placed inside PerfTopAppBar navigation/actions slots to render as
 * Apple iOS 26 circular floating Liquid Glass chrome pills.
 */
val LocalTopBarGlassChrome = staticCompositionLocalOf { false }

@Composable
fun PerfTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    expandedHeight: Dp = TopAppBarDefaults.TopAppBarExpandedHeight,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
    ),
    scrollBehavior: TopAppBarScrollBehavior? = null,
    canScroll: Boolean = true,
    inlineTitleAlpha: (() -> Float)? = null,
) {
    val actualScrollBehavior = if (canScroll || scrollBehavior == null) {
        scrollBehavior
    } else {
        remember(scrollBehavior) {
            object : TopAppBarScrollBehavior by scrollBehavior {
                // disable inner scroll effect
                override val isPinned: Boolean
                    get() = true
            }
        }
    }
    val topInsets = (LocalActivity.current as MainActivity).topBarWindowInsets
    val density = LocalDensity.current
    val statusBarHeightDp = with(density) { topInsets.getTop(density).toDp() }

    Box(modifier = modifier.fillMaxWidth()) {
        // Apple iOS 26 progressive scroll-edge veil behind transparent floating bar
        LiquidGlassScrollEdge(
            fromTop = true,
            height = statusBarHeightDp + expandedHeight + 10.dp,
            liveIntensity = { (actualScrollBehavior?.state?.overlappedFraction ?: 0.35f).coerceIn(0.28f, 1f) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
        key(MaterialTheme.colorScheme.surface) {
            TopAppBar(
                title = {
                    Box(
                        modifier = if (inlineTitleAlpha != null) {
                            Modifier.graphicsLayer {
                                val value = inlineTitleAlpha().coerceIn(0f, 1f)
                                alpha = if (value < 0.999f) value else 1f
                            }
                        } else {
                            Modifier
                        }
                    ) {
                        CompositionLocalProvider(
                            LocalTextStyle provides MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        ) {
                            title()
                        }
                    }
                },
                navigationIcon = {
                    CompositionLocalProvider(LocalTopBarGlassChrome provides true) {
                        Box(modifier = Modifier.padding(start = 6.dp, end = 4.dp)) {
                            navigationIcon()
                        }
                    }
                },
                actions = {
                    CompositionLocalProvider(LocalTopBarGlassChrome provides true) {
                        Row(
                            modifier = Modifier.padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            content = actions,
                        )
                    }
                },
                expandedHeight = expandedHeight,
                windowInsets = topInsets,
                colors = colors,
                scrollBehavior = actualScrollBehavior,
            )
        }
    }
}
