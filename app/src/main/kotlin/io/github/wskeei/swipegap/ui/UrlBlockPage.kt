package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object UrlBlockRoute : NavKey

@Composable
fun UrlBlockPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<UrlBlockVm>()
    
    val allGroups by vm.allGroupsFlow.collectAsState()
    val allUrlRules by vm.allUrlRulesFlow.collectAsState()
    val allTimeRules by vm.allTimeRulesFlow.collectAsState()
    val globalLock by vm.globalLockFlow.collectAsState()
    val browsers by vm.browsersFlow.collectAsState()

    var showGlobalLockSheet by remember { mutableStateOf(false) }
    var showGroupLockSheet by remember { mutableStateOf(false) }
    var showTimeRuleLockSheet by remember { mutableStateOf(false) }
    var showUrlRuleLockSheet by remember { mutableStateOf(false) }
    
    var lockTargetGroup by remember { mutableStateOf<UrlRuleGroup?>(null) }
    var lockTargetTimeRule by remember { mutableStateOf<UrlTimeRule?>(null) }
    var lockTargetUrlRule by remember { mutableStateOf<UrlBlockRule?>(null) }

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_url_blocking)) },
                actions = {
                    LiquidGlassActionCluster {
                        // 浏览器适配按钮
                        IconButton(onClick = { vm.showBrowserList = true }) {
                            Icon(
                                PerfIcon.Settings,
                                contentDescription = pageResources.getString(R.string.i18n_pages_browser_compatibility),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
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
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.scaffoldPadding(padding)) {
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

            // ================== 规则组 ==================
            item(key = "groups_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .itemPadding(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_rule_groups, allGroups.size.toString()),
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
                        text = pageResources.getString(R.string.i18n_pages_no_rule_groups),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                }
            } else {
                items(allGroups, key = { "group_${it.id}" }) { group ->
                    val groupTimeRules = allTimeRules.filter {
                        it.targetType == UrlTimeRule.TARGET_TYPE_GROUP &&
                        it.targetId == group.id
                    }
                    val groupUrlRules = allUrlRules.filter {
                        it.groupId == group.id
                    }
                    
                    UrlGroupCard(
                        group = group,
                        rules = groupTimeRules,
                        urlRules = groupUrlRules,
                        globalLock = globalLock,
                        onToggleEnabled = { vm.toggleGroupEnabled(group) },
                        onEdit = {
                            vm.loadGroupForEdit(group)
                            vm.showGroupEditor = true
                        },
                        onDelete = { vm.deleteGroup(group) },
                        onLock = {
                            lockTargetGroup = group
                            showGroupLockSheet = true
                        },
                        onAddTimeRule = {
                            vm.resetTimeRuleForm()
                            vm.timeRuleTargetType = UrlTimeRule.TARGET_TYPE_GROUP
                            vm.timeRuleTargetId = group.id
                            vm.showTimeRuleEditor = true
                        },
                        onTimeRuleEdit = { tr ->
                            vm.loadTimeRuleForEdit(tr)
                            vm.showTimeRuleEditor = true
                        },
                        onTimeRuleDelete = { vm.deleteTimeRule(it) },
                        onTimeRuleLock = { tr ->
                            lockTargetTimeRule = tr
                            showTimeRuleLockSheet = true
                        },
                        onAddUrlRule = {
                            vm.resetUrlForm()
                            vm.urlGroupId = group.id
                            vm.showUrlEditor = true
                        },
                        onEditUrlRule = { rule ->
                            vm.loadUrlForEdit(rule)
                            vm.showUrlEditor = true
                        },
                        onDeleteUrlRule = { rule ->
                            vm.deleteUrlRule(rule)
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            item(key = "spacer_groups") {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ================== 独立规则 ==================
            item(key = "rules_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .itemPadding(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_standalone_rules),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        vm.resetUrlForm()
                        vm.showUrlEditor = true
                    }) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add))
                    }
                }
            }

            // 过滤出未分组的规则 (groupId = 0)
            val standaloneRules = allUrlRules.filter { it.groupId == 0L }
            
            if (standaloneRules.isEmpty()) {
                item(key = "no_rules") {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_standalone_rules),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                }
            } else {
                items(standaloneRules, key = { "rule_${it.id}" }) { rule ->
                    val ruleTimeRules = allTimeRules.filter {
                        it.targetType == UrlTimeRule.TARGET_TYPE_RULE &&
                        it.targetId == rule.id
                    }
                    
                    UrlItemCard(
                        rule = rule,
                        timeRules = ruleTimeRules,
                        globalLock = globalLock,
                        onToggleEnabled = { vm.toggleUrlRuleEnabled(rule) },
                        onEdit = {
                            vm.loadUrlForEdit(rule)
                            vm.showUrlEditor = true
                        },
                        onDelete = { vm.deleteUrlRule(rule) },
                        onAddTimeRule = {
                            vm.resetTimeRuleForm()
                            vm.timeRuleTargetType = UrlTimeRule.TARGET_TYPE_RULE
                            vm.timeRuleTargetId = rule.id
                            vm.showTimeRuleEditor = true
                        },
                        onTimeRuleEdit = { tr ->
                            vm.loadTimeRuleForEdit(tr)
                            vm.showTimeRuleEditor = true
                        },
                        onTimeRuleDelete = { vm.deleteTimeRule(it) },
                        onTimeRuleLock = { tr ->
                            lockTargetTimeRule = tr
                            showTimeRuleLockSheet = true
                        },
                        onLock = {
                            lockTargetUrlRule = rule
                            showUrlRuleLockSheet = true
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            
            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    // ================== Editors ==================

    if (vm.showGroupEditor) {
        val isLocked = vm.editingGroup?.isCurrentlyLocked == true || globalLock?.isCurrentlyLocked == true
        UrlGroupEditorSheet(
            vm = vm,
            isLocked = isLocked,
            onDismiss = { vm.showGroupEditor = false },
            onSave = { 
                vm.saveGroup()
                vm.showGroupEditor = false 
            }
        )
    }

    if (vm.showUrlEditor) {
        val editingRule = vm.editingUrlRule
        val isLocked = globalLock?.isCurrentlyLocked == true || editingRule?.isCurrentlyLocked == true || (editingRule?.groupId ?: 0L > 0 && allGroups.find { it.id == editingRule?.groupId }?.isCurrentlyLocked == true)
        UrlRuleEditorSheet(
            vm = vm,
            allGroups = allGroups,
            isLocked = isLocked,
            onDismiss = { vm.showUrlEditor = false },
            onSave = { 
                vm.saveUrlRule()
                vm.showUrlEditor = false
            }
        )
    }
    
    if (vm.showTimeRuleEditor) {
        val editingTimeRule = vm.editingTimeRule
        val targetIsLocked = if (vm.timeRuleTargetType == UrlTimeRule.TARGET_TYPE_RULE) {
            allUrlRules.find { it.id == vm.timeRuleTargetId }?.isCurrentlyLocked == true
        } else {
            allGroups.find { it.id == vm.timeRuleTargetId }?.isCurrentlyLocked == true
        }
        val isLocked = globalLock?.isCurrentlyLocked == true || editingTimeRule?.isCurrentlyLocked == true || targetIsLocked
        
        TimeRuleEditorSheet(
            vm = vm,
            isLocked = isLocked,
            onDismiss = { vm.showTimeRuleEditor = false },
            onSave = {
                vm.saveTimeRule()
                vm.showTimeRuleEditor = false
            }
        )
    }

    if (vm.showBrowserList) {
        BrowserListSheet(
            browsers = browsers,
            onDismiss = { vm.showBrowserList = false },
            onAdd = {
                vm.resetBrowserForm()
                vm.showBrowserEditor = true
            },
            onEdit = { browser ->
                vm.loadBrowserForEdit(browser)
                vm.showBrowserEditor = true
            },
            onDelete = { vm.deleteBrowser(it) },
            onToggle = { vm.toggleBrowserEnabled(it) }
        )
    }

    if (vm.showBrowserEditor) {
        BrowserEditSheet(
            vm = vm,
            onDismiss = { vm.showBrowserEditor = false },
            onSave = {
                vm.saveBrowser()
                vm.showBrowserEditor = false
            }
        )
    }

    // ================== Locking Sheets ==================

    // 全局锁定 Sheet
    if (showGlobalLockSheet) {
        BlockerLockSheet(
            title = if (globalLock?.isCurrentlyLocked == true) pageResources.getString(R.string.i18n_pages_extend_global_lock) else pageResources.getString(R.string.i18n_pages_global_lock),
            description = pageResources.getString(R.string.i18n_pages_while_locked_you_can_add_rules),
            currentLockEndTime = globalLock?.lockEndTime,
            state = vm.lockState,
            onDismiss = { showGlobalLockSheet = false },
            onLock = {
                vm.lockGlobal()
                showGlobalLockSheet = false
            }
        )
    }

    // 规则组锁定 Sheet
    if (showGroupLockSheet && lockTargetGroup != null) {
        BlockerLockSheet(
            title = if (lockTargetGroup!!.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_rule_group),
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_rule_group_cannot),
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

    // 时间规则锁定 Sheet
    if (showTimeRuleLockSheet && lockTargetTimeRule != null) {
        BlockerLockSheet(
            title = if (lockTargetTimeRule!!.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_time_rule),
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_time_rule_cannot),
            currentLockEndTime = if (lockTargetTimeRule!!.isCurrentlyLocked) lockTargetTimeRule!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showTimeRuleLockSheet = false
                lockTargetTimeRule = null
            },
            onLock = {
                // UrlBlockVm needs a lockTimeRule method that accepts just the rule
                // Wait, UrlBlockVm.lockTimeRule in Task 2 was defined but needs to check its signature.
                // In Task 2 result: `lockTimeRule(rule: UrlTimeRule)` uses internal `calculateLockEndTime()`.
                // So it just takes the rule.
                vm.lockTimeRule(lockTargetTimeRule!!)
                showTimeRuleLockSheet = false
                lockTargetTimeRule = null
            }
        )
    }

    // 网址规则锁定 Sheet
    if (showUrlRuleLockSheet && lockTargetUrlRule != null) {
        BlockerLockSheet(
            title = if (lockTargetUrlRule!!.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_rule),
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_rule_cannot_be_c9a939),
            currentLockEndTime = if (lockTargetUrlRule!!.isCurrentlyLocked) lockTargetUrlRule!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showUrlRuleLockSheet = false
                lockTargetUrlRule = null
            },
            onLock = {
                vm.lockUrlRule(lockTargetUrlRule!!)
                showUrlRuleLockSheet = false
                lockTargetUrlRule = null
            }
        )
    }
}
