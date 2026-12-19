package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.InterceptConfig
import io.github.wskeei.swipegap.service.AccessibilityGuardController
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AutoReenablePolicy
import io.github.wskeei.swipegap.util.format
import io.github.wskeei.swipegap.util.toast
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object FocusLockRoute : NavKey

@Composable
fun FocusLockPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<FocusLockVm>()
    val subStates by vm.subStatesFlow.collectAsState()
    val expandedSubs by vm.expandedSubs.collectAsState()
    val expandedApps by vm.expandedApps.collectAsState()
    val context = LocalContext.current
    val activity = LocalActivity.current as MainActivity
    val settings by storeFlow.collectAsState()

    val lockSheetState = rememberModalBottomSheetState()
    val pauseSheetState = rememberModalBottomSheetState()
    
    var showLockSheet by remember { mutableStateOf(false) }
    var showPauseSheet by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showAccessibilityGuardDialog by remember { mutableStateOf(false) }
    var showAccessibilityGuardDisableDialog by remember { mutableStateOf(false) }
    var showAutoReenableDialog by remember { mutableStateOf(false) }
    
    var currentLockTarget by remember { mutableStateOf<LockTarget?>(null) }
    var currentPauseTarget by remember { mutableStateOf<PauseTarget?>(null) }
    
    val scope = rememberCoroutineScope()

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_digital_self_discipline)) }
            )
        }
    ) { padding ->
        val urlBlockerEnabled by UrlBlockerEngine.enabledFlow.collectAsState()
        val focusModeActive by FocusModeEngine.isActiveFlow.collectAsState()
        val appBlockerRules by AppBlockerEngine.enabledRulesFlow.collectAsState()
        val appBlockerGroups by AppBlockerEngine.enabledGroupsFlow.collectAsState()

        LazyColumn(modifier = Modifier.scaffoldPadding(padding)) {
            item(key = "self_control_runtime_status") {
                SelfControlRuntimeStatusCard()
                Spacer(modifier = Modifier.height(12.dp))
            }
            // 专注模式卡片
            item(key = "focus_mode") {
                FocusModeCard(
                    isActive = focusModeActive,
                    onClick = { mainVm.navigatePage(FocusModeRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // URL 拦截卡片 - 作为内置订阅
            item(key = "url_blocker") {
                UrlBlockerCard(
                    enabled = urlBlockerEnabled,
                    onClick = { mainVm.navigatePage(UrlBlockRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 应用拦截卡片
            item(key = "app_blocker") {
                AppBlockerCard(
                    enabledRuleCount = appBlockerRules.size,
                    enabledGroupCount = appBlockerGroups.size,
                    onClick = { mainVm.navigatePage(AppBlockerRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "usage_guard") {
                UsageGuardCard(
                    enabled = settings.usageGuardEnabled,
                    scopeMode = settings.usageGuardScopeMode,
                    onClick = { mainVm.navigatePage(UsageGuardRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (META.isGkdChannel) {
                item(key = "accessibility_guard") {
                    AccessibilityGuardCard(
                        enabled = settings.accessibilityGuardEnabled,
                        armed = settings.accessibilityGuardAutoReenableArmed,
                        onCheckedChange = { requestedEnabled ->
                            if (requestedEnabled) {
                                showAccessibilityGuardDialog = true
                            } else {
                                showAccessibilityGuardDisableDialog = true
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // 软件安装监测卡片
            item(key = "app_install_monitor") {
                AppInstallMonitorCard(
                    onClick = { mainVm.navigatePage(AppInstallMonitorRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 防卸载保护卡片
            item(key = "auto_reenable_guard") {
                AutoReenableGuardCard(
                    intervalMinutes = settings.autoReenableIntervalMinutes,
                    changedAt = settings.autoReenableIntervalChangedAt,
                    nextEnforceAt = settings.autoReenableNextEnforceAt,
                    dailyDisableLimit = settings.autoReenableDailyDisableLimit,
                    dailyDisableUsed = settings.autoReenableDailyDisableUsed,
                    dailyDisableDayStartAt = settings.autoReenableDailyDisableDayStartAt,
                    onClick = { showAutoReenableDialog = true }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (subStates.isEmpty()) {
                item {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_rule_groups_are_enabled_enable),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.itemPadding()
                    )
                }
            }

            subStates.forEach { subState ->
                item(key = "sub_${subState.subsId}") {
                    SubscriptionCard(
                        subState = subState,
                        isExpanded = expandedSubs.contains(subState.subsId),
                        expandedApps = expandedApps,
                        onExpandSubs = { vm.toggleExpandSubs(subState.subsId) },
                        onExpandApp = { appId -> vm.toggleExpandApp("${subState.subsId}_$appId") },
                        onLockClick = { target ->
                            currentLockTarget = target
                            showLockSheet = true
                        },
                        onPauseClick = { target ->
                            if (!android.provider.Settings.canDrawOverlays(context)) {
                                showPermissionDialog = true
                            } else {
                                currentPauseTarget = target
                                showPauseSheet = true
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        // Lock Duration Sheet
        if (showLockSheet && currentLockTarget != null) {
            LiquidGlassModalBottomSheet(
                onDismissRequest = { showLockSheet = false },
                sheetState = lockSheetState
            ) {
                LockDurationSheet(
                    targetName = currentLockTarget!!.name,
                    currentEndTime = currentLockTarget!!.currentEndTime,
                    vm = vm,
                    onConfirm = {
                        vm.lockTarget(
                            currentLockTarget!!.type,
                            currentLockTarget!!.subsId,
                            currentLockTarget!!.appId,
                            currentLockTarget!!.groupKey
                        )
                        scope.launch { lockSheetState.hide() }.invokeOnCompletion {
                            if (!lockSheetState.isVisible) showLockSheet = false
                        }
                    }
                )
            }
        }

        // Mindful Pause Config Sheet
        if (showPauseSheet && currentPauseTarget != null) {
            LiquidGlassModalBottomSheet(
                onDismissRequest = { showPauseSheet = false },
                sheetState = pauseSheetState
            ) {
                MindfulPauseSheet(
                    target = currentPauseTarget!!,
                    onConfirm = { enabled, cooldown, msg ->
                        if (currentPauseTarget!!.groupKey != null) {
                            vm.updateInterceptConfig(
                                currentPauseTarget!!.subsId,
                                currentPauseTarget!!.appId,
                                currentPauseTarget!!.groupKey!!,
                                enabled,
                                cooldown,
                                msg
                            )
                        } else {
                            vm.batchUpdateInterceptConfig(
                                currentPauseTarget!!.subsId,
                                currentPauseTarget!!.appId,
                                enabled,
                                cooldown,
                                msg
                            )
                        }
                        scope.launch { pauseSheetState.hide() }.invokeOnCompletion {
                            if (!pauseSheetState.isVisible) showPauseSheet = false
                        }
                    }
                )
            }
        }

        if (showPermissionDialog) {
            LiquidGlassAlertDialog(
                onDismissRequest = { showPermissionDialog = false },
                title = { Text(pageResources.getString(R.string.i18n_pages_display_over_other_apps_required)) },
                text = { Text(pageResources.getString(R.string.i18n_pages_full_screen_blocking_needs_permission_to)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showPermissionDialog = false
                            val intent = android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_open_settings))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPermissionDialog = false }) {
                        Text(pageResources.getString(R.string.i18n_pages_cancel))
                    }
                }
            )
        }

        if (showAccessibilityGuardDialog) {
            LiquidGlassAlertDialog(
                onDismissRequest = { showAccessibilityGuardDialog = false },
                title = { Text(pageResources.getString(R.string.i18n_pages_enable_accessibility_guard)) },
                text = {
                    Text(
                        pageResources.getString(R.string.i18n_pages_you_can_enable_the_guard_even) +
                            pageResources.getString(R.string.i18n_pages_reminders_appear_at_15_25_30) +
                            pageResources.getString(R.string.i18n_pages_if_access_is_still_off_at) +
                            pageResources.getString(R.string.i18n_pages_turning_the_guard_off_is_subject),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showAccessibilityGuardDialog = false
                            scope.launch {
                                when (AccessibilityGuardController.enable(activity)) {
                                    AccessibilityGuardController.EnableResult.RequiresA11yMode -> {
                                        toast(pageResources.getString(R.string.i18n_pages_switch_to_accessibility_mode_first))
                                        mainVm.navigatePage(AuthA11yRoute)
                                    }

                                    AccessibilityGuardController.EnableResult.UnavailableChannel,
                                    AccessibilityGuardController.EnableResult.Enabled,
                                    AccessibilityGuardController.EnableResult.AlreadyEnabled,
                                    AccessibilityGuardController.EnableResult.Superseded -> Unit
                                }
                            }
                        },
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_agree_and_enable))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAccessibilityGuardDialog = false }) {
                        Text(pageResources.getString(R.string.i18n_pages_cancel))
                    }
                },
            )
        }

        if (showAccessibilityGuardDisableDialog) {
            LiquidGlassAlertDialog(
                onDismissRequest = { showAccessibilityGuardDisableDialog = false },
                title = { Text(pageResources.getString(R.string.i18n_pages_turn_off_accessibility_guard)) },
                text = {
                    Text(
                        pageResources.getString(R.string.i18n_pages_this_stops_accessibility_reminders_the_countdown) +
                            pageResources.getString(R.string.i18n_pages_if_automatic_re_enabling_protects_the),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showAccessibilityGuardDisableDialog = false
                            scope.launch {
                                when (val result = AccessibilityGuardController.disable()) {
                                    AccessibilityGuardController.DisableResult.BlockedByLock ->
                                        toast(pageResources.getString(R.string.i18n_pages_cannot_turn_off_the_guard_while))

                                    is AccessibilityGuardController.DisableResult.BlockedByQuota ->
                                        toast(pageResources.getString(R.string.i18n_pages_daily_turn_off_limit_reached_resets, result.limit.toString()))

                                    AccessibilityGuardController.DisableResult.Disabled,
                                    AccessibilityGuardController.DisableResult.NoChange -> Unit
                                }
                            }
                        },
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_turn_guard_off))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAccessibilityGuardDisableDialog = false }) {
                        Text(pageResources.getString(R.string.i18n_pages_cancel))
                    }
                },
            )
        }

        if (showAutoReenableDialog) {
            var frequent by remember { mutableStateOf(settings.autoReenableIntervalMinutes == 0) }
            var inputText by remember {
                mutableStateOf(settings.autoReenableIntervalMinutes.takeIf { it > 0 }?.toString().orEmpty())
            }
            var dailyLimitText by remember { mutableStateOf(settings.autoReenableDailyDisableLimit.toString()) }
            val autoReenableUiState = FocusLockVm.evaluateAutoReenableUiState(
                intervalMinutes = settings.autoReenableIntervalMinutes,
                lastChangedAt = settings.autoReenableIntervalChangedAt,
                scheduledNextEnforceAt = settings.autoReenableNextEnforceAt,
                dailyDisableLimit = settings.autoReenableDailyDisableLimit,
                dailyDisableUsed = settings.autoReenableDailyDisableUsed,
                dailyDisableDayStartAt = settings.autoReenableDailyDisableDayStartAt,
                now = System.currentTimeMillis()
            )
            val nextEditableText = if (autoReenableUiState.canEditInterval) {
                pageResources.getString(R.string.i18n_pages_available_now)
            } else {
                autoReenableUiState.nextEditableAt.format("MM-dd HH:mm")
            }
            val nextEnforceText = autoReenableUiState.nextEnforceAt.format("MM-dd HH:mm:ss")
            val nextDailyResetText = autoReenableUiState.nextDailyResetAt.format("MM-dd HH:mm")
            val parsed = if (frequent) 0 else inputText.toIntOrNull()
            val intervalInputValid = frequent || (parsed != null && parsed in 1..AutoReenablePolicy.MAX_INTERVAL_MINUTES)
            val parsedDailyLimit = dailyLimitText.toIntOrNull()
            val dailyLimitInputValid =
                parsedDailyLimit != null && parsedDailyLimit in AutoReenablePolicy.MIN_DAILY_DISABLE_LIMIT..AutoReenablePolicy.MAX_DAILY_DISABLE_LIMIT
            val intervalChanged = parsed != null && parsed != settings.autoReenableIntervalMinutes
            val dailyLimitChanged = parsedDailyLimit != null &&
                AutoReenablePolicy.normalizeDailyDisableLimit(parsedDailyLimit) != autoReenableUiState.dailyDisableLimit
            val canSaveInterval = intervalInputValid && (!intervalChanged || autoReenableUiState.canEditInterval)
            val canSave = canSaveInterval && dailyLimitInputValid && (intervalChanged || dailyLimitChanged)

            LiquidGlassAlertDialog(
                onDismissRequest = { showAutoReenableDialog = false },
                title = { Text(pageResources.getString(R.string.i18n_pages_auto_reenable_interval)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(pageResources.getString(R.string.i18n_pages_automatic_re_enabling_is_always_on_99858c))
                        Text(pageResources.getString(R.string.i18n_pages_next_automatic_check, nextEnforceText))
                        Text(pageResources.getString(R.string.i18n_pages_used_today, autoReenableUiState.dailyDisableUsed.toString(), autoReenableUiState.dailyDisableLimit.toString()))
                        Text(pageResources.getString(R.string.i18n_pages_remaining_e0e69a, autoReenableUiState.dailyDisableRemaining.toString()))
                        Text(pageResources.getString(R.string.i18n_pages_next_reset, nextDailyResetText))
                        if (!autoReenableUiState.canEditInterval) {
                            Text(pageResources.getString(R.string.i18n_pages_on_cooldown_next_change, nextEditableText))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(pageResources.getString(R.string.i18n_pages_check_every, AutoReenablePolicy.intervalLabel(0)), Modifier.weight(1f))
                            Switch(
                                checked = frequent,
                                onCheckedChange = { frequent = it },
                                enabled = autoReenableUiState.canEditInterval,
                            )
                        }
                        if (!frequent) LiquidGlassTextField(
                            value = inputText,
                            onValueChange = { value ->
                                if (value.all { it.isDigit() }) {
                                    inputText = value
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_interval_minutes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = autoReenableUiState.canEditInterval,
                            isError = !intervalInputValid
                        )
                        if (!intervalInputValid) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_enter_a_whole_number_from_1),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        LiquidGlassTextField(
                            value = dailyLimitText,
                            onValueChange = { value ->
                                if (value.all { it.isDigit() }) {
                                    dailyLimitText = value
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_daily_turn_off_limit)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = !dailyLimitInputValid
                        )
                        if (!dailyLimitInputValid) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_enter_a_whole_number_from_1_1d80e4),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            if (intervalChanged) {
                                vm.updateAutoReenableInterval(parsed)
                            }
                            if (dailyLimitChanged) {
                                vm.updateAutoReenableDailyDisableLimit(
                                    parsedDailyLimit
                                )
                            }
                            showAutoReenableDialog = false
                        }
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_save))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAutoReenableDialog = false }) {
                        Text(pageResources.getString(R.string.i18n_pages_cancel))
                    }
                }
            )
        }
    }
}

@Composable
fun SelfControlRuntimeStatusCard() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalContext.current
    val runtime by sdpRuntimeFeatureCoordinator.statusFlow.collectAsState()
    val overlayPermission by canDrawOverlaysState.stateFlow.collectAsState()
    val readiness = io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.evaluate(
        mode = runtime.mode,
        connected = runtime.connected,
        switching = runtime.switching,
        overlayPermission = overlayPermission,
    )
    val issueText = when (readiness.issue) {
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.None -> pageResources.getString(R.string.i18n_pages_ready_to_block)
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.Switching -> pageResources.getString(R.string.i18n_pages_switching_operating_mode)
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.RuntimeUnavailable -> pageResources.getString(R.string.i18n_pages_engine_disconnected)
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.OverlayPermissionMissing -> pageResources.getString(R.string.i18n_pages_overlay_permission_missing)
    }
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_blocking_status),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = pageResources.getString(R.string.i18n_pages_mode_engine, readiness.modeLabel, when {
                    runtime.switching -> pageResources.getString(R.string.i18n_pages_switching)
                    runtime.connected -> pageResources.getString(R.string.i18n_pages_connected)
                    else -> pageResources.getString(R.string.i18n_pages_disconnected)
                }),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_overlay, if (overlayPermission) pageResources.getString(R.string.i18n_pages_granted) else pageResources.getString(R.string.i18n_pages_not_authorized), issueText),
                style = MaterialTheme.typography.bodySmall,
                color = if (readiness.ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            runtime.lastDecision?.let { decision ->
                Text(
                    text = pageResources.getString(R.string.i18n_pages_last_decision, decision.feature, decision.decision) +
                        io.github.wskeei.swipegap.util.SelfControlElapsedPolicy.formatAbsolute(decision.atEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!overlayPermission) {
                TextButton(
                    onClick = {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}"),
                            )
                        )
                    },
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_grant_permission))
                }
            }
        }
    }
}

// --- Data Models for Sheet Targets ---

data class LockTarget(
    val type: Int,
    val subsId: Long,
    val appId: String?,
    val groupKey: Int?,
    val name: String,
    val currentEndTime: Long = 0
)

data class PauseTarget(
    val subsId: Long,
    val appId: String?,
    val groupKey: Int?,
    val groupName: String,
    val config: InterceptConfig?,
    val isLocked: Boolean = false,
    val initialEnabled: Boolean = false
)

// --- Composable Components ---

@Composable
fun SubscriptionCard(
    subState: SubscriptionState,
    isExpanded: Boolean,
    expandedApps: Set<String>,
    onExpandSubs: () -> Unit,
    onExpandApp: (String) -> Unit,
    onLockClick: (LockTarget) -> Unit,
    onPauseClick: (PauseTarget) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        // Subscription Header
        Row(
            modifier = Modifier
                .clickable { onExpandSubs() }
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = if (isExpanded) PerfIcon.ArrowDownward else PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subState.subsName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (subState.isLocked) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_locked_remaining, formatRemainingTime(subState.lockEndTime - System.currentTimeMillis())),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Batch Pause Button (Subs)
            IconButton(
                onClick = {
                    onPauseClick(PauseTarget(subState.subsId, null, null, subState.subsName, null, isLocked = subState.isLocked, initialEnabled = subState.allInterceptEnabled))
                }
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    tint = if (subState.allInterceptEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }

            // Lock Button for Subscription
            IconButton(
                onClick = { 
                    onLockClick(LockTarget(ConstraintConfig.TYPE_SUBSCRIPTION, subState.subsId, null, null, subState.subsName, currentEndTime = subState.lockEndTime)) 
                }
            ) {
                PerfIcon(
                    imageVector = if (subState.isLocked) PerfIcon.Lock else PerfIcon.History,
                    tint = if (subState.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }

        // Expanded Content
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                
                // Global Rules
                if (subState.globalRules.isNotEmpty()) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_global_rules),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 56.dp, top = 8.dp, bottom = 4.dp)
                    )
                    subState.globalRules.forEach { rule ->
                        RuleItem(
                            state = rule,
                            paddingStart = 40.dp, // Indented
                            onLockClick = { onLockClick(LockTarget(ConstraintConfig.TYPE_RULE_GROUP, subState.subsId, null, rule.group.group.key, rule.group.localizedName, currentEndTime = rule.lockEndTime)) },
                            onPauseClick = { onPauseClick(PauseTarget(subState.subsId, "", rule.group.group.key, rule.group.localizedName, rule.interceptConfig, isLocked = rule.isLocked)) }
                        )
                    }
                }

                // App Rules
                subState.apps.forEach { appState ->
                    val isAppExpanded = expandedApps.contains("${subState.subsId}_${appState.appId}")
                    
                    // App Header
                    Row(
                        modifier = Modifier
                            .clickable { onExpandApp(appState.appId) }
                            .padding(vertical = 8.dp, horizontal = 16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.width(24.dp)) // Indent
                        PerfIcon(
                            imageVector = if (isAppExpanded) PerfIcon.ArrowDownward else PerfIcon.KeyboardArrowRight,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appState.appName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (appState.isLocked) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_remaining, formatRemainingTime(appState.lockEndTime - System.currentTimeMillis())),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        
                        // Batch Pause Button (App)
                        IconButton(
                            onClick = {
                                onPauseClick(PauseTarget(subState.subsId, appState.appId, null, appState.appName, null, isLocked = appState.isLocked, initialEnabled = appState.allInterceptEnabled))
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Mindful,
                                tint = if (appState.allInterceptEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { 
                                onLockClick(LockTarget(ConstraintConfig.TYPE_APP, subState.subsId, appState.appId, null, appState.appName, currentEndTime = appState.lockEndTime))
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            PerfIcon(
                                imageVector = if (appState.isLocked) PerfIcon.Lock else PerfIcon.History,
                                tint = if (appState.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // App Rules List
                    AnimatedVisibility(
                        visible = isAppExpanded,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        Column {
                            appState.rules.forEach { rule ->
                                RuleItem(
                                    state = rule,
                                    paddingStart = 64.dp, // More indented
                                    onLockClick = { onLockClick(LockTarget(ConstraintConfig.TYPE_RULE_GROUP, subState.subsId, appState.appId, rule.group.group.key, rule.group.localizedName, currentEndTime = rule.lockEndTime)) },
                                    onPauseClick = { onPauseClick(PauseTarget(subState.subsId, appState.appId, rule.group.group.key, rule.group.localizedName, rule.interceptConfig, isLocked = rule.isLocked)) }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun RuleItem(
    state: RuleState,
    paddingStart: androidx.compose.ui.unit.Dp,
    onLockClick: () -> Unit,
    onPauseClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = paddingStart, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.group.localizedName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val statusText = buildString {
                if (state.isLocked) {
                    val lockSource = when (state.lockedBy) {
                        2 -> pageResources.getString(R.string.i18n_pages_app)
                        3 -> pageResources.getString(R.string.i18n_pages_subscription)
                        else -> ""
                    }
                    append(pageResources.getString(R.string.i18n_pages_locked_cc1633, lockSource))
                }
                if (state.interceptConfig?.enabled == true) {
                    append(pageResources.getString(R.string.i18n_pages_full_screen_blocking))
                }
            }
            if (statusText.isNotEmpty()) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        
        // Action Buttons Row
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            // Mindful Pause Button (Eco Icon)
            IconButton(
                onClick = onPauseClick,
                modifier = Modifier.size(36.dp)
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    tint = if (state.interceptConfig?.enabled == true) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.size(20.dp)
                )
            }
            
            // Lock Button
            IconButton(
                onClick = onLockClick,
                modifier = Modifier.size(36.dp)
            ) {
                PerfIcon(
                    imageVector = if (state.isLocked) PerfIcon.Lock else PerfIcon.History,
                    tint = if (state.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun MindfulPauseSheet(
    target: PauseTarget,
    onConfirm: (Boolean, Int, String) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var enabled by remember { mutableStateOf(target.config?.enabled ?: target.initialEnabled) }
    // Cooldown is hardcoded to 10s by request
    val cooldown = 10 
    var message by remember { mutableStateOf(target.config?.message ?: pageResources.getString(R.string.i18n_pages_does_this_really_matter)) }
    
    val isBatch = target.groupKey == null
    
    Column(modifier = Modifier.padding(24.dp)) {
        Text(
            text = if (isBatch) pageResources.getString(R.string.i18n_pages_configure_full_screen_blocking_in_bulk) else pageResources.getString(R.string.i18n_pages_configure_full_screen_blocking),
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = target.groupName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))

        // Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(pageResources.getString(R.string.i18n_pages_enable_blocking), style = MaterialTheme.typography.titleMedium)
            
            val switchInteractionEnabled = !target.isLocked || !enabled
            
            Switch(
                checked = enabled, 
                onCheckedChange = { enabled = it },
                enabled = switchInteractionEnabled
            )
        }
        
        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

        // Message
        LiquidGlassTextField(
            value = message,
            onValueChange = { message = it },
            label = { Text(pageResources.getString(R.string.i18n_pages_reflection_prompt)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            maxLines = 2
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = pageResources.getString(R.string.i18n_pages_when_triggered_a_full_screen_prompt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = { onConfirm(enabled, cooldown, message) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(pageResources.getString(R.string.i18n_pages_save_settings))
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
fun LockDurationSheet(
    targetName: String,
    currentEndTime: Long,
    vm: FocusLockVm,
    onConfirm: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val isLocked = currentEndTime > System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        Text(
            text = if (isLocked) pageResources.getString(R.string.i18n_pages_extend_lock_be65ae, targetName) else pageResources.getString(R.string.i18n_pages_lock_0d0bb9, targetName),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        if (isLocked) {
            val date = java.util.Date(currentEndTime)
            val formatter = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
            Text(
                text = pageResources.getString(R.string.i18n_pages_locked_until_37191d, formatter.format(date)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        
        Text(
            text = if (isLocked) pageResources.getString(R.string.i18n_pages_choose_an_extension_rules_cannot_be) else pageResources.getString(R.string.i18n_pages_rules_cannot_be_turned_off_while),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    480 to pageResources.getString(R.string.i18n_pages_8_hours),
                    1440 to pageResources.getString(R.string.i18n_pages_1_day),
                    4320 to pageResources.getString(R.string.i18n_pages_3_days)
                )
                options.forEach { (duration, label) ->
                    TextButton(
                        onClick = {
                            vm.lockState.selectedLockDuration = duration
                            vm.lockState.isCustomLockDuration = false
                        },
                        modifier = Modifier.weight(1f),
                        border = if (!vm.lockState.isCustomLockDuration && vm.lockState.selectedLockDuration == duration)
                            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) 
                            else null
                    ) {
                        Text(
                            text = label,
                            color = if (!vm.lockState.isCustomLockDuration && vm.lockState.selectedLockDuration == duration)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { vm.lockState.isCustomLockDuration = true },
                    modifier = Modifier.width(100.dp),
                     border = if (vm.lockState.isCustomLockDuration)
                            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) 
                            else null
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_custom),
                        color = if (vm.lockState.isCustomLockDuration)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                if (vm.lockState.isCustomLockDuration) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassTextField(
                            value = vm.lockState.customLockDaysText,
                            onValueChange = { newValue ->
                                if (newValue.all { it.isDigit() }) {
                                    vm.lockState.customLockDaysText = newValue
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_days)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassTextField(
                            value = vm.lockState.customLockHoursText,
                            onValueChange = { newValue ->
                                if (newValue.all { it.isDigit() }) {
                                    vm.lockState.customLockHoursText = newValue
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isLocked) pageResources.getString(R.string.i18n_pages_confirm_extension) else pageResources.getString(R.string.i18n_pages_confirm_lock_3718c6))
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun formatRemainingTime(millis: Long): String {
    if (millis <= 0) return pagesText(R.string.i18n_pages_ended)
    val minutes = millis / 60000
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    val days = hours / 24
    val remainingHours = hours % 24

    return if (days > 0) {
        pagesText(R.string.i18n_pages_d_h, days, remainingHours)
    } else if (hours > 0) {
        pagesText(R.string.i18n_pages_h_min, hours, remainingMinutes)
    } else {
        pagesText(R.string.i18n_pages_min, minutes)
    }
}

@Composable
fun AccessibilityGuardCard(
    enabled: Boolean,
    armed: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PerfIcon(
                imageVector = PerfIcon.VerifiedUser,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_accessibility_guard),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when {
                        enabled -> pageResources.getString(R.string.i18n_pages_starts_a_countdown_when_accessibility_is)
                        armed -> pageResources.getString(R.string.i18n_pages_temporarily_off_automatic_re_enabling_will)
                        else -> pageResources.getString(R.string.i18n_pages_alerts_immediately_when_accessibility_is_off)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

@Composable
fun AutoReenableGuardCard(
    intervalMinutes: Int,
    changedAt: Long,
    nextEnforceAt: Long,
    dailyDisableLimit: Int,
    dailyDisableUsed: Int,
    dailyDisableDayStartAt: Long,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val autoReenableUiState = FocusLockVm.evaluateAutoReenableUiState(
        intervalMinutes = intervalMinutes,
        lastChangedAt = changedAt,
        scheduledNextEnforceAt = nextEnforceAt,
        dailyDisableLimit = dailyDisableLimit,
        dailyDisableUsed = dailyDisableUsed,
        dailyDisableDayStartAt = dailyDisableDayStartAt,
        now = System.currentTimeMillis()
    )
    val nextEditableText = if (autoReenableUiState.canEditInterval) pageResources.getString(R.string.i18n_pages_available_now) else autoReenableUiState.nextEditableAt.format("MM-dd HH:mm")
    val nextEnforceText = autoReenableUiState.nextEnforceAt.format("MM-dd HH:mm:ss")
    val nextDailyResetText = autoReenableUiState.nextDailyResetAt.format("MM-dd HH:mm")

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_automatic_re_enabling),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_always_on_restores_rules_usage_requests),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_check_interval, AutoReenablePolicy.intervalLabel(intervalMinutes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_next_change, nextEditableText),
                style = MaterialTheme.typography.bodySmall,
                color = if (!autoReenableUiState.canEditInterval) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_next_automatic_check, nextEnforceText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_turn_offs_today_remaining, autoReenableUiState.dailyDisableUsed.toString(), autoReenableUiState.dailyDisableLimit.toString(), autoReenableUiState.dailyDisableRemaining.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_next_limit_reset, nextDailyResetText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun UrlBlockerCard(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Block,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_url_blocking),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (enabled) pageResources.getString(R.string.i18n_pages_enabled) else pageResources.getString(R.string.i18n_pages_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FocusModeCard(
    isActive: Boolean,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Mindful,
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_focus_mode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isActive) pageResources.getString(R.string.i18n_pages_in_progress) else pageResources.getString(R.string.i18n_pages_not_started),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppBlockerCard(
    enabledRuleCount: Int,
    enabledGroupCount: Int,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Block,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_app_blocking),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (enabledRuleCount == 0) {
                        pageResources.getString(R.string.i18n_pages_not_active_yet_add_a_time)
                    } else {
                        pageResources.getString(R.string.i18n_pages_app_groups_enabled_rules, enabledGroupCount.toString(), enabledRuleCount.toString())
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun UsageGuardCard(
    enabled: Boolean,
    scopeMode: Int,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Mindful,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_usage_requests),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (enabled) {
                        val scopeText = if (scopeMode == 0) pageResources.getString(R.string.i18n_pages_selected_apps_only) else pageResources.getString(R.string.i18n_pages_all_apps)
                        pageResources.getString(R.string.i18n_pages_give_a_reason_and_request_time, scopeText)
                    } else {
                        pageResources.getString(R.string.i18n_pages_off)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppInstallMonitorCard(
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Download,
                tint = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_app_install_monitoring),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_track_install_history_for_distracting_apps),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
