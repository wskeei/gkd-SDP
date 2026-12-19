package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.ui.ActionLogRoute
import io.github.wskeei.swipegap.ui.AppConfigRoute
import io.github.wskeei.swipegap.ui.AppOpsAllowRoute
import io.github.wskeei.swipegap.ui.AuthA11yRoute
import io.github.wskeei.swipegap.ui.BlockA11yAppListRoute
import io.github.wskeei.swipegap.ui.component.FullscreenDialog
import io.github.wskeei.swipegap.ui.component.GroupNameText
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.SettingItem
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.itemVerticalPadding
import io.github.wskeei.swipegap.util.AutomatorModeOption
import io.github.wskeei.swipegap.util.latestRecordDescFlow
import io.github.wskeei.swipegap.util.latestRecordFlow
import io.github.wskeei.swipegap.util.throttle

internal data class RuntimeDetailsUiState(
    val modeLabel: String,
    val engineConnected: Boolean,
    val switching: Boolean,
    val serviceRunning: Boolean,
    val serviceSubtitle: String,
    val pausedForSelectedApps: Boolean,
    val allowlistPauseEnabled: Boolean,
    val overlayPermissionGranted: Boolean,
    val appOpsRestricted: Boolean,
    val persistentNotificationRunning: Boolean,
    val persistentNotificationEnabled: Boolean,
    val accessibilityGuardActive: Boolean,
    val otherProblems: List<HomeOverviewPolicy.Problem> = emptyList(),
    val latestRecordDesc: String? = null,
    val latestRecordIsGlobal: Boolean = false,
    val hasLatestRecord: Boolean = false,
)

internal data class RuntimeDetailsActions(
    val onDismiss: () -> Unit,
    val onOpenOperatingMode: () -> Unit,
    val onServiceCheckedChange: (Boolean) -> Unit,
    val onOpenAllowlist: () -> Unit,
    val onOpenNotificationSettings: () -> Unit,
    val onOpenNotificationPermission: () -> Unit,
    val onOpenActionLog: () -> Unit,
    val onOpenLatestTrigger: () -> Unit,
    val onOpenAppOps: () -> Unit,
    val onOpenOverlaySettings: () -> Unit,
    val onOpenPauseTab: () -> Unit,
)

/**
 * Full-screen runtime details dialog intended for invocation from [useControlPage].
 *
 * Reuses runtime [facts], [otherProblems], and action callbacks from [useControlPage] and only
 * collects latest-trigger flows while shown so the home screen does not expose app, node, or rule
 * details.
 */
@Composable
internal fun RuntimeDetailsDialog(
    facts: HomeOverviewPolicy.Facts,
    otherProblems: List<HomeOverviewPolicy.Problem>,
    engineConnected: Boolean,
    switching: Boolean,
    allowlistPauseEnabled: Boolean,
    persistentNotificationRunning: Boolean,
    persistentNotificationEnabled: Boolean,
    accessibilityGuardActive: Boolean,
    onDismissRequest: () -> Unit,
    onServiceCheckedChange: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenNotificationPermission: () -> Unit,
    onOpenPauseTab: () -> Unit,
) {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current

    val latestRecord by latestRecordFlow.collectAsState()
    val latestRecordDesc by latestRecordDescFlow.collectAsState()

    val effectiveModeLabel = (if (facts.useA11yBranch) {
        AutomatorModeOption.A11yMode
    } else {
        AutomatorModeOption.AutomationMode
    }).label

    val serviceSubtitle = when {
        switching -> homeResources.getString(R.string.home_details_switching_mode)
        facts.useA11yBranch -> when {
            facts.serviceRunning -> homeResources.getString(R.string.i18n_home_accessibility_service_running)
            facts.a11yEnabled -> homeResources.getString(R.string.i18n_home_accessibility_service_error)
            facts.paused -> homeResources.getString(R.string.i18n_home_accessibility_paused_for_selected_apps)
            facts.writeSecureSettings -> homeResources.getString(R.string.i18n_home_accessibility_off)
            else -> homeResources.getString(R.string.i18n_home_accessibility_permission_not_granted)
        }
        else -> when {
            facts.serviceRunning -> homeResources.getString(R.string.i18n_home_automation_running)
            !facts.shizukuGranted -> homeResources.getString(R.string.i18n_home_automation_permission_not_granted)
            facts.paused -> homeResources.getString(R.string.i18n_home_automation_paused_for_selected_apps)
            else -> homeResources.getString(R.string.i18n_home_automation_off)
        }
    }

    val uiState = RuntimeDetailsUiState(
        modeLabel = effectiveModeLabel,
        engineConnected = engineConnected,
        switching = switching,
        serviceRunning = facts.serviceRunning,
        serviceSubtitle = serviceSubtitle,
        pausedForSelectedApps = facts.paused,
        allowlistPauseEnabled = allowlistPauseEnabled,
        overlayPermissionGranted = facts.overlayAllowed,
        appOpsRestricted = facts.appOpsRestricted,
        persistentNotificationRunning = persistentNotificationRunning,
        persistentNotificationEnabled = persistentNotificationEnabled,
        accessibilityGuardActive = accessibilityGuardActive,
        otherProblems = otherProblems.distinct(),
        latestRecordDesc = latestRecordDesc,
        latestRecordIsGlobal = latestRecord?.groupType == SubsConfig.GlobalGroupType,
        hasLatestRecord = latestRecord != null && !latestRecordDesc.isNullOrBlank(),
    )

    val actions = RuntimeDetailsActions(
        onDismiss = onDismissRequest,
        onOpenOperatingMode = {
            onDismissRequest()
            mainVm.navigatePage(AuthA11yRoute)
        },
        onServiceCheckedChange = onServiceCheckedChange,
        onOpenAllowlist = {
            onDismissRequest()
            mainVm.navigatePage(BlockA11yAppListRoute)
        },
        onOpenNotificationPermission = onOpenNotificationPermission,
        onOpenNotificationSettings = {
            onDismissRequest()
            onOpenNotificationSettings()
        },
        onOpenActionLog = {
            onDismissRequest()
            mainVm.navigatePage(ActionLogRoute())
        },
        onOpenLatestTrigger = {
            latestRecord?.let { record ->
                onDismissRequest()
                mainVm.navigatePage(
                    AppConfigRoute(
                        appId = record.appId,
                        focusLog = record,
                    ),
                )
            }
        },
        onOpenAppOps = {
            onDismissRequest()
            mainVm.navigatePage(AppOpsAllowRoute)
        },
        onOpenOverlaySettings = onOpenOverlaySettings,
        onOpenPauseTab = {
            onDismissRequest()
            onOpenPauseTab()
        },
    )

    FullscreenDialog(onDismissRequest = onDismissRequest) {
        RuntimeDetailsDialogContent(
            state = uiState,
            actions = actions,
        )
    }
}

@Composable
internal fun RuntimeDetailsDialogContent(
    state: RuntimeDetailsUiState,
    actions: RuntimeDetailsActions,
) {
    val homeResources = LocalResources.current
    val modeSubtitle = when {
        state.switching -> homeResources.getString(R.string.home_details_mode_status_switching, state.modeLabel)
        state.engineConnected -> homeResources.getString(R.string.home_details_mode_status_connected, state.modeLabel)
        else -> homeResources.getString(R.string.home_details_mode_status_disconnected, state.modeLabel)
    }

    val distinctProblems = state.otherProblems.distinct()
    val showDirectAppOpsRow = state.appOpsRestricted && HomeOverviewPolicy.Problem.AppOps !in distinctProblems
    val showDirectOverlayRow = !state.overlayPermissionGranted && HomeOverviewPolicy.Problem.Overlay !in distinctProblems

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.Close,
                        contentDescription = homeResources.getString(R.string.i18n_home_close_dialog),
                        onClickLabel = homeResources.getString(R.string.i18n_home_close_dialog),
                        onClick = actions.onDismiss,
                    )
                },
                title = {
                    Text(text = homeResources.getString(R.string.home_details_title))
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = contentPadding.calculateTopPadding() + 4.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.liquidGlassContentWidth()) {
                LiquidGlassSectionHeader(
                    title = homeResources.getString(R.string.home_details_section_runtime),
                )
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_home_operating_mode),
                        subtitle = modeSubtitle,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_operating_mode),
                        onClick = actions.onOpenOperatingMode,
                    )

                    LiquidGlassInsetDivider()
                    val onServiceRowClick = throttle { actions.onServiceCheckedChange(!state.serviceRunning) }
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_service_status),
                        subtitle = state.serviceSubtitle,
                        checked = state.serviceRunning,
                        enabled = !state.switching,
                        onClickLabel = homeResources.getString(
                            R.string.i18n_home_toggle,
                            homeResources.getString(R.string.i18n_home_service_status),
                        ),
                        onClick = if (state.switching) null else onServiceRowClick,
                        onCheckedChange = actions.onServiceCheckedChange,
                    )

                    if (state.pausedForSelectedApps) {
                        LiquidGlassInsetDivider()
                        RuntimePauseExplanationRow(
                            title = homeResources.getString(R.string.home_details_pause_explanation_title),
                            body = homeResources.getString(R.string.home_details_pause_explanation_body),
                        )
                    }

                    if (state.pausedForSelectedApps || state.allowlistPauseEnabled) {
                        LiquidGlassInsetDivider()
                        SettingItem(
                            title = homeResources.getString(R.string.home_details_manage_pause_allowlist),
                            subtitle = homeResources.getString(R.string.home_details_manage_pause_allowlist_subtitle),
                            onClickLabel = homeResources.getString(R.string.i18n_home_open_the_accessibility_allowlist),
                            onClick = actions.onOpenAllowlist,
                        )
                    }

                    if (showDirectAppOpsRow) {
                        LiquidGlassInsetDivider()
                        RuntimeIssueRow(
                            icon = PerfIcon.WarningAmber,
                            iconTint = MaterialTheme.colorScheme.error,
                            title = homeResources.getString(R.string.home_details_issue_app_ops_title),
                            subtitle = homeResources.getString(R.string.home_details_issue_app_ops_body),
                            onClickLabel = homeResources.getString(R.string.i18n_home_open_restricted_settings_help),
                            onClick = actions.onOpenAppOps,
                        )
                    }

                    if (showDirectOverlayRow) {
                        LiquidGlassInsetDivider()
                        RuntimeIssueRow(
                            icon = PerfIcon.WarningAmber,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            title = homeResources.getString(R.string.home_details_issue_overlay_title),
                            subtitle = homeResources.getString(R.string.home_details_issue_overlay_body),
                            onClickLabel = homeResources.getString(R.string.i18n_home_open_overlay_permission_settings),
                            onClick = actions.onOpenOverlaySettings,
                        )
                    }
                }

                if (distinctProblems.isNotEmpty()) {
                    LiquidGlassSectionHeader(
                        title = homeResources.getString(R.string.home_details_section_other_issues),
                    )
                    LiquidGlassGroupedCard(
                        modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                    ) {
                        distinctProblems.forEachIndexed { index, problem ->
                            if (index > 0) {
                                LiquidGlassInsetDivider()
                            }
                            when (problem) {
                                HomeOverviewPolicy.Problem.AppOps -> RuntimeIssueRow(
                                    icon = PerfIcon.WarningAmber,
                                    iconTint = MaterialTheme.colorScheme.error,
                                    title = homeResources.getString(R.string.home_details_issue_app_ops_title),
                                    subtitle = homeResources.getString(R.string.home_details_issue_app_ops_body),
                                    onClickLabel = homeResources.getString(R.string.i18n_home_open_restricted_settings_help),
                                    onClick = actions.onOpenAppOps,
                                )

                                HomeOverviewPolicy.Problem.Overlay -> RuntimeIssueRow(
                                    icon = PerfIcon.WarningAmber,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    title = homeResources.getString(R.string.home_details_issue_overlay_title),
                                    subtitle = homeResources.getString(R.string.home_details_issue_overlay_body),
                                    onClickLabel = homeResources.getString(R.string.i18n_home_open_overlay_permission_settings),
                                    onClick = actions.onOpenOverlaySettings,
                                )

                                HomeOverviewPolicy.Problem.NotificationPermission -> RuntimeIssueRow(
                                    icon = PerfIcon.Notifications,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    title = homeResources.getString(R.string.home_details_notification_permission_title),
                                    subtitle = homeResources.getString(R.string.home_details_notification_permission_body),
                                    onClickLabel = homeResources.getString(R.string.home_details_notification_permission_action),
                                    onClick = actions.onOpenNotificationPermission,
                                )

                                HomeOverviewPolicy.Problem.Notification -> RuntimeIssueRow(
                                    icon = PerfIcon.Notifications,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    title = homeResources.getString(R.string.home_details_issue_notification_title),
                                    subtitle = homeResources.getString(R.string.home_details_issue_notification_body),
                                    onClickLabel = homeResources.getString(R.string.home_details_open_notification_settings),
                                    onClick = actions.onOpenNotificationSettings,
                                )

                                HomeOverviewPolicy.Problem.Subscription -> RuntimeIssueRow(
                                    icon = PerfIcon.WarningAmber,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    title = homeResources.getString(R.string.home_details_issue_subscription_title),
                                    subtitle = homeResources.getString(R.string.home_details_issue_subscription_body),
                                    onClickLabel = homeResources.getString(R.string.home_details_open_pause_subscriptions),
                                    onClick = actions.onOpenPauseTab,
                                )
                            }
                        }
                    }
                }

                LiquidGlassSectionHeader(
                    title = homeResources.getString(R.string.home_details_section_notification),
                )
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    val notificationSubtitle = when {
                        state.accessibilityGuardActive && state.persistentNotificationRunning -> {
                            homeResources.getString(R.string.home_details_notification_status_guard_running)
                        }
                        state.persistentNotificationRunning -> {
                            homeResources.getString(R.string.home_details_notification_status_running)
                        }
                        state.persistentNotificationEnabled || state.accessibilityGuardActive -> {
                            homeResources.getString(R.string.home_details_notification_status_not_running)
                        }
                        else -> {
                            homeResources.getString(R.string.home_details_notification_status_off)
                        }
                    }
                    SettingItem(
                        title = homeResources.getString(R.string.home_details_notification_settings_title),
                        subtitle = notificationSubtitle,
                        onClickLabel = homeResources.getString(R.string.home_details_open_notification_settings),
                        onClick = actions.onOpenNotificationSettings,
                    )
                }

                LiquidGlassSectionHeader(
                    title = homeResources.getString(R.string.home_details_section_triggers),
                )
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_home_rule_activity),
                        subtitle = homeResources.getString(R.string.i18n_home_find_and_disable_rules_that_triggered_unexpectedly),
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_rule_activity),
                        onClick = actions.onOpenActionLog,
                    )

                    LiquidGlassInsetDivider()
                    if (state.hasLatestRecord && !state.latestRecordDesc.isNullOrBlank()) {
                        LatestTriggerRow(
                            title = homeResources.getString(R.string.home_details_latest_trigger_title),
                            preText = homeResources.getString(R.string.i18n_home_last_trigger),
                            summary = state.latestRecordDesc,
                            isGlobal = state.latestRecordIsGlobal,
                            onClickLabel = homeResources.getString(R.string.i18n_home_open_the_app_rule_summary),
                            onClick = actions.onOpenLatestTrigger,
                        )
                    } else {
                        Text(
                            text = homeResources.getString(R.string.home_details_no_recent_trigger),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = itemHorizontalPadding, vertical = itemVerticalPadding),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + EmptyHeight / 2))
            }
        }
    }
}

@Composable
private fun RuntimePauseExplanationRow(
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = itemHorizontalPadding, vertical = itemVerticalPadding),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PerfIcon(
            imageVector = PerfIcon.Info,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
            contentDescription = null,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RuntimeIssueRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClickLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                this.onClick(label = onClickLabel, action = null)
            }
            .clickable(onClick = throttle(fn = onClick))
            .padding(horizontal = itemHorizontalPadding, vertical = itemVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PerfIcon(
            imageVector = icon,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            contentDescription = null,
        )
    }
}

@Composable
private fun LatestTriggerRow(
    title: String,
    preText: String,
    summary: String,
    isGlobal: Boolean,
    onClickLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                this.onClick(label = onClickLabel, action = null)
            }
            .clickable(onClick = throttle(fn = onClick))
            .padding(horizontal = itemHorizontalPadding, vertical = itemVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
            GroupNameText(
                modifier = Modifier.fillMaxWidth(),
                preText = preText,
                isGlobal = isGlobal,
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            contentDescription = null,
        )
    }
}

private val previewNoOpActions = RuntimeDetailsActions(
    onDismiss = {},
    onOpenOperatingMode = {},
    onServiceCheckedChange = {},
    onOpenAllowlist = {},
    onOpenNotificationSettings = {},
    onOpenNotificationPermission = {},
    onOpenActionLog = {},
    onOpenLatestTrigger = {},
    onOpenAppOps = {},
    onOpenOverlaySettings = {},
    onOpenPauseTab = {},
)

@Preview(showBackground = true)
@Composable
private fun RuntimeDetailsPausedAndIssuesPreview() {
    AppTheme {
        RuntimeDetailsDialogContent(
            state = RuntimeDetailsUiState(
                modeLabel = "Accessibility",
                engineConnected = false,
                switching = false,
                serviceRunning = false,
                serviceSubtitle = "Accessibility paused for selected apps",
                pausedForSelectedApps = true,
                allowlistPauseEnabled = true,
                overlayPermissionGranted = false,
                appOpsRestricted = true,
                persistentNotificationRunning = false,
                persistentNotificationEnabled = true,
                accessibilityGuardActive = false,
                otherProblems = listOf(
                    HomeOverviewPolicy.Problem.AppOps,
                    HomeOverviewPolicy.Problem.Overlay,
                    HomeOverviewPolicy.Problem.Notification,
                    HomeOverviewPolicy.Problem.Subscription,
                ),
                latestRecordDesc = "Sample App/Feed banner/Skip",
                latestRecordIsGlobal = false,
                hasLatestRecord = true,
            ),
            actions = previewNoOpActions,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RuntimeDetailsReadyEmptyTriggersPreview() {
    AppTheme {
        RuntimeDetailsDialogContent(
            state = RuntimeDetailsUiState(
                modeLabel = "Accessibility",
                engineConnected = true,
                switching = false,
                serviceRunning = true,
                serviceSubtitle = "Accessibility service running",
                pausedForSelectedApps = false,
                allowlistPauseEnabled = false,
                overlayPermissionGranted = true,
                appOpsRestricted = false,
                persistentNotificationRunning = true,
                persistentNotificationEnabled = true,
                accessibilityGuardActive = true,
                otherProblems = emptyList(),
                latestRecordDesc = null,
                latestRecordIsGlobal = false,
                hasLatestRecord = false,
            ),
            actions = previewNoOpActions,
        )
    }
}
