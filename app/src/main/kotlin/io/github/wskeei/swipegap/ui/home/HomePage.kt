package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassScrollEdge
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassBackdrop
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.liquidGlassBackdropSource
import io.github.wskeei.swipegap.ui.style.rememberLiquidGlassBackdropState

sealed class BottomNavItem(
    val key: Int,
    val label: String,
    val icon: ImageVector,
) {
    object Control : BottomNavItem(
        key = 0,
        label = "首页",
        icon = PerfIcon.Home,
    )

    object Analytics : BottomNavItem(
        key = 4,
        label = "分析",
        icon = PerfIcon.Equalizer,
    )

    object SubsManage : BottomNavItem(
        key = 1,
        label = "订阅",
        icon = PerfIcon.FormatListBulleted,
    )

    object AppList : BottomNavItem(
        key = 2,
        label = "应用",
        icon = PerfIcon.Apps,
    )

    object Settings : BottomNavItem(
        key = 3,
        label = "设置",
        icon = PerfIcon.Settings,
    )

    companion object {
        val allSubObjects by lazy { arrayOf(Control, Analytics, SubsManage, AppList, Settings) }
    }
}

@Serializable
data object HomeRoute : NavKey

@Composable
fun HomePage() {
    val mainVm = LocalMainViewModel.current
    viewModel<HomeVm>() // init state
    val tab by mainVm.tabFlow.collectAsState()
    val pages = arrayOf(
        useControlPage(),
        useAnalyticsPage(),
        useSubsManagePage(),
        useAppListPage(),
        useSettingsPage(),
    )
    val selectedIndex = pages.indexOfFirst { it.navItem.key == tab }.coerceAtLeast(0)
    val page = pages[selectedIndex]
    val backdropState = rememberLiquidGlassBackdropState()

    CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
        Scaffold(
            modifier = page.modifier,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = page.topBar,
            floatingActionButton = page.floatingActionButton,
            bottomBar = {
                LiquidGlassFloatingTabBar(
                    pages = pages,
                    selectedIndex = selectedIndex,
                    onSelect = { mainVm.handleClickTab(it.navItem) },
                )
            },
            content = { contentPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidGlassBackdropSource(backdropState),
                ) {
                    page.content(contentPadding)
                }
            },
        )
    }
}

/**
 * Apple iOS 26 floating Liquid Glass capsule Tab Bar:
 * - Floats above the bottom safe area over a progressive scroll-edge feather veil
 * - Concentric gliding active lens capsule (no glass-on-glass stacking)
 * - Gel-like spring response honoring Reduce Motion & Reduce Transparency
 */
@Composable
private fun LiquidGlassFloatingTabBar(
    pages: Array<ScaffoldExt>,
    selectedIndex: Int,
    onSelect: (ScaffoldExt) -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val barHeight = 62.dp
    val innerPadding = 5.dp

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Progressive scroll-edge veil behind floating glass capsule
        LiquidGlassScrollEdge(
            fromTop = false,
            height = 104.dp,
            intensity = 0.92f,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        LiquidGlassContainer(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 10.dp)
                .fillMaxWidth()
                .height(barHeight),
            shape = CircleShape,
            variant = LiquidGlassPolicy.GlassVariant.Regular,
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TabBar,
            elevation = 16.dp,
            borderWidth = 1.dp,
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                val tabWidth = maxWidth / pages.size
                val lensOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = if (a11y.reduceMotion) {
                        spring(stiffness = Spring.StiffnessHigh)
                    } else {
                        spring(
                            dampingRatio = 0.78f,
                            stiffness = 420f,
                        )
                    },
                    label = "tab_lens_offset",
                )

                // Concentric inner lens capsule (tonal highlight, avoiding glass-on-glass)
                Box(
                    modifier = Modifier
                        .offset(x = lensOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            if (a11y.reduceTransparency) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                palette.nestedOnGlassSelectedFill
                            }
                        )
                        .border(
                            border = BorderStroke(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.9f),
                                        Color.Transparent,
                                    )
                                ),
                            ),
                            shape = CircleShape,
                        ),
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    pages.forEachIndexed { index, itemPage ->
                        val isSelected = index == selectedIndex
                        val interactionSource = remember(itemPage.navItem.key) {
                            MutableInteractionSource()
                        }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val itemScale by animateFloatAsState(
                            targetValue = LiquidGlassPolicy.pressScaleTarget(
                                pressed = pressed,
                                reduceMotion = a11y.reduceMotion,
                            ),
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "tab_item_scale_${itemPage.navItem.key}",
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            },
                            animationSpec = tween(durationMillis = if (a11y.reduceMotion) 0 else 180),
                            label = "tab_item_color_${itemPage.navItem.key}",
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                }
                                .clip(CircleShape)
                                .semantics {
                                    selected = isSelected
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelect(itemPage) },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            PerfIcon(
                                imageVector = itemPage.navItem.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = itemPage.navItem.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
