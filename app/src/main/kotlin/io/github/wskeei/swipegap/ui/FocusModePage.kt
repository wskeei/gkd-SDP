package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.appInfoMapFlow

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object FocusModeRoute : NavKey

@Composable
fun FocusModePage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<FocusModeVm>()
    val allRules by vm.allRulesFlow.collectAsState()
    val quickStartRules = remember(allRules) { allRules.filter { it.isQuickStart } }
    val scheduledRules = remember(allRules) { allRules.filterNot { it.isQuickStart } }
    val activeSession by vm.activeSessionFlow.collectAsState()
    val isActive by vm.isActiveFlow.collectAsState()
    val currentWhitelist by vm.currentWhitelistFlow.collectAsState()

    var showQuickStartSheet by remember { mutableStateOf(false) }
    var showRuleEditorSheet by remember { mutableStateOf(false) }
    var showWhitelistPicker by remember { mutableStateOf(false) }
    var showLockSheet by remember { mutableStateOf(false) }
    var lockTargetRule by remember { mutableStateOf<FocusRule?>(null) }
    var whitelistPickerMode by remember { mutableStateOf("rule") } // "rule" or "manual"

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
                title = { Text(text = pageResources.getString(R.string.i18n_pages_focus_mode)) },
                actions = {
                    IconButton(onClick = {
                        vm.resetRuleForm()
                        showRuleEditorSheet = true
                    }) {
                        Icon(PerfIcon.Add, contentDescription = pageResources.getString(R.string.i18n_pages_add_rule))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.scaffoldPadding(padding)) {
            // 当前状态卡片
            item(key = "status") {
                ActiveSessionCard(
                    session = activeSession,
                    isActive = isActive,
                    currentWhitelist = currentWhitelist,
                    onStop = { vm.stopManualSession() },
                    onRemoveWhitelist = { vm.removeFromSessionWhitelist(it) }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 快速启动按钮
            if (!isActive) {
                item(key = "quick_start") {
                    Button(
                        onClick = { showQuickStartSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .itemPadding()
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_start_focusing_now))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 快速启动模板
            item(key = "quick_rules_header") {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_quick_start_templates),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.itemPadding()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (quickStartRules.isEmpty()) {
                item(key = "no_quick_rules") {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_quick_start_templates_tap_in),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            } else {
                items(quickStartRules, key = { "rule_${it.id}" }) { rule ->
                    FocusRuleCard(
                        rule = rule,
                        onToggleEnabled = { vm.toggleRuleEnabled(rule) },
                        onEdit = {
                            vm.loadRuleForEdit(rule)
                            showRuleEditorSheet = true
                        },
                        onDelete = { vm.deleteRule(rule) },
                        onLock = {
                            lockTargetRule = rule
                            showLockSheet = true
                        },
                        onStart = { vm.startQuickRule(rule) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                item(key = "quick_rules_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 定时规则
            item(key = "scheduled_rules_header") {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_scheduled_rules),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.itemPadding()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (scheduledRules.isEmpty()) {
                item(key = "no_scheduled_rules") {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_scheduled_rules_tap_in_the),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                }
            } else {
                items(scheduledRules, key = { "rule_${it.id}" }) { rule ->
                    FocusRuleCard(
                        rule = rule,
                        onToggleEnabled = { vm.toggleRuleEnabled(rule) },
                        onEdit = {
                            vm.loadRuleForEdit(rule)
                            showRuleEditorSheet = true
                        },
                        onDelete = { vm.deleteRule(rule) },
                        onLock = {
                            lockTargetRule = rule
                            showLockSheet = true
                        },
                        onStart = { vm.startQuickRule(rule) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    // 快速启动 Sheet
    if (showQuickStartSheet) {
        QuickStartSheet(
            vm = vm,
            onDismiss = { showQuickStartSheet = false },
            onShowWhitelistPicker = {
                whitelistPickerMode = "manual"
                showWhitelistPicker = true
            },
            onStart = {
                vm.startManualSession()
                showQuickStartSheet = false
            }
        )
    }

    // 规则编辑 Sheet
    if (showRuleEditorSheet || vm.showRuleEditor) {
        RuleEditorSheet(
            vm = vm,
            onDismiss = {
                showRuleEditorSheet = false
                vm.resetRuleForm()
            },
            onShowWhitelistPicker = {
                whitelistPickerMode = "rule"
                showWhitelistPicker = true
            },
            onSave = {
                vm.saveRule()
                showRuleEditorSheet = false
            }
        )
    }

    // 白名单选择器
    if (showWhitelistPicker) {
        WhitelistPickerDialog(
            currentWhitelist = if (whitelistPickerMode == "rule") vm.ruleWhitelistApps else vm.manualWhitelistApps,
            onDismiss = { showWhitelistPicker = false },
            onConfirm = { selected ->
                if (whitelistPickerMode == "rule") {
                    vm.ruleWhitelistApps = selected
                } else {
                    vm.manualWhitelistApps = selected
                }
                showWhitelistPicker = false
            }
        )
    }

    // 锁定 Sheet
    if (showLockSheet && lockTargetRule != null) {
        LockRuleSheet(
            vm = vm,
            rule = lockTargetRule!!,
            onDismiss = {
                showLockSheet = false
                lockTargetRule = null
            },
            onLock = {
                vm.lockRule(lockTargetRule!!)
                showLockSheet = false
                lockTargetRule = null
            }
        )
    }
}

@Composable
private fun ActiveSessionCard(
    session: FocusSession?,
    isActive: Boolean,
    currentWhitelist: List<String>,
    onStop: () -> Unit,
    onRemoveWhitelist: (String) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    PerfIcon.Mindful,
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isActive) pageResources.getString(R.string.i18n_pages_focus_session_in_progress) else pageResources.getString(R.string.i18n_pages_no_active_focus_session),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (isActive && session?.isValidNow() == true) {
                        val remainingMinutes = session.getRemainingTime() / 60000
                        Text(
                            text = if (remainingMinutes >= 60) {
                                pageResources.getString(R.string.i18n_pages_h_min_remaining, (remainingMinutes / 60).toString(), (remainingMinutes % 60).toString())
                            } else {
                                pageResources.getString(R.string.i18n_pages_min_remaining, remainingMinutes.toString())
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        if (session.isCurrentlyLocked) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_locked_491a7f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
                if (isActive && session?.isManual == true && !session.isCurrentlyLocked) {
                    OutlinedButton(onClick = onStop) {
                        Text(pageResources.getString(R.string.i18n_pages_end))
                    }
                }
            }

            if (isActive && currentWhitelist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_allowed_apps_tap_to_remove),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                currentWhitelist.forEach { packageName ->
                    WhitelistAppRow(
                        packageName = packageName,
                        canRemove = session?.isCurrentlyLocked != true,
                        onRemove = { onRemoveWhitelist(packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WhitelistAppRow(
    packageName: String,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val appName = remember(packageName) {
        try {
            val appInfo = app.packageManager.getApplicationInfo(packageName, 0)
            app.packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageName
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        AppIcon(appId = packageName)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = appName,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (canRemove) {
            IconButton(onClick = onRemove) {
                Icon(PerfIcon.Close, contentDescription = pageResources.getString(R.string.i18n_pages_remove))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusRuleCard(
    rule: FocusRule,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onStart: () -> Unit  // 快速启动
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (rule.isQuickStart) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_quick_start),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (rule.isCurrentlyLocked) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        if (!rule.isQuickStart && rule.isActiveNow()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_in_progress),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))

                    // 根据规则类型显示不同信息
                    if (rule.isQuickStart) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_duration, rule.formatDuration()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        if (rule.isLocked) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_lock_after_starting),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                            )
                        }
                    } else {
                        Text(
                            text = "${rule.startTime} - ${rule.endTime}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        Text(
                            text = rule.formatDaysOfWeek(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }

                if (rule.isQuickStart) {
                    // 快速启动：显示开始按钮
                    Button(onClick = onStart) {
                        Text(pageResources.getString(R.string.i18n_pages_start))
                    }
                } else {
                    // 定时规则：显示开关
                    Switch(
                        checked = rule.enabled,
                        onCheckedChange = { onToggleEnabled() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!rule.isQuickStart) {
                    TextButton(onClick = onLock) {
                        Icon(PerfIcon.Lock, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (rule.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock))
                    }
                }
                if (!rule.isCurrentlyLocked) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Icon(PerfIcon.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_delete))
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule, rule.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickStartSheet(
    vm: FocusModeVm,
    onDismiss: () -> Unit,
    onShowWhitelistPicker: () -> Unit,
    onStart: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_start_focusing_now),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 时长选择
            Text(
                text = pageResources.getString(R.string.i18n_pages_focus_duration),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassTextField(
                    value = vm.manualHours.toString(),
                    onValueChange = {
                        val hours = it.toIntOrNull()?.coerceIn(0, 48) ?: 0
                        vm.manualHours = hours
                    },
                    label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                LiquidGlassTextField(
                    value = vm.manualMinutes.toString(),
                    onValueChange = {
                        val minutes = it.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        vm.manualMinutes = minutes
                    },
                    label = { Text(pageResources.getString(R.string.i18n_pages_minutes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            // 显示验证提示
            if (vm.totalDurationMinutes < 5) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_minimum_duration_5_minutes),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 拦截消息
            LiquidGlassTextField(
                value = vm.manualMessage,
                onValueChange = { vm.manualMessage = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_blocking_message)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 白名单
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_allowed_apps, vm.manualWhitelistApps.size.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onShowWhitelistPicker) {
                    Text(pageResources.getString(R.string.i18n_pages_select))
                }
            }

            if (vm.manualWhitelistApps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vm.manualWhitelistApps.forEach { packageName ->
                        val appName = remember(packageName) {
                            try {
                                val appInfo = app.packageManager.getApplicationInfo(packageName, 0)
                                app.packageManager.getApplicationLabel(appInfo).toString()
                            } catch (e: Exception) {
                                packageName.split(".").lastOrNull() ?: packageName
                            }
                        }
                        LiquidGlassChip(
                            label = appName,
                            selected = true,
                            onClick = { vm.removeFromManualWhitelist(packageName) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 锁定选项
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = vm.manualIsLocked,
                    onCheckedChange = { vm.manualIsLocked = it }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(pageResources.getString(R.string.i18n_pages_lock_cannot_end_early))
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(pageResources.getString(R.string.i18n_pages_start_focus_session))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorSheet(
    vm: FocusModeVm,
    onDismiss: () -> Unit,
    onShowWhitelistPicker: () -> Unit,
    onSave: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = if (vm.editingRule != null) pageResources.getString(R.string.i18n_pages_edit_rule) else pageResources.getString(R.string.i18n_pages_add_rule),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 规则名称
            LiquidGlassTextField(
                value = vm.ruleName,
                onValueChange = { vm.ruleName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_rule_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_evening_review)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 规则类型选择
            Text(
                text = pageResources.getString(R.string.i18n_pages_rule_type),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LiquidGlassChip(
                    label = pageResources.getString(R.string.i18n_pages_quick_start),
                    selected = vm.ruleType == FocusRule.RULE_TYPE_QUICK_START,
                    onClick = { vm.ruleType = FocusRule.RULE_TYPE_QUICK_START },
                )
                LiquidGlassChip(
                    label = pageResources.getString(R.string.i18n_pages_scheduled_rules),
                    selected = vm.ruleType == FocusRule.RULE_TYPE_SCHEDULED,
                    onClick = { vm.ruleType = FocusRule.RULE_TYPE_SCHEDULED },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 根据规则类型显示不同的输入
            if (vm.ruleType == FocusRule.RULE_TYPE_QUICK_START) {
                // 快速启动：时长输入
                Text(
                    text = pageResources.getString(R.string.i18n_pages_focus_duration),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassTextField(
                        value = vm.ruleDurationHours.toString(),
                        onValueChange = {
                            vm.ruleDurationHours = it.toIntOrNull()?.coerceIn(0, 48) ?: 0
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    LiquidGlassTextField(
                        value = vm.ruleDurationMinutes.toString(),
                        onValueChange = {
                            vm.ruleDurationMinutes = it.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_minutes)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                if (vm.ruleTotalDurationMinutes < 5) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_minimum_duration_5_minutes),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 锁定选项
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = vm.ruleIsLocked,
                        onCheckedChange = { vm.ruleIsLocked = it }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(pageResources.getString(R.string.i18n_pages_lock_cannot_end_early))
                }
            } else {
                // 定时规则：时间段
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LiquidGlassTextField(
                        value = vm.ruleStartTime,
                        onValueChange = { vm.ruleStartTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                        placeholder = { Text("22:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    LiquidGlassTextField(
                        value = vm.ruleEndTime,
                        onValueChange = { vm.ruleEndTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        placeholder = { Text("23:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 星期选择
                Text(
                    text = pageResources.getString(R.string.i18n_pages_active_days),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dayNames = listOf(pageResources.getString(R.string.i18n_pages_mon), pageResources.getString(R.string.i18n_pages_tue), pageResources.getString(R.string.i18n_pages_wed), pageResources.getString(R.string.i18n_pages_thu), pageResources.getString(R.string.i18n_pages_fri), pageResources.getString(R.string.i18n_pages_sat), pageResources.getString(R.string.i18n_pages_sun))
                    (1..7).forEach { day ->
                        LiquidGlassChip(
                            label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                            selected = vm.ruleDaysOfWeek.contains(day),
                            onClick = {
                                vm.ruleDaysOfWeek = if (vm.ruleDaysOfWeek.contains(day)) {
                                    vm.ruleDaysOfWeek - day
                                } else {
                                    (vm.ruleDaysOfWeek + day).sorted()
                                }
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 拦截消息
            LiquidGlassTextField(
                value = vm.ruleInterceptMessage,
                onValueChange = { vm.ruleInterceptMessage = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_blocking_message)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 白名单
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_allowed_apps, vm.ruleWhitelistApps.size.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onShowWhitelistPicker) {
                    Text(pageResources.getString(R.string.i18n_pages_select))
                }
            }

            if (vm.ruleWhitelistApps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vm.ruleWhitelistApps.forEach { packageName ->
                        val appName = remember(packageName) {
                            try {
                                val appInfo = app.packageManager.getApplicationInfo(packageName, 0)
                                app.packageManager.getApplicationLabel(appInfo).toString()
                            } catch (e: Exception) {
                                packageName.split(".").lastOrNull() ?: packageName
                            }
                        }
                        LiquidGlassChip(
                            label = appName,
                            selected = true,
                            onClick = { vm.removeFromRuleWhitelist(packageName) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(pageResources.getString(R.string.i18n_pages_save))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WhitelistPickerDialog(
    currentWhitelist: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var selectedApps by remember { mutableStateOf(currentWhitelist.toSet()) }
    val appInfoMap by appInfoMapFlow.collectAsState()
    val vm = viewModel<FocusModeVm>()

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pageResources.getString(R.string.i18n_pages_choose_allowed_apps)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 搜索框
                LiquidGlassTextField(
                    value = vm.whitelistSearchQuery,
                    onValueChange = { vm.whitelistSearchQuery = it },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_search_apps)) },
                    leadingIcon = { Icon(PerfIcon.Search, null) },
                    trailingIcon = {
                        if (vm.whitelistSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { vm.whitelistSearchQuery = "" }) {
                                Icon(PerfIcon.Close, pageResources.getString(R.string.i18n_pages_clear))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 系统应用开关
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.showSystemAppsInWhitelist = !vm.showSystemAppsInWhitelist }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_show_system_apps))
                    Switch(
                        checked = vm.showSystemAppsInWhitelist,
                        onCheckedChange = { vm.showSystemAppsInWhitelist = it }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 应用列表
                LazyColumn {
                    items(
                        appInfoMap.values
                            .filterNot { !vm.showSystemAppsInWhitelist && it.isSystem }
                            .filter { appInfo ->
                                if (vm.whitelistSearchQuery.isBlank()) {
                                    !appInfo.hidden
                                } else {
                                    !appInfo.hidden && (
                                        appInfo.name.contains(vm.whitelistSearchQuery, ignoreCase = true) ||
                                        appInfo.id.contains(vm.whitelistSearchQuery, ignoreCase = true)
                                    )
                                }
                            }
                            .sortedBy { it.name }
                            .toList()
                    ) { appInfo ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedApps = if (selectedApps.contains(appInfo.id)) {
                                        selectedApps - appInfo.id
                                    } else {
                                        selectedApps + appInfo.id
                                    }
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            Checkbox(
                                checked = selectedApps.contains(appInfo.id),
                                onCheckedChange = {
                                    selectedApps = if (it) {
                                        selectedApps + appInfo.id
                                    } else {
                                        selectedApps - appInfo.id
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppIcon(appId = appInfo.id)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = appInfo.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = appInfo.id,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedApps.toList()) }) {
                Text(pageResources.getString(R.string.i18n_pages_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(pageResources.getString(R.string.i18n_pages_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LockRuleSheet(
    vm: FocusModeVm,
    rule: FocusRule,
    onDismiss: () -> Unit,
    onLock: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = if (rule.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_rule),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = pageResources.getString(R.string.i18n_pages_a_locked_rule_cannot_be_turned),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )

            if (rule.isCurrentlyLocked) {
                val remainingMinutes = ((rule.lockEndTime - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
                Text(
                    text = pageResources.getString(R.string.i18n_pages_time_remaining, if (remainingMinutes >= 60) pageResources.getString(R.string.i18n_pages_h_min, (remainingMinutes / 60).toString(), (remainingMinutes % 60).toString()) else pageResources.getString(R.string.i18n_pages_min, remainingMinutes.toString())),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 预设时长
            val presets = listOf(
                480 to pageResources.getString(R.string.i18n_pages_8_hours),
                1440 to pageResources.getString(R.string.i18n_pages_1_day),
                4320 to pageResources.getString(R.string.i18n_pages_3_days)
            )
            presets.forEach { (minutes, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            vm.lockState.selectedLockDuration = minutes
                            vm.lockState.isCustomLockDuration = false
                        }
                        .padding(vertical = 12.dp)
                ) {
                    Checkbox(
                        checked = !vm.lockState.isCustomLockDuration && vm.lockState.selectedLockDuration == minutes,
                        onCheckedChange = {
                            vm.lockState.selectedLockDuration = minutes
                            vm.lockState.isCustomLockDuration = false
                        }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label)
                }
            }

            // 自定义时长
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.lockState.isCustomLockDuration = true }
                    .padding(vertical = 12.dp)
            ) {
                Checkbox(
                    checked = vm.lockState.isCustomLockDuration,
                    onCheckedChange = { vm.lockState.isCustomLockDuration = it }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(pageResources.getString(R.string.i18n_pages_custom))
            }

            if (vm.lockState.isCustomLockDuration) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LiquidGlassTextField(
                        value = vm.lockState.customLockDaysText,
                        onValueChange = { vm.lockState.customLockDaysText = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_days)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    LiquidGlassTextField(
                        value = vm.lockState.customLockHoursText,
                        onValueChange = { vm.lockState.customLockHoursText = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onLock,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (rule.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_confirm_lock))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
