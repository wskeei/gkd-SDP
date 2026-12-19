package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.glassScrubLens
import io.github.wskeei.swipegap.ui.component.glassScrubTrack
import io.github.wskeei.swipegap.ui.component.rememberGlassScrub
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

sealed class BottomNavItem(
    val key: Int,
    private val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
) {
    val label: String
        @Composable get() = androidx.compose.ui.res.stringResource(labelRes)

    object Control : BottomNavItem(
        key = 0,
        labelRes = R.string.i18n_home_home,
        icon = PerfIcon.Home,
        selectedIcon = PerfIcon.HomeFilled,
    )

    object Analytics : BottomNavItem(
        key = 4,
        labelRes = R.string.i18n_home_analytics,
        icon = PerfIcon.Analytics,
        selectedIcon = PerfIcon.AnalyticsFilled,
    )

    object SubsManage : BottomNavItem(
        key = 1,
        labelRes = R.string.i18n_home_subscriptions,
        icon = PerfIcon.Subscriptions,
        selectedIcon = PerfIcon.SubscriptionsFilled,
    )

    object Settings : BottomNavItem(
        key = 3,
        labelRes = R.string.i18n_home_settings,
        icon = PerfIcon.Settings,
        selectedIcon = PerfIcon.SettingsFilled,
    )

    companion object {
        // This key still appears in shortcuts from releases with a separate Applications tab.
        internal const val LEGACY_APP_LIST_KEY = 2
        val allSubObjects by lazy { arrayOf(Control, Analytics, SubsManage, Settings) }

        internal fun visibleKey(key: Int): Int =
            if (key == LEGACY_APP_LIST_KEY) Settings.key else key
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
        useSettingsPage(),
    )
    val selectedIndex = pages.indexOfFirst { it.navItem.key == BottomNavItem.visibleKey(tab) }.coerceAtLeast(0)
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

    val scrub = rememberGlassScrub(selectedIndex, pages.size)
    val isScrubbing = scrub.dragging

    val effectiveMinimized = minimized && !isScrubbing && !a11y.reduceMotion
    // Keep the optical sampling bounds constant throughout the spring. Animating the measured
    // height used to resize/rebuild the blur surface on every frame of a long list scroll.
    val minimizedFraction by animateFloatAsState(
        targetValue = if (effectiveMinimized) 1f else 0f,
        animationSpec = LiquidGlassMotion.gentleSpring(a11y.reduceMotion),
        label = "tab_bar_minimization",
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

    val innerPadding = 5.dp
    val activeIndex = if (isScrubbing) scrub.previewIndex else selectedIndex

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
                .height(62.dp)
                .graphicsLayer {
                    val compressedHeight = 1f - (10f / 62f) * minimizedFraction
                    scaleX = 1f - 0.06f * minimizedFraction
                    scaleY = scaleX * compressedHeight
                    translationY = 9.dp.toPx() * minimizedFraction
                },
            shape = CircleShape,
            variant = LiquidGlassPolicy.GlassVariant.Regular,
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TabBar,
            elevation = if (effectiveMinimized) 12.dp else 16.dp,
            borderWidth = 1.dp,
            pressHighlight = { scrubGlow },
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .glassScrubTrack(scrub, pages.size, selectedIndex) { index -> onSelect(pages[index]) },
            ) {
                val tabWidth = maxWidth / pages.size
                val tabWidthPx = with(density) { tabWidth.toPx() }

                // Concentric gliding active lens capsule (tonal highlight, avoiding glass-on-glass)
                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .fillMaxHeight()
                        .glassScrubLens(scrub, tabWidthPx)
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
                                    // Keep icons and labels in proportion while the capsule compresses.
                                    scaleY = itemScale / (1f - (10f / 62f) * minimizedFraction)
                                }
                                .clip(CircleShape)
                                .semantics {
                                    selected = index == selectedIndex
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
                            BasicText(
                                text = itemPage.navItem.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = { contentColor.copy(alpha = contentColor.alpha * labelAlpha) },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
