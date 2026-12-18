package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.PopupProperties
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalInsideLiquidGlass
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette

/**
 * Apple iOS 26 Liquid Glass AlertDialog:
 * Unified 28dp rounded modal glass surface with high-contrast accessibility fallback.
 */
@Composable
fun LiquidGlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val containerColor = if (a11y.reduceTransparency) {
        palette.opaqueAccessibleFill
    } else {
        palette.regularTopFill
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.border(
            border = BorderStroke(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.specularTopHighlight,
                        palette.cardHairlineBorder,
                    ),
                ),
            ),
            shape = LiquidGlassShapes.Dialog,
        ),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = LiquidGlassShapes.Dialog,
        containerColor = containerColor,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        properties = properties,
    )
}

/**
 * Apple iOS 26 Liquid Glass ModalBottomSheet:
 * 32dp rounded top sheet with a refined minimal capsule grabber handle and optical glass fill.
 */
@Composable
fun LiquidGlassModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val containerColor = if (a11y.reduceTransparency) {
        palette.opaqueAccessibleFill
    } else {
        palette.regularTopFill
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = LiquidGlassShapes.SheetTop,
        containerColor = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = if (palette.isDark) 0.56f else 0.34f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = if (palette.isDark) 0.42f else 0.30f,
                            )
                        ),
                )
            }
        },
        contentWindowInsets = contentWindowInsets,
        content = content,
    )
}

/**
 * Apple iOS 26 Liquid Glass DropdownMenu:
 * 20dp rounded translucent glass menu with crisp specular border and accessibility fallback.
 */
@Composable
fun LiquidGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    properties: PopupProperties = PopupProperties(focusable = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val containerColor = if (a11y.reduceTransparency) {
        palette.opaqueAccessibleFill
    } else {
        palette.regularTopFill
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        properties = properties,
        shape = LiquidGlassShapes.Menu,
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(
            width = 0.75.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    palette.specularTopHighlight,
                    palette.cardHairlineBorder,
                ),
            ),
        ),
        content = content,
    )
}

/**
 * Apple iOS 26 Grouped Glass Toolbar Pill (`LiquidGlassActionCluster`):
 * Combines 2-3 adjacent top-bar icon actions inside ONE continuous floating Liquid Glass capsule
 * while automatically enforcing Apple's "no glass-on-glass" rule on inner icon buttons.
 */
@Composable
fun LiquidGlassActionCluster(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    LiquidGlassContainer(
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        variant = LiquidGlassPolicy.GlassVariant.Regular,
        opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
        elevation = 6.dp,
        borderWidth = 1.dp,
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalTopBarGlassChrome provides false,
            LocalInsideLiquidGlass provides true,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = content,
            )
        }
    }
}

/**
 * Floating Liquid Glass bottom action bar replacing docked Material 3 BottomAppBars in modal
 * editors and bulk selection screens.
 */
@Composable
fun LiquidGlassBottomActionBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassContainer(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .height(56.dp),
            shape = CircleShape,
            variant = LiquidGlassPolicy.GlassVariant.Regular,
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TabBar,
            elevation = 14.dp,
            borderWidth = 1.dp,
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalTopBarGlassChrome provides false) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    content = content,
                )
            }
        }
    }
}
