package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassScrollEdge
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette

private const val PREVIEW_ACTION_MANAGE_RULES = "manage_rules"
private const val PREVIEW_ACTION_VIEW_FOCUS = "view_focus"
private const val PREVIEW_ACTION_OTHER_ISSUES = "other_issues"
private const val PREVIEW_ACTION_RUNTIME_PROGRESS = "runtime_progress"

/**
 * Synthetic Step 0 prototype states for Home redesign review.
 * No real engine, store, or database records are read here.
 */
internal object HomeOverviewPreviewFixtures {

    @Composable
    fun needsAuthorization(): HomeOverviewUiState = HomeOverviewUiState(
        statusTone = HomeOverviewStatusTone.ActionRequired,
        statusBadge = stringResource(R.string.home_overview_status_badge_action_required),
        statusTitle = stringResource(R.string.home_overview_auth_title),
        statusDescription = stringResource(R.string.home_overview_auth_description),
        primaryAction = HomeOverviewPrimaryAction(
            label = stringResource(R.string.home_overview_auth_primary_action),
            enabled = true,
            onClickLabel = stringResource(R.string.home_overview_auth_primary_action_label),
        ),
        statusNotice = stringResource(R.string.home_overview_auth_rules_preserved_notice),
        secondaryActions = emptyList(),
        todayBriefing = HomeTodayBriefingUiState.Hidden,
    )

    @Composable
    fun dailyUse(): HomeOverviewUiState = HomeOverviewUiState(
        statusTone = HomeOverviewStatusTone.Ready,
        statusBadge = stringResource(R.string.home_overview_status_badge_ready),
        statusTitle = stringResource(R.string.home_overview_ready_title),
        statusDescription = stringResource(R.string.home_overview_ready_description_a11y),
        primaryAction = HomeOverviewPrimaryAction(
            label = stringResource(R.string.home_overview_ready_primary_action_focus),
            enabled = true,
            onClickLabel = stringResource(R.string.home_overview_ready_primary_action_focus_label),
        ),
        secondaryActions = listOf(
            HomeOverviewSecondaryAction(
                id = PREVIEW_ACTION_MANAGE_RULES,
                label = stringResource(R.string.home_overview_secondary_manage_rules),
                supportingText = stringResource(R.string.home_overview_secondary_manage_rules_supporting),
                icon = PerfIcon.Mindful,
                onClickLabel = stringResource(R.string.home_overview_secondary_manage_rules_label),
            ),
        ),
        todayBriefing = HomeTodayBriefingUiState.Ready(
            requestCount = 2,
            cancelledCount = 1,
            shownBlockCount = 3,
        ),
    )

    @Composable
    fun focusMissingOverlay(): HomeOverviewUiState = HomeOverviewUiState(
        statusTone = HomeOverviewStatusTone.Attention,
        statusBadge = stringResource(R.string.home_overview_status_badge_attention),
        statusTitle = stringResource(R.string.home_overview_missing_overlay_title),
        statusDescription = stringResource(R.string.home_overview_missing_overlay_focus_description),
        primaryAction = HomeOverviewPrimaryAction(
            label = stringResource(R.string.home_overview_missing_overlay_primary_action),
            enabled = true,
            onClickLabel = stringResource(R.string.home_overview_missing_overlay_primary_action_label),
        ),
        secondaryActions = listOf(
            HomeOverviewSecondaryAction(
                id = PREVIEW_ACTION_VIEW_FOCUS,
                label = stringResource(R.string.home_overview_secondary_view_focus),
                supportingText = stringResource(R.string.home_overview_secondary_view_focus_supporting),
                icon = PerfIcon.Mindful,
                onClickLabel = stringResource(R.string.home_overview_secondary_view_focus_label),
            ),
            HomeOverviewSecondaryAction(
                id = PREVIEW_ACTION_OTHER_ISSUES,
                label = stringResource(R.string.home_overview_secondary_other_issues),
                supportingText = stringResource(R.string.home_overview_secondary_other_issues_supporting),
                icon = PerfIcon.Info,
                onClickLabel = stringResource(R.string.home_overview_secondary_other_issues_label),
            ),
        ),
        todayBriefing = HomeTodayBriefingUiState.Ready(
            requestCount = 2,
            cancelledCount = 1,
            shownBlockCount = 3,
        ),
    )

    @Composable
    fun modeSwitching(): HomeOverviewUiState = HomeOverviewUiState(
        statusTone = HomeOverviewStatusTone.Switching,
        statusBadge = stringResource(R.string.home_overview_status_badge_switching),
        statusTitle = stringResource(R.string.home_overview_switching_title),
        statusDescription = stringResource(R.string.home_overview_switching_description),
        primaryAction = HomeOverviewPrimaryAction(
            label = stringResource(R.string.home_overview_switching_primary_action),
            enabled = false,
            disabledStateDescription = stringResource(R.string.home_overview_status_action_disabled),
        ),
        secondaryActions = listOf(
            HomeOverviewSecondaryAction(
                id = PREVIEW_ACTION_VIEW_FOCUS,
                label = stringResource(R.string.home_overview_secondary_view_focus),
                supportingText = stringResource(R.string.home_overview_secondary_view_focus_supporting),
                icon = PerfIcon.Mindful,
                onClickLabel = stringResource(R.string.home_overview_secondary_view_focus_label),
            ),
            HomeOverviewSecondaryAction(
                id = PREVIEW_ACTION_RUNTIME_PROGRESS,
                label = stringResource(R.string.home_overview_secondary_runtime_progress),
                supportingText = stringResource(R.string.home_overview_secondary_runtime_progress_supporting),
                icon = PerfIcon.RocketLaunch,
                onClickLabel = stringResource(R.string.home_overview_open_runtime_details),
            ),
        ),
        todayBriefing = HomeTodayBriefingUiState.Ready(
            requestCount = 1,
            cancelledCount = 0,
            shownBlockCount = 2,
        ),
    )

    @Composable
    fun emptyTodayData(): HomeOverviewUiState = HomeOverviewUiState(
        statusTone = HomeOverviewStatusTone.Ready,
        statusBadge = stringResource(R.string.home_overview_status_badge_ready),
        statusTitle = stringResource(R.string.home_overview_ready_title),
        statusDescription = stringResource(R.string.home_overview_ready_description_a11y),
        primaryAction = HomeOverviewPrimaryAction(
            label = stringResource(R.string.home_overview_ready_primary_action_focus),
            enabled = true,
            onClickLabel = stringResource(R.string.home_overview_ready_primary_action_focus_label),
        ),
        secondaryActions = listOf(
            HomeOverviewSecondaryAction(
                id = PREVIEW_ACTION_MANAGE_RULES,
                label = stringResource(R.string.home_overview_secondary_manage_rules),
                supportingText = stringResource(R.string.home_overview_secondary_manage_rules_supporting),
                icon = PerfIcon.Mindful,
                onClickLabel = stringResource(R.string.home_overview_secondary_manage_rules_label),
            ),
        ),
        todayBriefing = HomeTodayBriefingUiState.Ready(
            requestCount = 0,
            cancelledCount = 0,
            shownBlockCount = 0,
        ),
    )

    @Composable
    fun statsQueryFailed(): HomeOverviewUiState = HomeOverviewUiState(
        statusTone = HomeOverviewStatusTone.Ready,
        statusBadge = stringResource(R.string.home_overview_status_badge_ready),
        statusTitle = stringResource(R.string.home_overview_ready_title),
        statusDescription = stringResource(R.string.home_overview_ready_description_a11y),
        primaryAction = HomeOverviewPrimaryAction(
            label = stringResource(R.string.home_overview_ready_primary_action_focus),
            enabled = true,
            onClickLabel = stringResource(R.string.home_overview_ready_primary_action_focus_label),
        ),
        secondaryActions = listOf(
            HomeOverviewSecondaryAction(
                id = PREVIEW_ACTION_MANAGE_RULES,
                label = stringResource(R.string.home_overview_secondary_manage_rules),
                supportingText = stringResource(R.string.home_overview_secondary_manage_rules_supporting),
                icon = PerfIcon.Mindful,
                onClickLabel = stringResource(R.string.home_overview_secondary_manage_rules_label),
            ),
        ),
        todayBriefing = HomeTodayBriefingUiState.Error,
    )
}

@Composable
private fun HomeOverviewPreviewFrame(
    state: HomeOverviewUiState,
) {
    AppTheme {
        val scrollState = rememberScrollState()
        val collapseRangePx = with(LocalDensity.current) { 56.dp.toPx() }
        val collapseFraction = {
            (scrollState.value.toFloat() / collapseRangePx).coerceIn(0f, 1f)
        }
        LiquidGlassScaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                HomeOverviewPreviewTopBar(
                    inlineTitleAlpha = collapseFraction,
                    onOpenRuntimeDetails = {},
                )
            },
            bottomBar = {
                HomeOverviewPreviewBottomBar(selectedIndex = 0)
            },
        ) { contentPadding ->
            HomeOverviewContent(
                state = state,
                actions = HomeOverviewActions(),
                scrollState = scrollState,
                contentPadding = contentPadding,
                largeTitleCollapse = collapseFraction,
            )
        }
    }
}

@Composable
private fun HomeOverviewPreviewTopBar(
    inlineTitleAlpha: () -> Float,
    onOpenRuntimeDetails: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassScrollEdge(
            fromTop = true,
            height = TopAppBarDefaults.TopAppBarExpandedHeight + 10.dp,
            intensity = 0.35f,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
            title = {
                val titleAlpha = inlineTitleAlpha().coerceIn(0f, 1f)
                if (titleAlpha > 0.01f) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            alpha = if (titleAlpha < 0.999f) titleAlpha else 1f
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.i18n_home_home),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            actions = {
                Row(
                    modifier = Modifier.padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HomeRuntimeDetailsActionPill(onClick = onOpenRuntimeDetails)
                }
            },
        )
    }
}

@Composable
private fun HomeOverviewPreviewBottomBar(
    selectedIndex: Int,
) {
    val items = BottomNavItem.allSubObjects
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidGlassScrollEdge(
            fromTop = false,
            height = 90.dp,
            intensity = 0.92f,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        LiquidGlassContainer(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 10.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(62.dp),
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
                    .padding(5.dp),
            ) {
                val tabWidth = maxWidth / items.size
                Box(
                    modifier = Modifier
                        .offset(x = tabWidth * selectedIndex)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            if (a11y.reduceTransparency) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                palette.nestedOnGlassSelectedFill
                            },
                        )
                        .border(
                            border = BorderStroke(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.9f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                            shape = CircleShape,
                        ),
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        val contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .semantics { selected = isSelected }
                                .clickable(role = Role.Tab, onClick = {}),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            PerfIcon(
                                imageVector = if (isSelected) item.selectedIcon else item.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp),
                            )
                            BasicText(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = { contentColor },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "1. 需要授权",
    group = "Home Overview Step 0",
    widthDp = 360,
    heightDp = 800,
    locale = "zh",
    showBackground = true,
)
@Composable
private fun HomeOverviewNeedsAuthorizationPreview() {
    HomeOverviewPreviewFrame(state = HomeOverviewPreviewFixtures.needsAuthorization())
}

@Preview(
    name = "2. 日常使用",
    group = "Home Overview Step 0",
    widthDp = 360,
    heightDp = 800,
    locale = "zh",
    showBackground = true,
)
@Composable
private fun HomeOverviewDailyUsePreview() {
    HomeOverviewPreviewFrame(state = HomeOverviewPreviewFixtures.dailyUse())
}

@Preview(
    name = "3. 专注期间缺少悬浮窗",
    group = "Home Overview Step 0",
    widthDp = 360,
    heightDp = 800,
    locale = "zh",
    showBackground = true,
)
@Composable
private fun HomeOverviewFocusMissingOverlayPreview() {
    HomeOverviewPreviewFrame(state = HomeOverviewPreviewFixtures.focusMissingOverlay())
}

@Preview(
    name = "4. 运行模式切换中",
    group = "Home Overview Step 0",
    widthDp = 360,
    heightDp = 800,
    locale = "zh",
    showBackground = true,
)
@Composable
private fun HomeOverviewModeSwitchingPreview() {
    HomeOverviewPreviewFrame(state = HomeOverviewPreviewFixtures.modeSwitching())
}

@Preview(
    name = "5. 今日空数据",
    group = "Home Overview Step 0",
    widthDp = 360,
    heightDp = 800,
    locale = "zh",
    showBackground = true,
)
@Composable
private fun HomeOverviewEmptyDataPreview() {
    HomeOverviewPreviewFrame(state = HomeOverviewPreviewFixtures.emptyTodayData())
}

@Preview(
    name = "6. 统计查询失败",
    group = "Home Overview Step 0",
    widthDp = 360,
    heightDp = 800,
    locale = "zh",
    showBackground = true,
)
@Composable
private fun HomeOverviewQueryFailedPreview() {
    HomeOverviewPreviewFrame(state = HomeOverviewPreviewFixtures.statsQueryFailed())
}
