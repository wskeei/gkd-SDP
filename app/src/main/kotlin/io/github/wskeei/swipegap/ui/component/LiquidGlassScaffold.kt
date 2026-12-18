package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassBackdrop
import io.github.wskeei.swipegap.ui.style.liquidGlassBackdropSource
import io.github.wskeei.swipegap.ui.style.rememberLiquidGlassBackdropState

/**
 * Drop-in Liquid Glass Scaffold wrapper that automatically captures the underlying scrolling
 * content subtree into a GPU GraphicsLayer so sibling floating TopAppBar pills, Scroll-Edge
 * progressive blur veils, FABs, and bottom bars render genuine optical backdrop refraction.
 */
@Composable
fun LiquidGlassScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = contentColorFor(containerColor),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdropState = rememberLiquidGlassBackdropState()
    CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
        Scaffold(
            modifier = modifier,
            topBar = topBar,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            containerColor = containerColor,
            contentColor = contentColor,
            contentWindowInsets = contentWindowInsets,
            content = { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidGlassBackdropSource(backdropState),
                ) {
                    // Prevent any glass surface inside the captured content subtree from
                    // recursively sampling backdropState.contentLayer while it is recording.
                    CompositionLocalProvider(LocalLiquidGlassBackdrop provides null) {
                        content(innerPadding)
                    }
                }
            },
        )
    }
}
