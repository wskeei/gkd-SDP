package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.AppBlockerLock
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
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
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object AppBlockerRoute : NavKey

@Composable
fun AppBlockerPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AppBlockerVm>()
    val allGroups by vm.allGroupsFlow.collectAsState()
    val allRules by vm.allRulesFlow.collectAsState()
    val globalLock by vm.globalLockFlow.collectAsState()

    var showGlobalLockSheet by remember { mutableStateOf(false) }
    var showGroupLockSheet by remember { mutableStateOf(false) }
    var showRuleLockSheet by remember { mutableStateOf(false) }
    var lockTargetGroup by remember { mutableStateOf<AppGroup?>(null) }
    var lockTargetRule by remember { mutableStateOf<BlockTimeRule?>(null) }

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_app_blocking)) },
                actions = {
                    // 全局锁定按钮
                    IconButton(onClick = { showGlobalLockSheet = true }) {
                        Icon(
                            PerfIcon.Lock,
                            contentDescription = pageResources.getString(R.string.i18n_pages_global_lock),
                            tint = if (globalLock?.isCurrentlyLocked == true) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.scaffoldPadding(padding)) {
            item(key = "self_control_runtime_status") {
                SelfControlRuntimeStatusCard()
                Spacer(modifier = Modifier.height(12.dp))
            }
            item(key = "auto_reenable_notice") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .itemPadding(),
                    colors = surfaceCardColors
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_automatic_re_enabling_is_always_on),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_interval_0_240_minutes_you_can),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 全局锁定状态提示
            if (globalLock?.isCurrentlyLocked == true) {
                item(key = "global_lock_status") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .itemPadding(),
                        colors = surfaceCardColors
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(PerfIcon.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_global_lock_active),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val remainingMinutes = ((globalLock!!.lockEndTime - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_remaining, if (remainingMinutes >= 60) pageResources.getString(R.string.i18n_pages_h_min, (remainingMinutes / 60).toString(), (remainingMinutes % 60).toString()) else pageResources.getString(R.string.i18n_pages_min, remainingMinutes.toString())),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // 应用组列表
            item(key = "groups_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .itemPadding(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_app_groups, allGroups.size.toString()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        vm.resetGroupForm()
                        vm.showGroupEditor = true
                    }) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add))
                    }
                }
            }

            if (allGroups.isEmpty()) {
                item(key = "no_groups") {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_app_groups),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                }
            } else {
                items(allGroups, key = { "group_${it.id}" }) { group ->
                    AppGroupCard(
                        group = group,
                        rules = allRules.filter {
                            it.targetType == BlockTimeRule.TARGET_TYPE_GROUP &&
                            it.targetId == group.id.toString()
                        },
                        globalLock = globalLock,
                        onToggleEnabled = { vm.toggleGroupEnabled(group) },
                        onEdit = {
                            vm.loadGroupForEdit(group)
                        },
                        onDelete = { vm.deleteGroup(group) },
                        onLock = {
                            lockTargetGroup = group
                            showGroupLockSheet = true
                        },
                        onAddRule = {
                            vm.resetRuleForm()
                            vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_GROUP
                            vm.ruleTargetId = group.id.toString()
                            vm.showRuleEditor = true
                        },
                        onAddApps = {
                            vm.loadGroupForEdit(group, AppBlockerVm.GroupEditorMode.AppendApps)
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            item(key = "spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 单独应用规则列表
            item(key = "app_rules_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .itemPadding(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_individual_apps),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        vm.resetRuleForm()
                        vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_APP
                        vm.showRuleEditor = true
                    }) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add))
                    }
                }
            }

            val appRules = allRules.filter { it.targetType == BlockTimeRule.TARGET_TYPE_APP }
            if (appRules.isEmpty()) {
                item(key = "no_app_rules") {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_individual_app_rules),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                }
            } else {
                // 按应用分组显示
                val rulesByApp = appRules.groupBy { it.targetId }
                rulesByApp.forEach { (packageName, rules) ->
                    item(key = "app_$packageName") {
                        AppRulesCard(
                            packageName = packageName,
                            rules = rules,
                            onToggleEnabled = { vm.toggleRuleEnabled(it) },
                            onEdit = { vm.loadRuleForEdit(it) },
                            onDelete = { vm.deleteRule(it) },
                            onLock = {
                                lockTargetRule = it
                                showRuleLockSheet = true
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    // 应用组编辑器
    if (vm.showGroupEditor) {
        val isLocked = globalLock?.isCurrentlyLocked == true || vm.editingGroup?.isCurrentlyLocked == true
        GroupEditorSheet(
            vm = vm,
            isLocked = isLocked,
            onDismiss = { vm.resetGroupForm() },
            onSave = { vm.saveGroup() }
        )
    }

    // 规则编辑器
    if (vm.showRuleEditor) {
        val targetIsLocked = if (vm.ruleTargetType == BlockTimeRule.TARGET_TYPE_GROUP) {
            allGroups.find { it.id == vm.ruleTargetId.toLongOrNull() }?.isCurrentlyLocked == true
        } else false
        val isLocked = globalLock?.isCurrentlyLocked == true || vm.editingRule?.isCurrentlyLocked == true || targetIsLocked
        RuleEditorSheet(
            vm = vm,
            allGroups = allGroups,
            isLocked = isLocked,
            onDismiss = { vm.resetRuleForm() },
            onSave = { vm.saveRule() }
        )
    }

    // 全局锁定 Sheet
    if (showGlobalLockSheet) {
        BlockerLockSheet(
            title = if (globalLock?.isCurrentlyLocked == true) pageResources.getString(R.string.i18n_pages_extend_global_lock) else pageResources.getString(R.string.i18n_pages_global_lock),
            description = pageResources.getString(R.string.i18n_pages_while_locked_you_can_add_apps),
            currentLockEndTime = globalLock?.lockEndTime,
            state = vm.lockState,
            onDismiss = { showGlobalLockSheet = false },
            onLock = {
                vm.lockGlobal()
                showGlobalLockSheet = false
            }
        )
    }

    // 应用组锁定 Sheet
    if (showGroupLockSheet && lockTargetGroup != null) {
        BlockerLockSheet(
            title = if (lockTargetGroup!!.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_app_group),
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_app_group_cannot),
            currentLockEndTime = if (lockTargetGroup!!.isCurrentlyLocked) lockTargetGroup!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showGroupLockSheet = false
                lockTargetGroup = null
            },
            onLock = {
                vm.lockGroup(lockTargetGroup!!)
                showGroupLockSheet = false
                lockTargetGroup = null
            }
        )
    }

    // 规则锁定 Sheet
    if (showRuleLockSheet && lockTargetRule != null) {
        BlockerLockSheet(
            title = if (lockTargetRule!!.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_rule),
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_rule_cannot_be),
            currentLockEndTime = if (lockTargetRule!!.isCurrentlyLocked) lockTargetRule!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showRuleLockSheet = false
                lockTargetRule = null
            },
            onLock = {
                vm.lockRule(lockTargetRule!!)
                showRuleLockSheet = false
                lockTargetRule = null
            }
        )
    }
}

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
private fun AppGroupCard(
    group: AppGroup,
    rules: List<BlockTimeRule>,
    globalLock: AppBlockerLock?,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onAddRule: () -> Unit,
    onAddApps: () -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 应用组头部
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (group.isCurrentlyLocked) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_apps, group.getAppList().size.toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        if (group.isCurrentlyLocked) {
                            val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(group.lockEndTime))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_enabled_time_rules, (rules.count { it.enabled }).toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    when {
                        !group.enabled -> Text(
                            text = pageResources.getString(R.string.i18n_pages_app_group_off),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        rules.isEmpty() || rules.none { it.enabled } -> Text(
                            text = pageResources.getString(R.string.i18n_pages_not_active_yet_add_a_time),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        rules.any {
                            it.enabled &&
                                (!AppBlockerDecisionPolicy.isValidTime(it.startTime) ||
                                    !AppBlockerDecisionPolicy.isValidTime(it.endTime) ||
                                    !AppBlockerDecisionPolicy.isValidDays(it.daysOfWeek))
                        } -> Text(
                            text = pageResources.getString(R.string.i18n_pages_a_time_rule_has_an_invalid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        rules.none { it.enabled && it.isActiveNow() } -> Text(
                            text = pageResources.getString(R.string.i18n_pages_configured_not_blocking_at_this_time),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Switch(
                    checked = group.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = !group.isCurrentlyLocked && globalLock?.isCurrentlyLocked != true
                )
            }

            // 显示应用列表
            val appList = group.getAppList()
            if (appList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_apps_511acd, appList.size.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    appList.forEach { packageName ->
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
                            onClick = { /* 只读显示，点击无操作或可跳转 */ },
                            enabled = true,
                        )
                    }
                }
            }

            // 时间规则列表
            if (rules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pageResources.getString(R.string.i18n_pages_time_rules, rules.size.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                rules.forEach { rule ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (rule.isAllowMode) "✓" else "🚫",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${rule.formatTimeRange()} ${rule.formatDaysOfWeek()}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (rule.isAllowMode) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_allowed_time_window),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (rule.isCurrentlyLocked) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_locked),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { /* 规则的开关在 AppRulesCard 中处理 */ },
                            enabled = false
                        )
                    }
                }
            }

            // 操作按钮
            // 操作按钮区域
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!group.isCurrentlyLocked && globalLock?.isCurrentlyLocked != true) {
                    TextButton(onClick = onAddApps) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add_app))
                    }
                }

                // 添加规则按钮 - 仅未锁定时显示
                if (!group.isCurrentlyLocked && globalLock?.isCurrentlyLocked != true) {
                    TextButton(onClick = onAddRule) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add_rule))
                    }
                }
                
                // 锁定按钮 - 始终显示（可延长锁定）
                TextButton(onClick = onLock) {
                    Icon(
                        PerfIcon.Lock, 
                        contentDescription = null,
                        tint = if (group.isCurrentlyLocked) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (group.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock))
                }
                
                // 删除按钮 - 仅未锁定时显示
                if (!group.isCurrentlyLocked) {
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
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_app_group)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_app_group_and_its, group.name)) },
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

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
private fun AppRulesCard(
    packageName: String,
    rules: List<BlockTimeRule>,
    onToggleEnabled: (BlockTimeRule) -> Unit,
    onEdit: (BlockTimeRule) -> Unit,
    onDelete: (BlockTimeRule) -> Unit,
    onLock: (BlockTimeRule) -> Unit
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
                AppIcon(appId = packageName)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_time_rules_d09b16, rules.size.toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_enabled_rules, (rules.count { it.enabled }).toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    when {
                        rules.none { it.enabled } -> Text(
                            text = pageResources.getString(R.string.i18n_pages_not_active_yet_enable_a_time),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        rules.any {
                            it.enabled &&
                                (!AppBlockerDecisionPolicy.isValidTime(it.startTime) ||
                                    !AppBlockerDecisionPolicy.isValidTime(it.endTime) ||
                                    !AppBlockerDecisionPolicy.isValidDays(it.daysOfWeek))
                        } -> Text(
                            text = pageResources.getString(R.string.i18n_pages_a_time_rule_has_an_invalid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        rules.none { it.enabled && it.isActiveNow() } -> Text(
                            text = pageResources.getString(R.string.i18n_pages_configured_not_blocking_at_this_time),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            // 显示规则列表
            rules.forEach { rule ->
                var showDeleteConfirm by remember { mutableStateOf(false) }
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEdit(rule) }
                        .padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (rule.isAllowMode) "✓" else "🚫",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${rule.formatTimeRange()} ${rule.formatDaysOfWeek()}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (rule.isAllowMode) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_allowed_time_window),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (rule.isCurrentlyLocked) {
                            // 显示锁定结束时间
                            val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(rule.lockEndTime))
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    
                    // 操作按钮 - 锁定按钮始终显示（可延长锁定）
                    IconButton(onClick = { onLock(rule) }) {
                        Icon(
                            PerfIcon.Lock,
                            contentDescription = if (rule.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock),
                            tint = if (rule.isCurrentlyLocked) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            }
                        )
                    }
                    
                    // 删除按钮仅在未锁定时显示
                    if (!rule.isCurrentlyLocked) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                PerfIcon.Delete,
                                contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    
                    Switch(
                        checked = rule.enabled,
                        onCheckedChange = { onToggleEnabled(rule) },
                        enabled = !rule.isCurrentlyLocked
                    )
                }
                
                // 删除确认对话框
                if (showDeleteConfirm) {
                    LiquidGlassAlertDialog(
                        onDismissRequest = { showDeleteConfirm = false },
                        title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule)) },
                        text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_time_rule)) },
                        confirmButton = {
                            TextButton(onClick = {
                                onDelete(rule)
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GroupEditorSheet(
    vm: AppBlockerVm,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showAppPicker by remember { mutableStateOf(false) }
    val pickerConfig = remember(vm.groupApps, vm.groupEditorMode) {
        AppBlockerVm.buildGroupPickerConfig(
            currentApps = vm.groupApps,
            mode = vm.groupEditorMode,
        )
    }
    val isAppendMode = vm.groupEditorMode == AppBlockerVm.GroupEditorMode.AppendApps
    val isExistingGroup = vm.editingGroup != null
    val appsReadOnly = isExistingGroup
    val canOpenAppPicker = !isLocked && (!isExistingGroup || isAppendMode)
    val scrollState = rememberScrollState()
    val blockTopEdgeUpwardSwipe = remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    AppBlockerEditorPolicy.shouldConsumeTopEdgeUpwardSwipe(
                        firstVisibleItemIndex = 0,
                        firstVisibleItemScrollOffset = scrollState.value,
                        availableY = available.y,
                    )
                ) {
                    return Offset(x = 0f, y = available.y)
                }
                return Offset.Zero
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
    )

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockTopEdgeUpwardSwipe)
                .verticalScroll(scrollState)
                .padding(16.dp)
        ) {
            Text(
                text = when {
                    vm.editingGroup == null -> pageResources.getString(R.string.i18n_pages_add_app_group)
                    isLocked -> pageResources.getString(R.string.i18n_pages_view_app_group_locked)
                    isAppendMode -> pageResources.getString(R.string.i18n_pages_add_app)
                    else -> pageResources.getString(R.string.i18n_pages_edit_app_group)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassTextField(
                value = vm.groupName,
                onValueChange = { vm.groupName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_app_group_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_entertainment)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLocked && !isAppendMode
            )

            if (isExistingGroup) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_existing_apps_cannot_be_removed_individually),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_apps_511acd, vm.groupApps.size.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                if (canOpenAppPicker) {
                    TextButton(onClick = { showAppPicker = true }) {
                        Text(if (isAppendMode) pageResources.getString(R.string.i18n_pages_add_app) else pageResources.getString(R.string.i18n_pages_select))
                    }
                }
            }

            if (vm.groupApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vm.groupApps.forEach { packageName ->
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
                            onClick = {
                                if (!appsReadOnly && !isLocked) {
                                    vm.removeAppFromGroup(packageName)
                                }
                            },
                            enabled = !isLocked && !appsReadOnly,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (!isLocked) {
                Button(
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_save))
                }
            } else {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_ok))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            currentApps = pickerConfig.initialSelection,
            excludedApps = pickerConfig.excludedApps,
            titleText = if (isAppendMode) pageResources.getString(R.string.i18n_pages_add_app) else pageResources.getString(R.string.i18n_pages_choose_apps),
            emptyText = if (isAppendMode) pageResources.getString(R.string.i18n_pages_no_more_apps_to_add) else pageResources.getString(R.string.i18n_pages_no_matching_apps),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                vm.applyPickedApps(selected)
                showAppPicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorSheet(
    vm: AppBlockerVm,
    allGroups: List<AppGroup>,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showAppPicker by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val blockTopEdgeUpwardSwipe = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    AppBlockerEditorPolicy.shouldConsumeTopEdgeUpwardSwipe(
                        firstVisibleItemIndex = listState.firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                        availableY = available.y,
                    )
                ) {
                    return Offset(x = 0f, y = available.y)
                }
                return Offset.Zero
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
    )

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockTopEdgeUpwardSwipe)
                .padding(16.dp)
        ) {
            item {
                Text(
                    text = if (vm.editingRule != null) {
                        if (isLocked) pageResources.getString(R.string.i18n_pages_view_rule_locked) else pageResources.getString(R.string.i18n_pages_edit_rule)
                    } else pageResources.getString(R.string.i18n_pages_add_rule),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 拦截对象类型选择
                Text(
                    text = pageResources.getString(R.string.i18n_pages_block_target),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_individual_apps),
                        selected = vm.ruleTargetType == BlockTimeRule.TARGET_TYPE_APP,
                        onClick = {
                            vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_APP
                            vm.ruleTargetId = ""
                        },
                        enabled = !isLocked,
                    )
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_app_group),
                        selected = vm.ruleTargetType == BlockTimeRule.TARGET_TYPE_GROUP,
                        onClick = {
                            vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_GROUP
                            vm.ruleTargetId = ""
                        },
                        enabled = !isLocked,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 选择具体对象
                if (vm.ruleTargetType == BlockTimeRule.TARGET_TYPE_APP) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (vm.ruleTargetId.isBlank()) pageResources.getString(R.string.i18n_pages_no_app_selected) else {
                                try {
                                    val appInfo = app.packageManager.getApplicationInfo(vm.ruleTargetId, 0)
                                    app.packageManager.getApplicationLabel(appInfo).toString()
                                } catch (e: Exception) {
                                    vm.ruleTargetId
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { showAppPicker = true },
                            enabled = !isLocked
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_choose_app))
                        }
                    }
                } else {
                    // 应用组选择
                    if (allGroups.isEmpty()) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_no_app_groups_yet_create_one),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_choose_app_group),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allGroups.forEach { group ->
                                LiquidGlassChip(
                                    label = group.name,
                                    selected = vm.ruleTargetId == group.id.toString(),
                                    onClick = { vm.ruleTargetId = group.id.toString() },
                                    enabled = !isLocked,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 时间模板
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_time_template),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showTemplateDialog = true },
                        enabled = !isLocked
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_choose_template))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 模式选择（禁止/允许）
                Text(
                    text = pageResources.getString(R.string.i18n_pages_rule_mode),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_blocked_time_window),
                        selected = !vm.ruleIsAllowMode,
                        onClick = { vm.ruleIsAllowMode = false },
                        enabled = !isLocked,
                    )
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_allowed_time_window_78bb3a),
                        selected = vm.ruleIsAllowMode,
                        onClick = { vm.ruleIsAllowMode = true },
                        enabled = !isLocked,
                    )
                }
                if (vm.ruleIsAllowMode) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_allow_use_only_during_this_window),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // 时间段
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
                        singleLine = true,
                        enabled = !isLocked
                    )
                    LiquidGlassTextField(
                        value = vm.ruleEndTime,
                        onValueChange = { vm.ruleEndTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        placeholder = { Text("08:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked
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
                            enabled = !isLocked,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 拦截消息
                LiquidGlassTextField(
                    value = vm.ruleInterceptMessage,
                    onValueChange = { vm.ruleInterceptMessage = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_blocking_message)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_does_this_really_matter)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLocked
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (!isLocked) {
                    Button(
                        onClick = onSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_save))
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_ok))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            currentApps = if (vm.ruleTargetId.isBlank()) emptyList() else listOf(vm.ruleTargetId),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                vm.ruleTargetId = selected.firstOrNull() ?: ""
                showAppPicker = false
            },
            singleSelect = true
        )
    }

    if (showTemplateDialog) {
        TemplatePickerDialog(
            onDismiss = { showTemplateDialog = false },
            onSelect = { template ->
                vm.applyTemplate(template)
                showTemplateDialog = false
            }
        )
    }
}
