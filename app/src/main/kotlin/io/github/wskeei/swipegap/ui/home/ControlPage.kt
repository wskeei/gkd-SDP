package io.github.wskeei.swipegap.ui.home

import androidx.compose.ui.platform.LocalResources
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.a11y.UsageGuardEngine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.permission.appOpsRestrictedFlow
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.writeSecureSettingsState
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.service.ActivityService
import io.github.wskeei.swipegap.service.StatusService
import io.github.wskeei.swipegap.service.a11yPartDisabledFlow
import io.github.wskeei.swipegap.service.requestStartOrRepairAutomatorService
import io.github.wskeei.swipegap.service.switchAutomatorService
import io.github.wskeei.swipegap.service.topAppIdFlow
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.store.actualA11yScopeAppList
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.ActionLogRoute
import io.github.wskeei.swipegap.ui.ActivityLogRoute
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.AppConfigRoute
import io.github.wskeei.swipegap.ui.AppInstallMonitorRoute
import io.github.wskeei.swipegap.ui.AppOpsAllowRoute
import io.github.wskeei.swipegap.ui.AuthA11yRoute
import io.github.wskeei.swipegap.ui.FocusModeRoute
import io.github.wskeei.swipegap.ui.UrlBlockRoute
import io.github.wskeei.swipegap.ui.UsageGuardRoute
import io.github.wskeei.swipegap.ui.component.GroupNameText
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.textSize
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassGeometry
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.itemVerticalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.HomeA11yServiceTogglePolicy
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.latestRecordDescFlow
import io.github.wskeei.swipegap.util.latestRecordFlow
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers

@Composable
fun useControlPage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val context = LocalActivity.current as MainActivity
    val localContext = LocalContext.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    val languageTags = homeResources.configuration.locales.toLanguageTags()
    LaunchedEffect(languageTags, vm) { vm.onLanguageChanged(languageTags) }
    var showA11yDisableInfoDialog by rememberSaveable { mutableStateOf(false) }
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)
    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Control) {
                scrollKey.intValue++
            }
        }
    }

    val largeTitleCollapse by rememberHomeTitleCollapse { scrollState.value.toFloat() }

    return ScaffoldExt(
        navItem = BottomNavItem.Control,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    PerfIconButton(
                        imageVector = PerfIcon.RocketLaunch,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_operating_mode),
                        contentDescription = homeResources.getString(R.string.i18n_home_operating_mode),
                        onClick = throttle {
                            mainVm.navigatePage(AuthA11yRoute)
                        },
                    )
                },
            )
        },
    ) { contentPadding ->
        val store by storeFlow.collectAsState()
        val a11yRunning by A11yService.isRunning.collectAsState()
        val uiAutomation by uiAutomationFlow.collectAsState()
        val manageRunning by StatusService.isRunning.collectAsState()
        val writeSecureSettings by writeSecureSettingsState.stateFlow.collectAsState()
        val a11yServiceEnabled by mainVm.a11yServiceEnabledFlow.collectAsState()
        val a11yPartDisabled by a11yPartDisabledFlow.collectAsState()
        val shizukuContext by shizukuContextFlow.collectAsState()
        val appOpsRestricted by appOpsRestrictedFlow.collectAsState()
        val runtime by sdpRuntimeFeatureCoordinator.statusFlow.collectAsState()
        val overlayPermission by canDrawOverlaysState.stateFlow.collectAsState()
        val topAppId by topAppIdFlow.collectAsState()

        val focusModeActive by FocusModeEngine.isActiveFlow.collectAsState()
        val focusRules by FocusModeEngine.enabledRulesFlow.collectAsState()
        val appBlockerRules by AppBlockerEngine.enabledRulesFlow.collectAsState()
        val appBlockerGroups by AppBlockerEngine.enabledGroupsFlow.collectAsState()
        val urlBlockerEnabled by UrlBlockerEngine.enabledFlow.collectAsState()
        val usageGuardProfiles by UsageGuardEngine.appProfilesFlow.collectAsState()
        val activityServiceRunning by ActivityService.isRunning.collectAsState()

        val todayState by vm.todayDashboardSnapshotFlow.collectAsState()
        val palette = rememberAnalyticsPalette()

        val useA11yBranch = store.useA11y || actualA11yScopeAppList.contains(topAppId)
        val serviceRunning = if (useA11yBranch) a11yRunning else uiAutomation != null

        val runtimeReadiness = SelfControlRuntimeReadiness.evaluate(
            mode = runtime.mode,
            connected = runtime.connected,
            switching = runtime.switching,
            overlayPermission = overlayPermission,
        )

        val serviceSubtitle = if (useA11yBranch) {
            when {
                a11yRunning -> homeResources.getString(R.string.i18n_home_accessibility_service_running)
                a11yServiceEnabled -> homeResources.getString(R.string.i18n_home_accessibility_service_error)
                writeSecureSettings && store.enableAutomator && a11yPartDisabled -> homeResources.getString(R.string.i18n_home_accessibility_paused_for_selected_apps)
                writeSecureSettings -> homeResources.getString(R.string.i18n_home_accessibility_off)
                else -> homeResources.getString(R.string.i18n_home_accessibility_permission_not_granted)
            }
        } else {
            when {
                uiAutomation != null -> homeResources.getString(R.string.i18n_home_automation_running)
                !shizukuContext.ok -> homeResources.getString(R.string.i18n_home_automation_permission_not_granted)
                store.enableAutomator && a11yPartDisabled -> homeResources.getString(R.string.i18n_home_automation_paused_for_selected_apps)
                else -> homeResources.getString(R.string.i18n_home_automation_off)
            }
        }

        val onServiceCheckedChange: (Boolean) -> Unit = if (useA11yBranch) {
            { newEnabled ->
                when (HomeA11yServiceTogglePolicy.action(newEnabled, writeSecureSettings)) {
                    HomeA11yServiceTogglePolicy.Action.OPEN_AUTHORIZATION -> {
                        mainVm.navigatePage(AuthA11yRoute)
                    }

                    HomeA11yServiceTogglePolicy.Action.START_OR_REPAIR -> {
                        requestStartOrRepairAutomatorService()
                    }

                    HomeA11yServiceTogglePolicy.Action.EXPLAIN_SYSTEM_SETTINGS -> {
                        showA11yDisableInfoDialog = true
                    }
                }
            }
        } else {
            vm.viewModelScope.launchAsFn(Dispatchers.IO) { newEnabled ->
                if (newEnabled) {
                    mainVm.guardShizukuContext()
                }
                switchAutomatorService()
            }
        }

        Box(
            modifier = Modifier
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidGlassLargeTitle(
                    title = stringResource(R.string.app_name),
                    collapseFraction = { largeTitleCollapse },
                )
            // 0. Conditional Alerts
            if (appOpsRestricted) {
                HomeAlertCard(
                    title = homeResources.getString(R.string.i18n_home_restricted_settings_detected_allow_them_to_continue),
                    isError = true,
                    onClickLabel = homeResources.getString(R.string.i18n_home_open_restricted_settings_help),
                    onClick = { mainVm.navigatePage(AppOpsAllowRoute) },
                )
            }
            if (runtimeReadiness.issue == SelfControlRuntimeReadiness.Issue.OverlayPermissionMissing) {
                HomeAlertCard(
                    title = homeResources.getString(R.string.i18n_home_overlay_permission_is_missing_requests_and_blocking),
                    isError = false,
                    onClickLabel = homeResources.getString(R.string.i18n_home_open_overlay_permission_settings),
                    onClick = {
                        localContext.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${localContext.packageName}"),
                            ),
                        )
                    },
                )
            }

            // 1. Core Service Switches (Retained first-class controls)
            HomeSwitchCard(
                imageVector = PerfIcon.Memory,
                title = homeResources.getString(R.string.i18n_home_service_status),
                subtitle = serviceSubtitle,
                checked = serviceRunning,
                emphasizeActive = true,
                onCheckedChange = onServiceCheckedChange,
            )

            HomeSwitchCard(
                imageVector = PerfIcon.Notifications,
                title = homeResources.getString(R.string.i18n_home_persistent_notification),
                subtitle = homeResources.getString(R.string.i18n_home_show_service_status_and_statistics),
                checked = manageRunning && store.enableStatusService,
                emphasizeActive = false,
                onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> { enabled ->
                    if (enabled) {
                        StatusService.requestStart(context)
                    } else if (store.accessibilityGuardEnabled) {
                        toast(homeResources.getString(R.string.i18n_home_turn_off_accessibility_protection_first))
                    } else {
                        StatusService.stop()
                        storeFlow.value = store.copy(enableStatusService = false)
                    }
                },
            )

            // 2. Today's Core Data Snapshot (Taps straight into Analytics tab)
            val todaySnapshot = (todayState as? DashboardState.Ready)?.snapshot
            TodaySnapshotSection(
                state = todayState,
                palette = palette,
                onOpenAnalytics = { mainVm.handleClickTab(BottomNavItem.Analytics) },
                onRetry = {
                    vm.retryDashboard(io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range.Today)
                },
            )

            // 3. Core Protection Capabilities (2x2 clean grid)
            CoreCapabilitiesSection(
                usageGuardEnabled = store.usageGuardEnabled,
                usageGuardScopeMode = store.usageGuardScopeMode,
                usageGuardProtectedCount = usageGuardProfiles.count { it.selectedTarget },
                focusModeActive = focusModeActive,
                focusRuleCount = focusRules.size,
                appBlockerRuleCount = appBlockerRules.size,
                appBlockerGroupCount = appBlockerGroups.size,
                urlBlockerEnabled = urlBlockerEnabled,
                palette = palette,
                onOpenUsageGuard = { mainVm.navigatePage(UsageGuardRoute) },
                onOpenFocusMode = { mainVm.navigatePage(FocusModeRoute) },
                onOpenAppBlocker = { mainVm.navigatePage(AppBlockerRoute) },
                onOpenUrlBlocker = { mainVm.navigatePage(UrlBlockRoute) },
            )

            // 4. Protection Management & Logs (Apple HIG inset grouped list)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GroupedNavRow(
                        icon = PerfIcon.Lock,
                        title = homeResources.getString(R.string.i18n_home_locks_and_protection),
                        subtitle = homeResources.getString(R.string.i18n_home_rule_locking_accessibility_protection_and_automatic_recovery),
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_self_control_settings),
                        onClick = { mainVm.openPauseTab() },
                    )
                    RowDivider()
                    GroupedNavRow(
                        icon = PerfIcon.History,
                        title = homeResources.getString(R.string.i18n_home_rule_activity),
                        subtitle = homeResources.getString(R.string.i18n_home_find_and_disable_rules_that_triggered_unexpectedly),
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_rule_activity),
                        onClick = { mainVm.navigatePage(ActionLogRoute()) },
                    )
                    RowDivider()
                    val installCount = todaySnapshot?.heroMetrics?.installEventCount
                    GroupedNavRow(
                        icon = PerfIcon.Android,
                        title = homeResources.getString(R.string.i18n_home_app_install_history),
                        subtitle = when {
                            todaySnapshot == null -> "—"
                            installCount == null -> homeResources.getString(R.string.i18n_home_optional_data_unavailable)
                            installCount > 0 -> homeResources.getString(R.string.i18n_home_installs_and_removals_today, installCount.toString())
                            else -> homeResources.getString(R.string.i18n_home_view_installs_and_removals_from_the_last)
                        },
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_app_install_history),
                        onClick = { mainVm.navigatePage(AppInstallMonitorRoute) },
                    )
                    if (activityServiceRunning) {
                        RowDivider()
                        GroupedNavRow(
                            icon = PerfIcon.Layers,
                            title = homeResources.getString(R.string.i18n_home_screen_history),
                            subtitle = homeResources.getString(R.string.i18n_home_record_the_apps_and_screens_you_open),
                            onClickLabel = homeResources.getString(R.string.i18n_home_open_screen_history),
                            onClick = { mainVm.navigatePage(ActivityLogRoute) },
                        )
                    }
                }
            }

            // 5. Compact Subscriptions & Latest Trigger Card
            SubscriptionStatusCard(vm = vm)

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }

        if (showA11yDisableInfoDialog) {
            LiquidGlassAlertDialog(
                onDismissRequest = { showA11yDisableInfoDialog = false },
                title = { Text(homeResources.getString(R.string.i18n_home_cannot_turn_off_accessibility_here)) },
                text = {
                    Text(homeResources.getString(R.string.i18n_home_to_prevent_accidental_changes_use_android_accessibility))
                },
                confirmButton = {
                    TextButton(onClick = { showA11yDisableInfoDialog = false }) {
                        Text(homeResources.getString(R.string.i18n_home_got_it))
                    }
                },
            )
        }
    }
}

@Composable
private fun HomeAlertCard(
    title: String,
    isError: Boolean,
    onClickLabel: String,
    onClick: () -> Unit,
) {
    val container = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val content = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.onClick(label = onClickLabel, action = null)
            },
        shape = LiquidGlassShapes.Tile,
        colors = CardDefaults.cardColors(containerColor = container),
        border = liquidGlassContentBorder(),
        onClick = throttle(fn = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PerfIcon(
                imageVector = PerfIcon.WarningAmber,
                tint = content,
                contentDescription = null,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = content,
                modifier = Modifier.weight(1f),
            )
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = content,
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun HomeSwitchCard(
    imageVector: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    emphasizeActive: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val homeResources = LocalResources.current
    val onClick = throttle { onCheckedChange(!checked) }
    val activeAccentBadge = emphasizeActive && checked
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.onClick(label = homeResources.getString(R.string.i18n_home_toggle, title), action = null)
            },
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(itemVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PerfIcon(
                imageVector = imageVector,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (activeAccentBadge) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    )
                    .padding(8.dp)
                    .size(22.dp),
                tint = if (activeAccentBadge) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(itemHorizontalPadding))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            PerfSwitch(
                checked = checked,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
private fun TodaySnapshotSection(
    state: DashboardState,
    palette: AnalyticsPalette,
    onOpenAnalytics: () -> Unit,
    onRetry: () -> Unit,
) {
    val homeResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = homeResources.getString(R.string.i18n_home_today),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = homeResources.getString(R.string.i18n_home_open_analytics), onClick = throttle(fn = onOpenAnalytics))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_detailed_analytics),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null,
                )
            }
        }

        if (state !is DashboardState.Ready) {
            DashboardStatus(state = state, retry = onRetry)
            return@Column
        }

        val m = state.snapshot.heroMetrics
        val blocksCard: @Composable (Modifier) -> Unit = { cardModifier ->
            AnalyticsKpiCard(
                title = homeResources.getString(R.string.i18n_home_blocks_alt),
                value = "${m.interceptCount}",
                unit = homeResources.getString(R.string.i18n_home_occurrences),
                supporting = when {
                    m.autoActionCount == null -> homeResources.getString(R.string.i18n_home_optional_data_unavailable)
                    m.autoActionCount > 0 -> homeResources.getString(R.string.i18n_home_automatic_actions_alt, m.autoActionCount.toString())
                    else -> homeResources.getString(R.string.i18n_home_blocks_today)
                },
                accent = palette.intercept,
                modifier = cardModifier,
            )
        }
        val cancelledCard: @Composable (Modifier) -> Unit = { cardModifier ->
            AnalyticsKpiCard(
                title = homeResources.getString(R.string.i18n_home_times_you_stepped_away),
                value = "${m.resistedCount}",
                unit = homeResources.getString(R.string.i18n_home_occurrences),
                supporting = if (m.resistRateText != "—") {
                    homeResources.getString(R.string.i18n_home_abandonment_rate, m.resistRateText)
                } else {
                    homeResources.getString(R.string.i18n_home_chose_not_to_open_the_app)
                },
                accent = palette.resist,
                modifier = cardModifier,
            )
        }
        val requestCard: @Composable (Modifier) -> Unit = { cardModifier ->
            AnalyticsKpiCard(
                title = HomePhrase.REQUESTS.text(),
                value = "${m.requestCount}",
                unit = homeResources.getString(R.string.i18n_home_occurrences),
                supporting = homeResources.getString(R.string.i18n_home_total_requested_min, m.totalRequestedMinutes.toString()),
                accent = palette.request,
                modifier = cardModifier,
            )
        }
        val ratioCard: @Composable (Modifier) -> Unit = { cardModifier ->
            AnalyticsKpiCard(
                title = homeResources.getString(R.string.i18n_home_average_interval_to_use_ratio),
                value = m.averageRatioText,
                unit = null,
                supporting = if (m.averageGapText != "—") {
                    homeResources.getString(R.string.i18n_home_average_interval, m.averageGapText)
                } else {
                    homeResources.getString(R.string.i18n_home_time_without_use_duration)
                },
                accent = palette.ratio,
                modifier = cardModifier,
            )
        }

        if (fontScale >= 1.65f) {
            blocksCard(Modifier.fillMaxWidth())
            cancelledCard(Modifier.fillMaxWidth())
            requestCard(Modifier.fillMaxWidth())
            ratioCard(Modifier.fillMaxWidth())
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                blocksCard(Modifier.weight(1f).fillMaxHeight())
                cancelledCard(Modifier.weight(1f).fillMaxHeight())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                requestCard(Modifier.weight(1f).fillMaxHeight())
                ratioCard(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun CoreCapabilitiesSection(
    usageGuardEnabled: Boolean,
    usageGuardScopeMode: Int,
    usageGuardProtectedCount: Int,
    focusModeActive: Boolean,
    focusRuleCount: Int,
    appBlockerRuleCount: Int,
    appBlockerGroupCount: Int,
    urlBlockerEnabled: Boolean,
    palette: AnalyticsPalette,
    onOpenUsageGuard: () -> Unit,
    onOpenFocusMode: () -> Unit,
    onOpenAppBlocker: () -> Unit,
    onOpenUrlBlocker: () -> Unit,
) {
    val homeResources = LocalResources.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = homeResources.getString(R.string.i18n_home_core_features),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        val usageStatus = when {
            !usageGuardEnabled -> homeResources.getString(R.string.i18n_home_off)
            usageGuardScopeMode == UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST -> homeResources.getString(R.string.i18n_home_active_globally)
            else -> homeResources.getString(R.string.i18n_home_protected_apps, usageGuardProtectedCount.toString())
        }
        val focusStatus = when {
            focusModeActive -> homeResources.getString(R.string.i18n_home_focus_active)
            focusRuleCount > 0 -> homeResources.getString(R.string.i18n_home_scheduled_rules, focusRuleCount.toString())
            else -> homeResources.getString(R.string.i18n_home_off)
        }
        val appBlockerActive = appBlockerRuleCount > 0 || appBlockerGroupCount > 0
        val appBlockerStatus = if (appBlockerActive) {
            homeResources.getString(R.string.i18n_home_rules_app_groups, appBlockerRuleCount.toString(), appBlockerGroupCount.toString())
        } else {
            homeResources.getString(R.string.i18n_home_no_rules_configured)
        }
        val urlBlockerStatus = if (urlBlockerEnabled) homeResources.getString(R.string.i18n_home_on) else homeResources.getString(R.string.i18n_home_off)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CapabilityCard(
                title = homeResources.getString(R.string.i18n_home_usage_requests),
                status = usageStatus,
                active = usageGuardEnabled,
                accent = palette.request,
                icon = PerfIcon.Schedule,
                onClickLabel = homeResources.getString(R.string.i18n_home_open_usage_requests),
                onClick = onOpenUsageGuard,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            CapabilityCard(
                title = homeResources.getString(R.string.i18n_home_focus_mode),
                status = focusStatus,
                active = focusModeActive,
                accent = palette.intercept,
                icon = PerfIcon.Mindful,
                onClickLabel = homeResources.getString(R.string.i18n_home_open_focus_mode),
                onClick = onOpenFocusMode,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CapabilityCard(
                title = homeResources.getString(R.string.i18n_home_app_blocking),
                status = appBlockerStatus,
                active = appBlockerActive,
                accent = palette.resist,
                icon = PerfIcon.Block,
                onClickLabel = homeResources.getString(R.string.i18n_home_open_app_blocking),
                onClick = onOpenAppBlocker,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            CapabilityCard(
                title = homeResources.getString(R.string.i18n_home_website_blocking),
                status = urlBlockerStatus,
                active = urlBlockerEnabled,
                accent = palette.warning,
                icon = PerfIcon.Layers,
                onClickLabel = homeResources.getString(R.string.i18n_home_open_website_blocking),
                onClick = onOpenUrlBlocker,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun CapabilityCard(
    title: String,
    status: String,
    active: Boolean,
    accent: Color,
    icon: ImageVector,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            this.onClick(label = onClickLabel, action = null)
        },
        shape = LiquidGlassShapes.Tile,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
        onClick = throttle(fn = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (active) accent.copy(alpha = 0.14f) else cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = icon,
                        tint = if (active) accent else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (active) accent else cs.outlineVariant),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GroupedNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClickLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.onClick(label = onClickLabel, action = null)
            }
            .clickable(onClick = throttle(fn = onClick))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PerfIcon(
            imageVector = icon,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(7.dp)
                .size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
            contentDescription = null,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}

@Composable
private fun SubscriptionStatusCard(vm: HomeVm) {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val usedSubsItemCount by vm.usedSubsItemCountFlow.collectAsState()
    val subsStatus by vm.subsStatusFlow.collectAsState()
    val latestRecordDesc by latestRecordDescFlow.collectAsState()
    val latestRecord by latestRecordFlow.collectAsState()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.AutoMode,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(7.dp)
                        .size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = homeResources.getString(R.string.i18n_home_rules_and_subscriptions),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (usedSubsItemCount > 0) {
                            homeResources.getString(R.string.i18n_home_active_subscriptions, usedSubsItemCount.toString(), subsStatus)
                        } else {
                            subsStatus
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(visible = latestRecordDesc != null) {
                val innerShape = LiquidGlassGeometry.concentricShape(
                    outerRadius = LiquidGlassShapes.CardRadius,
                    insetPadding = 16.dp,
                )
                Surface(
                    shape = innerShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(innerShape)
                        .clickable(
                            onClickLabel = homeResources.getString(R.string.i18n_home_open_the_app_rule_summary),
                            onClick = throttle {
                                latestRecord?.let {
                                    mainVm.navigatePage(
                                        AppConfigRoute(
                                            appId = it.appId,
                                            focusLog = it,
                                        ),
                                    )
                                }
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            GroupNameText(
                                modifier = Modifier.fillMaxWidth(),
                                preText = homeResources.getString(R.string.i18n_home_last_trigger),
                                isGlobal = latestRecord?.groupType == SubsConfig.GlobalGroupType,
                                text = latestRecordDesc ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            modifier = Modifier.textSize(style = MaterialTheme.typography.bodyMedium),
                            tint = MaterialTheme.colorScheme.primary,
                            contentDescription = null,
                        )
                    }
                }
            }
        }
    }
}
