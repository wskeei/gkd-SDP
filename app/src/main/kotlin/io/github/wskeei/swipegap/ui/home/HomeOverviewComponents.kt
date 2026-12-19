package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassGeometry
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors

@Immutable
enum class HomeOverviewStatusTone {
    Checking,
    Switching,
    ActionRequired,
    Attention,
    Ready,
}

@Immutable
data class HomeOverviewPrimaryAction(
    val label: String,
    val enabled: Boolean = true,
    val onClickLabel: String? = null,
    val disabledStateDescription: String? = null,
)

@Immutable
data class HomeOverviewSecondaryAction(
    val id: String,
    val label: String,
    val supportingText: String? = null,
    val icon: ImageVector,
    val onClickLabel: String? = null,
)

@Immutable
sealed interface HomeTodayBriefingUiState {
    data object Hidden : HomeTodayBriefingUiState

    data object Loading : HomeTodayBriefingUiState

    @Immutable
    data class Ready(
        val requestCount: Int,
        val cancelledCount: Int,
        val shownBlockCount: Int,
        val showEmptyHint: Boolean =
            requestCount == 0 && cancelledCount == 0 && shownBlockCount == 0,
    ) : HomeTodayBriefingUiState

    data object Error : HomeTodayBriefingUiState
}

@Immutable
data class HomeOverviewUiState(
    val statusTone: HomeOverviewStatusTone,
    val statusBadge: String,
    val statusTitle: String,
    val statusDescription: String,
    val primaryAction: HomeOverviewPrimaryAction,
    val statusNotice: String? = null,
    val secondaryActions: List<HomeOverviewSecondaryAction> = emptyList(),
    val todayBriefing: HomeTodayBriefingUiState = HomeTodayBriefingUiState.Hidden,
)

@Immutable
data class HomeOverviewActions(
    val onOpenRuntimeDetails: () -> Unit = {},
    val onPrimaryActionClick: () -> Unit = {},
    val onSecondaryActionClick: (String) -> Unit = {},
    val onOpenTodayAnalytics: () -> Unit = {},
    val onRetryTodayBriefing: () -> Unit = {},
)

private val AttentionLightContainer = Color(0xFFFFF4E0)
private val AttentionLightContent = Color(0xFF7A4100)
private val AttentionDarkContainer = Color(0xFF3A280A)
private val AttentionDarkContent = Color(0xFFFFD08A)

/**
 * Top-bar floating Liquid Glass capsule button for opening Runtime Details.
 * Keeps a compact visual capsule while guaranteeing a >= 48 dp touch target.
 */
@Composable
fun HomeRuntimeDetailsActionPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.home_overview_runtime_details)
    val clickLabel = stringResource(R.string.home_overview_open_runtime_details)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = clickLabel,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassContainer(
            modifier = Modifier.heightIn(min = 36.dp),
            shape = CircleShape,
            variant = LiquidGlassPolicy.GlassVariant.Regular,
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
            elevation = 6.dp,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Pure presentation content for the redesigned Home ("current status & next step") screen.
 * Keeps a fixed top-to-bottom reading order so async briefing updates never move the primary CTA:
 * 1. Collapsible page title
 * 2. Primary status hero unit (status badge, title, description, single emphasized button, optional notice)
 * 3. Secondary actions (contextual links, e.g., Manage rules -> Pause / View current focus / Other issues)
 * 4. Today's briefing (only when readable or in explicit loading/error state; never shows zeros on error)
 */
@Composable
fun HomeOverviewContent(
    state: HomeOverviewUiState,
    actions: HomeOverviewActions,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(),
    largeTitleCollapse: () -> Float = { 0f },
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(
                top = contentPadding.calculateTopPadding() + 4.dp,
                start = itemHorizontalPadding,
                end = itemHorizontalPadding,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.liquidGlassContentWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LiquidGlassLargeTitle(
                title = stringResource(R.string.i18n_home_home),
                collapseFraction = largeTitleCollapse,
            )

            HomeStatusHeroCard(
                tone = state.statusTone,
                badge = state.statusBadge,
                title = state.statusTitle,
                description = state.statusDescription,
                primaryAction = state.primaryAction,
                statusNotice = state.statusNotice,
                onPrimaryActionClick = actions.onPrimaryActionClick,
            )

            if (state.secondaryActions.isNotEmpty()) {
                HomeSecondaryActionsCard(
                    items = state.secondaryActions,
                    onItemClick = actions.onSecondaryActionClick,
                )
            }

            if (state.todayBriefing !is HomeTodayBriefingUiState.Hidden) {
                HomeTodayBriefingCard(
                    briefing = state.todayBriefing,
                    onOpenTodayAnalytics = actions.onOpenTodayAnalytics,
                    onRetry = actions.onRetryTodayBriefing,
                )
            }

            Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
        }
    }
}

@Composable
fun HomeStatusHeroCard(
    tone: HomeOverviewStatusTone,
    badge: String,
    title: String,
    description: String,
    primaryAction: HomeOverviewPrimaryAction,
    statusNotice: String?,
    onPrimaryActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeStatusBadge(tone = tone, text = badge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            val buttonContainerColor = if (primaryAction.enabled) {
                cs.primary
            } else {
                cs.surfaceContainerHighest
            }
            val buttonContentColor = if (primaryAction.enabled) {
                cs.onPrimary
            } else {
                cs.onSurfaceVariant
            }

            LiquidGlassButton(
                onClick = onPrimaryActionClick,
                enabled = primaryAction.enabled,
                containerColor = buttonContainerColor,
                contentColor = buttonContentColor,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics {
                        if (primaryAction.onClickLabel != null && primaryAction.enabled) {
                            onClick(label = primaryAction.onClickLabel, action = null)
                        }
                        if (!primaryAction.enabled && primaryAction.disabledStateDescription != null) {
                            stateDescription = primaryAction.disabledStateDescription
                        }
                    },
            ) {
                Text(
                    text = primaryAction.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }

            if (!statusNotice.isNullOrBlank()) {
                val innerShape = LiquidGlassGeometry.concentricShape(
                    outerRadius = LiquidGlassShapes.CardRadius,
                    insetPadding = 20.dp,
                )
                Surface(
                    shape = innerShape,
                    color = cs.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Info,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                            contentDescription = null,
                        )
                        Text(
                            text = statusNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeStatusBadge(
    tone: HomeOverviewStatusTone,
    text: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val (container, content, icon) = when (tone) {
        HomeOverviewStatusTone.ActionRequired -> Triple(
            cs.errorContainer,
            cs.onErrorContainer,
            PerfIcon.WarningAmber,
        )

        HomeOverviewStatusTone.Attention -> Triple(
            if (isDark) AttentionDarkContainer else AttentionLightContainer,
            if (isDark) AttentionDarkContent else AttentionLightContent,
            PerfIcon.WarningAmber,
        )

        HomeOverviewStatusTone.Switching,
        HomeOverviewStatusTone.Checking -> Triple(
            cs.surfaceContainerHighest,
            cs.onSurfaceVariant,
            PerfIcon.Autorenew,
        )

        // Avoid green "all rules guaranteed" indicator; use restrained primary tint for readiness.
        HomeOverviewStatusTone.Ready -> Triple(
            cs.primaryContainer,
            cs.onPrimaryContainer,
            PerfIcon.VerifiedUser,
        )
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = content,
            modifier = Modifier.size(15.dp),
            contentDescription = null,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = content,
        )
    }
}

@Composable
fun HomeSecondaryActionsCard(
    items: List<HomeOverviewSecondaryAction>,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
                HomeSecondaryActionRow(
                    item = item,
                    onClick = { onItemClick(item.id) },
                )
            }
        }
    }
}

@Composable
private fun HomeSecondaryActionRow(
    item: HomeOverviewSecondaryAction,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = item.onClickLabel,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = item.icon,
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
            if (!item.supportingText.isNullOrBlank()) {
                Text(
                    text = item.supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
    }
}

@Composable
fun HomeTodayBriefingCard(
    briefing: HomeTodayBriefingUiState,
    onOpenTodayAnalytics: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    when (briefing) {
        HomeTodayBriefingUiState.Hidden -> Unit

        HomeTodayBriefingUiState.Loading -> {
            val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
            Card(
                modifier = modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (reduceMotion) {
                        PerfIcon(
                            imageVector = PerfIcon.Schedule,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                            contentDescription = null,
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = stringResource(R.string.home_overview_briefing_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        is HomeTodayBriefingUiState.Ready -> {
            val openLabel = stringResource(R.string.home_overview_briefing_open_today_analytics)
            val emptyHint = if (briefing.showEmptyHint) {
                stringResource(R.string.home_overview_briefing_empty_hint)
            } else {
                null
            }
            val a11ySummary = buildString {
                append(
                    stringResource(
                        R.string.home_overview_briefing_a11y_summary,
                        briefing.requestCount,
                        briefing.cancelledCount,
                        briefing.shownBlockCount,
                    ),
                )
                if (emptyHint != null) {
                    append(' ')
                    append(emptyHint)
                }
            }
            Card(
                modifier = modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        onClick(label = openLabel, action = null)
                    },
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
                onClick = onOpenTodayAnalytics,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clearAndSetSemantics {
                            contentDescription = a11ySummary
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_overview_briefing_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                R.string.home_overview_briefing_counts,
                                briefing.requestCount,
                                briefing.cancelledCount,
                                briefing.shownBlockCount,
                            ),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                        )
                        if (emptyHint != null) {
                            Text(
                                text = emptyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                        contentDescription = null,
                    )
                }
            }
        }

        HomeTodayBriefingUiState.Error -> {
            val isDark = LocalDarkTheme.current
            val warningTint = if (isDark) AttentionDarkContent else AttentionLightContent
            val retryClickLabel = stringResource(R.string.home_overview_briefing_retry_label)
            Card(
                modifier = modifier.fillMaxWidth(),
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.WarningAmber,
                                tint = warningTint,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                            Text(
                                text = stringResource(R.string.home_overview_briefing_error_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_overview_briefing_error_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    LiquidGlassTonalButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                onClick(label = retryClickLabel, action = null)
                            },
                    ) {
                        Text(
                            text = stringResource(R.string.home_overview_briefing_retry),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
