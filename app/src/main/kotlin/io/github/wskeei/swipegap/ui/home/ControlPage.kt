package io.github.wskeei.swipegap.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.permission.accessA11yState
import io.github.wskeei.swipegap.permission.accessRestrictedSettingsState
import io.github.wskeei.swipegap.permission.appOpsRestrictedFlow
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.permission.openNotificationPermissionSettings
import io.github.wskeei.swipegap.permission.writeSecureSettingsState
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.service.StatusService
import io.github.wskeei.swipegap.service.a11yPartDisabledFlow
import io.github.wskeei.swipegap.service.requestStartOrRepairAutomatorService
import io.github.wskeei.swipegap.service.switchAutomatorService
import io.github.wskeei.swipegap.service.topAppIdFlow
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.store.actualA11yScopeAppList
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.AppOpsAllowRoute
import io.github.wskeei.swipegap.ui.AuthA11yRoute
import io.github.wskeei.swipegap.ui.FocusModeRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.HomeA11yServiceTogglePolicy
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.subsLoadErrorsFlow
import io.github.wskeei.swipegap.util.subsRefreshErrorsFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun useControlPage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val localContext = LocalContext.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    val languageTags = homeResources.configuration.locales.toLanguageTags()
    LaunchedEffect(languageTags, vm) { vm.onLanguageChanged(languageTags) }
    var showA11yDisableInfoDialog by rememberSaveable { mutableStateOf(false) }
    var showRuntimeDetailsDialog by rememberSaveable { mutableStateOf(false) }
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
                        text = stringResource(R.string.i18n_home_home),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    HomeRuntimeDetailsActionPill(
                        onClick = throttle {
                            showRuntimeDetailsDialog = true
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
        val accessA11yAllowed by accessA11yState.stateFlow.collectAsState()
        val accessRestrictedSettingsAllowed by accessRestrictedSettingsState.stateFlow.collectAsState()
        val notificationGranted by notificationState.stateFlow.collectAsState()
        val runtime by sdpRuntimeFeatureCoordinator.statusFlow.collectAsState()
        val overlayPermission by canDrawOverlaysState.stateFlow.collectAsState()
        val topAppId by topAppIdFlow.collectAsState()

        val focusModeActive by FocusModeEngine.isActiveFlow.collectAsState()
        val subsLoadErrors by subsLoadErrorsFlow.collectAsState()
        val subsRefreshErrors by subsRefreshErrorsFlow.collectAsState()

        val brief by vm.briefFlow.collectAsState()

        val useA11yBranch = store.useA11y || actualA11yScopeAppList.contains(topAppId)
        val serviceRunning = if (useA11yBranch) a11yRunning else uiAutomation != null

        val runtimeReadiness = SelfControlRuntimeReadiness.evaluate(
            mode = runtime.mode,
            connected = runtime.connected,
            switching = runtime.switching,
            overlayPermission = overlayPermission,
        )

        val pausedForSelectedApps = if (useA11yBranch) {
            !a11yRunning && !a11yServiceEnabled && writeSecureSettings && store.enableAutomator && a11yPartDisabled
        } else {
            uiAutomation == null && shizukuContext.ok && store.enableAutomator && a11yPartDisabled
        }
        val a11yAccessBlocked = !accessA11yAllowed || !accessRestrictedSettingsAllowed
        val notificationRequired = store.enableStatusService || store.accessibilityGuardEnabled
        val notificationFailed = notificationRequired && (!manageRunning || !notificationGranted)
        val subscriptionFailed = subsLoadErrors.isNotEmpty() || subsRefreshErrors.isNotEmpty()
        val configuration = if (store.usageGuardEnabled || focusModeActive) {
            HomeOverviewPolicy.Configuration.Configured
        } else {
            HomeOverviewPolicy.Configuration.Unknown
        }

        val facts = HomeOverviewPolicy.Facts(
            issue = runtimeReadiness.issue,
            useA11yBranch = useA11yBranch,
            serviceRunning = serviceRunning,
            a11yEnabled = a11yServiceEnabled,
            writeSecureSettings = writeSecureSettings,
            shizukuGranted = shizukuContext.ok,
            paused = pausedForSelectedApps,
            focusActive = focusModeActive,
            overlayAllowed = overlayPermission,
            appOpsRestricted = appOpsRestricted,
            a11yAccessBlocked = a11yAccessBlocked,
            notificationFailed = notificationFailed,
            notificationPermissionDenied = !notificationGranted,
            subscriptionFailed = subscriptionFailed,
            configuration = configuration,
        )
        val decision = HomeOverviewPolicy.evaluate(facts)
        val uiState = HomeOverviewUiMapper.map(
            resources = homeResources,
            facts = facts,
            decision = decision,
            brief = brief,
        )

        val onServiceCheckedChange: (Boolean) -> Unit = if (useA11yBranch) {
            { newEnabled ->
                if (!runtime.switching) {
                    when (HomeA11yServiceTogglePolicy.action(newEnabled, writeSecureSettings)) {
                        HomeA11yServiceTogglePolicy.Action.OPEN_AUTHORIZATION -> {
                            showRuntimeDetailsDialog = false
                            mainVm.navigatePage(AuthA11yRoute)
                        }

                        HomeA11yServiceTogglePolicy.Action.START_OR_REPAIR -> {
                            requestStartOrRepairAutomatorService()
                        }

                        HomeA11yServiceTogglePolicy.Action.EXPLAIN_SYSTEM_SETTINGS -> {
                            showRuntimeDetailsDialog = false
                            showA11yDisableInfoDialog = true
                        }
                    }
                }
            }
        } else {
            vm.viewModelScope.launchAsFn(Dispatchers.IO) { newEnabled ->
                if (!runtime.switching) {
                    if (newEnabled) {
                        mainVm.guardShizukuContext()
                    }
                    switchAutomatorService()
                }
            }
        }

        val openOverlayPermissionSettings: () -> Unit = {
            try {
                localContext.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${localContext.packageName}"),
                    ),
                )
            } catch (_: ActivityNotFoundException) {
                toast(homeResources.getString(R.string.home_details_issue_overlay_body))
            } catch (_: SecurityException) {
                toast(homeResources.getString(R.string.home_details_issue_overlay_body))
            }
        }

        val overviewActions = HomeOverviewActions(
            onOpenRuntimeDetails = throttle {
                showRuntimeDetailsDialog = true
            },
            onPrimaryActionClick = throttle {
                when (decision.action) {
                    HomeOverviewPolicy.Action.Wait -> Unit
                    HomeOverviewPolicy.Action.Details -> {
                        showRuntimeDetailsDialog = true
                    }

                    HomeOverviewPolicy.Action.AppOps -> {
                        mainVm.navigatePage(AppOpsAllowRoute)
                    }

                    HomeOverviewPolicy.Action.EnableService -> {
                        onServiceCheckedChange(true)
                    }

                    HomeOverviewPolicy.Action.OverlaySettings -> {
                        openOverlayPermissionSettings()
                    }

                    HomeOverviewPolicy.Action.Focus -> {
                        mainVm.navigatePage(FocusModeRoute)
                    }

                    HomeOverviewPolicy.Action.PauseTab -> {
                        mainVm.openPauseTab()
                    }
                }
            },
            onSecondaryActionClick = throttle { actionId: String ->
                when (actionId) {
                    HomeOverviewUiMapper.SECONDARY_ACTION_VIEW_FOCUS -> {
                        mainVm.navigatePage(FocusModeRoute)
                    }

                    HomeOverviewUiMapper.SECONDARY_ACTION_OTHER_ISSUES,
                    HomeOverviewUiMapper.SECONDARY_ACTION_RUNTIME_DETAILS,
                    -> {
                        showRuntimeDetailsDialog = true
                    }

                    HomeOverviewUiMapper.SECONDARY_ACTION_MANAGE_RULES -> {
                        mainVm.openPauseTab()
                    }
                }
            },
            onOpenTodayAnalytics = throttle {
                vm.updateDashboardRange(DigitalSelfDisciplineReviewPolicy.Range.Today)
                mainVm.handleClickTab(BottomNavItem.Analytics)
                vm.viewModelScope.launch {
                    mainVm.resetPageScrollEvent.emit(BottomNavItem.Analytics)
                }
            },
            onRetryTodayBriefing = throttle {
                vm.retryBrief()
            },
        )

        HomeOverviewContent(
            state = uiState,
            actions = overviewActions,
            scrollState = scrollState,
            contentPadding = contentPadding,
            largeTitleCollapse = { largeTitleCollapse },
        )

        if (showRuntimeDetailsDialog) {
            RuntimeDetailsDialog(
                facts = facts,
                otherProblems = decision.otherProblems,
                engineConnected = runtimeReadiness.connected,
                switching = runtime.switching,
                allowlistPauseEnabled = store.enableBlockA11yAppList,
                persistentNotificationRunning = manageRunning,
                persistentNotificationEnabled = store.enableStatusService,
                accessibilityGuardActive = META.isGkdChannel && store.accessibilityGuardEnabled,
                onDismissRequest = { showRuntimeDetailsDialog = false },
                onServiceCheckedChange = onServiceCheckedChange,
                onOpenOverlaySettings = openOverlayPermissionSettings,
                onOpenNotificationSettings = { mainVm.handleClickTab(BottomNavItem.Settings) },
                onOpenNotificationPermission = { openNotificationPermissionSettings(localContext) },
                onOpenPauseTab = { mainVm.openPauseTab() },
            )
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
