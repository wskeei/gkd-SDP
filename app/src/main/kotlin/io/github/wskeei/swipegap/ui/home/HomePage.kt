package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassScrollEdge
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassBackdrop
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.liquidGlassBackdropSource
import io.github.wskeei.swipegap.ui.style.rememberLiquidGlassBackdropState
import kotlin.math.roundToInt

sealed class BottomNavItem(
    val key: Int,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
) {
    object Control : BottomNavItem(
        key = 0,
        label = "首页",
        icon = PerfIcon.Home,
        selectedIcon = PerfIcon.HomeFilled,
    )

    object Analytics : BottomNavItem(
        key = 4,
        label = "分析",
        icon = PerfIcon.Analytics,
        selectedIcon = PerfIcon.AnalyticsFilled,
    )

    object SubsManage : BottomNavItem(
        key = 1,
        label = "订阅",
        icon = PerfIcon.Subscriptions,
        selectedIcon = PerfIcon.SubscriptionsFilled,
    )

    object AppList : BottomNavItem(
        key = 2,
        label = "应用",
        icon = PerfIcon.GridApps,
        selectedIcon = PerfIcon.GridAppsFilled,
    )

    object Settings : BottomNavItem(
        key = 3,
        label = "设置",
        icon = PerfIcon.Settings,
        selectedIcon = PerfIcon.SettingsFilled,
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
    val a11y = LocalLiquidGlassAccessibility.current
    val density = LocalDensity.current

    var isTabBarMinimized by remember { mutableStateOf(false) }
    var scrollAccumulatorPx by remember { mutableFloatStateOf(0f) }

    // Always restore the floating Tab Bar when switching tabs or when Reduce Motion is active
    LaunchedEffect(selectedIndex, a11y.reduceMotion) {
        isTabBarMinimized = false
        scrollAccumulatorPx = 0f
    }

    val tabBarScrollConnection = remember(a11y.reduceMotion, density) {
        val downThresholdPx = with(density) { 42.dp.toPx() }
        val upThresholdPx = with(density) { 18.dp.toPx() }
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // React only to actual list scrolling so short/non-scrollable pages never minimize the bar
                val dy = consumed.y
                if (dy != 0f) {
                    if ((dy < 0f && scrollAccumulatorPx > 0f) || (dy > 0f && scrollAccumulatorPx < 0f)) {
                        scrollAccumulatorPx = 0f
                    }
                    scrollAccumulatorPx += dy
                    val nextMinimized = LiquidGlassMotion.resolveTabBarMinimized(
                        currentMinimized = isTabBarMinimized,
                        accumulatedScrollY = scrollAccumulatorPx,
                        minimizeThresholdPx = downThresholdPx,
                        expandThresholdPx = upThresholdPx,
                        reduceMotion = a11y.reduceMotion,
                    )
                    if (nextMinimized != isTabBarMinimized) {
                        isTabBarMinimized = nextMinimized
                        scrollAccumulatorPx = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
        Scaffold(
            modifier = page.modifier.nestedScroll(tabBarScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = page.topBar,
            floatingActionButton = page.floatingActionButton,
            bottomBar = {
                LiquidGlassFloatingTabBar(
                    pages = pages,
                    selectedIndex = selectedIndex,
                    minimized = isTabBarMinimized,
                    onSelect = {
                        isTabBarMinimized = false
                        mainVm.handleClickTab(it.navItem)
                    },
                )
            },
            content = { contentPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidGlassBackdropSource(backdropState),
                ) {
                    // Prevent any glass pill inside page content (e.g. chart tooltips) from
                    // recursively sampling backdropState.contentLayer while it is recording.
                    CompositionLocalProvider(LocalLiquidGlassBackdrop provides null) {
                        page.content(contentPadding)
                    }
                }
            },
        )
    }
}

/**
 * Apple iOS 26 floating Liquid Glass capsule Tab Bar:
 * - Floats above the bottom safe area over a progressive blur scroll-edge veil
 * - Caps width on tablets/landscape (`widthIn(max = 420.dp)`)
 * - Smooth scroll-aware minimization when browsing long lists
 * - Direct horizontal drag-to-scrub active lens with gel stretch and segment haptics
 * - Filled selected icons vs Outlined unselected icons
 */
@Composable
private fun LiquidGlassFloatingTabBar(
    pages: Array<ScaffoldExt>,
    selectedIndex: Int,
    minimized: Boolean,
    onSelect: (ScaffoldExt) -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val density = LocalDensity.current

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPointerX by remember { mutableFloatStateOf(0f) }
    var scrubDeltaX by remember { mutableFloatStateOf(0f) }
    var scrubIndex by remember { mutableIntStateOf(selectedIndex) }
    val latestPages by rememberUpdatedState(pages)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(selectedIndex, isScrubbing) {
        if (!isScrubbing) {
            scrubIndex = selectedIndex
        }
    }

    val effectiveMinimized = minimized && !isScrubbing && !a11y.reduceMotion
    val barHeight by animateDpAsState(
        targetValue = if (effectiveMinimized) 52.dp else 62.dp,
        animationSpec = LiquidGlassMotion.gentleSpring(a11y.reduceMotion),
        label = "tab_bar_height",
    )
    val barScale by animateFloatAsState(
        targetValue = if (effectiveMinimized) 0.94f else 1f,
        animationSpec = LiquidGlassMotion.gentleSpring(a11y.reduceMotion),
        label = "tab_bar_scale",
    )
    val barTranslationY by animateFloatAsState(
        targetValue = if (effectiveMinimized) with(density) { 4.dp.toPx() } else 0f,
        animationSpec = LiquidGlassMotion.gentleSpring(a11y.reduceMotion),
        label = "tab_bar_offset_y",
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (effectiveMinimized) 0.72f else 1f,
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, durationMillis = 160),
        label = "tab_label_alpha",
    )
    val scrubGlow by animateFloatAsState(
        targetValue = if (isScrubbing) 0.85f else 0f,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "tab_scrub_glow",
    )

    val (targetStretchX, targetStretchY) = LiquidGlassMotion.resolveGelStretchScale(
        dragDeltaPx = scrubDeltaX,
        isDragging = isScrubbing,
        reduceMotion = a11y.reduceMotion,
    )
    val lensStretchX by animateFloatAsState(
        targetValue = targetStretchX,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "tab_lens_stretch_x",
    )
    val lensStretchY by animateFloatAsState(
        targetValue = targetStretchY,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "tab_lens_stretch_y",
    )

    val innerPadding = 5.dp
    val activeIndex = if (isScrubbing) scrubIndex else selectedIndex

    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Progressive blur scroll-edge veil aligned cleanly with gesture & 3-button navigation insets
        LiquidGlassScrollEdge(
            fromTop = false,
            height = navBarBottomDp + if (effectiveMinimized) 74.dp else 90.dp,
            intensity = if (effectiveMinimized) 0.78f else 0.92f,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        LiquidGlassContainer(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 10.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(barHeight)
                .graphicsLayer {
                    scaleX = barScale
                    scaleY = barScale
                    translationY = barTranslationY
                },
            shape = CircleShape,
            variant = LiquidGlassPolicy.GlassVariant.Regular,
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TabBar,
            elevation = if (effectiveMinimized) 12.dp else 16.dp,
            borderWidth = 1.dp,
            pressHighlight = scrubGlow,
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                val currentPages = latestPages
                                isScrubbing = true
                                scrubPointerX = startOffset.x
                                scrubDeltaX = 0f
                                val idx = LiquidGlassMotion.resolveScrubIndex(
                                    pointerX = startOffset.x,
                                    trackWidthPx = size.width.toFloat(),
                                    itemCount = currentPages.size,
                                )
                                scrubIndex = idx
                                LiquidGlassHaptics.segmentTick(view)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                val currentPages = latestPages
                                change.consume()
                                scrubPointerX = (scrubPointerX + dragAmount).coerceIn(0f, size.width.toFloat())
                                scrubDeltaX = dragAmount
                                val nextIdx = LiquidGlassMotion.resolveScrubIndex(
                                    pointerX = scrubPointerX,
                                    trackWidthPx = size.width.toFloat(),
                                    itemCount = currentPages.size,
                                )
                                if (nextIdx != scrubIndex) {
                                    scrubIndex = nextIdx
                                    LiquidGlassHaptics.segmentTick(view)
                                    latestOnSelect(currentPages[nextIdx])
                                }
                            },
                            onDragEnd = {
                                val currentPages = latestPages
                                val target = scrubIndex.coerceIn(0, currentPages.lastIndex)
                                isScrubbing = false
                                scrubDeltaX = 0f
                                if (target != latestSelectedIndex) {
                                    latestOnSelect(currentPages[target])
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
                val tabWidth = maxWidth / pages.size
                val tabWidthPx = trackWidthPx / pages.size
                val targetOffsetPx = if (isScrubbing) {
                    (scrubPointerX - tabWidthPx * 0.5f).coerceIn(0f, (trackWidthPx - tabWidthPx).coerceAtLeast(0f))
                } else {
                    tabWidthPx * selectedIndex
                }
                val animatedOffsetPx by animateFloatAsState(
                    targetValue = targetOffsetPx,
                    animationSpec = if (isScrubbing) {
                        LiquidGlassMotion.snappySpring(a11y.reduceMotion)
                    } else {
                        LiquidGlassMotion.fluidSpring(a11y.reduceMotion)
                    },
                    label = "tab_lens_offset_px",
                )

                // Concentric gliding active lens capsule (tonal highlight, avoiding glass-on-glass)
                Box(
                    modifier = Modifier
                        .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = lensStretchX
                            scaleY = lensStretchY
                        }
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
                                width = if (isScrubbing) 1.dp else 0.75.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(
                                            alpha = if (palette.isDark) {
                                                if (isScrubbing) 0.42f else 0.24f
                                            } else {
                                                if (isScrubbing) 1f else 0.9f
                                            }
                                        ),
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
                        val isSelected = index == activeIndex
                        val interactionSource = remember(itemPage.navItem.key) {
                            MutableInteractionSource()
                        }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val itemScale by animateFloatAsState(
                            targetValue = LiquidGlassPolicy.pressScaleTarget(
                                pressed = pressed,
                                reduceMotion = a11y.reduceMotion,
                            ),
                            animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
                            label = "tab_item_scale_${itemPage.navItem.key}",
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            },
                            animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion),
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
                                    onClick = {
                                        if (index != selectedIndex) {
                                            LiquidGlassHaptics.segmentTick(view)
                                        }
                                        onSelect(itemPage)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            PerfIcon(
                                imageVector = if (isSelected) {
                                    itemPage.navItem.selectedIcon
                                } else {
                                    itemPage.navItem.icon
                                },
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = itemPage.navItem.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor.copy(alpha = contentColor.alpha * labelAlpha),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
