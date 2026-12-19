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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlBlockerLock
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.appInfoMapFlow

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
fun UrlGroupCard(
    group: UrlRuleGroup,
    rules: List<UrlTimeRule>,
    urlRules: List<UrlBlockRule>,
    globalLock: UrlBlockerLock?,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onAddTimeRule: () -> Unit,
    onTimeRuleEdit: (UrlTimeRule) -> Unit,
    onTimeRuleDelete: (UrlTimeRule) -> Unit,
    onTimeRuleLock: (UrlTimeRule) -> Unit,
    onAddUrlRule: () -> Unit,
    onEditUrlRule: (UrlBlockRule) -> Unit,
    onDeleteUrlRule: (UrlBlockRule) -> Unit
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
            // 组头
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
                    if (group.isCurrentlyLocked) {
                        val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(group.lockEndTime))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Switch(
                    checked = group.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = !group.isCurrentlyLocked && globalLock?.isCurrentlyLocked != true
                )
            }

            // 网址规则列表
            if (urlRules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pageResources.getString(R.string.i18n_pages_urls, urlRules.size.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                urlRules.forEach { urlRule ->
                    UrlInGroupRow(
                        rule = urlRule,
                        onEdit = { onEditUrlRule(urlRule) },
                        onDelete = { onDeleteUrlRule(urlRule) }
                    )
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

                rules.forEach { rule ->
                    TimeRuleRow(
                        rule = rule,
                        onEdit = { onTimeRuleEdit(rule) },
                        onDelete = { onTimeRuleDelete(rule) },
                        onLock = { onTimeRuleLock(rule) }
                    )
                }
            }

            // 操作按钮
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!group.isCurrentlyLocked) {
                    TextButton(onClick = onAddUrlRule) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_url))
                    }
                    
                    TextButton(onClick = onAddTimeRule) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_time))
                    }
                }
                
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
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule_group)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule_group_and_all, group.name)) },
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
fun UrlItemCard(
    rule: UrlBlockRule,
    timeRules: List<UrlTimeRule>,
    globalLock: UrlBlockerLock?,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onAddTimeRule: () -> Unit,
    onTimeRuleEdit: (UrlTimeRule) -> Unit,
    onTimeRuleDelete: (UrlTimeRule) -> Unit,
    onTimeRuleLock: (UrlTimeRule) -> Unit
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
            // 规则头
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = rule.name.ifBlank { rule.pattern },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (rule.isCurrentlyLocked) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Text(
                        text = rule.pattern,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rule.isCurrentlyLocked) {
                        val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(rule.lockEndTime))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = !rule.isCurrentlyLocked && globalLock?.isCurrentlyLocked != true
                )
            }

            // 时间规则列表
            if (timeRules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pageResources.getString(R.string.i18n_pages_time_rules, timeRules.size.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                timeRules.forEach { tr ->
                    TimeRuleRow(
                        rule = tr,
                        onEdit = { onTimeRuleEdit(tr) },
                        onDelete = { onTimeRuleDelete(tr) },
                        onLock = { onTimeRuleLock(tr) }
                    )
                }
            }

            // 操作按钮
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!rule.isCurrentlyLocked) {
                    TextButton(onClick = onAddTimeRule) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_time_rules_8102e4))
                    }
                }
                
                TextButton(onClick = onLock) {
                    Icon(
                        PerfIcon.Lock,
                        contentDescription = null,
                        tint = if (rule.isCurrentlyLocked) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (rule.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock))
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
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_rule)) },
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
fun UrlInGroupRow(
    rule: UrlBlockRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.name.ifBlank { rule.pattern },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rule.pattern,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!rule.isCurrentlyLocked) {
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(
                    PerfIcon.Delete,
                    contentDescription = pageResources.getString(R.string.i18n_pages_delete_from_group),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                )
            }
        }

        Switch(
            checked = rule.enabled,
            onCheckedChange = { /* 内部逻辑处理 */ },
            enabled = false // 只读展示，通过 Edit 修改
        )
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_remove_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule_862920, rule.pattern)) },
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
fun TimeRuleRow(
    rule: UrlTimeRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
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
                val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(rule.lockEndTime))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        IconButton(onClick = onLock) {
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
            onCheckedChange = { /* 内部逻辑处理 */ },
            enabled = false // 只读展示，通过 Edit 修改
        )
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_time_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_time_rule)) },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlGroupEditorSheet(
    vm: UrlBlockVm,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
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
                text = if (vm.editingGroup != null) {
                    if (isLocked) pageResources.getString(R.string.i18n_pages_view_rule_group_locked) else pageResources.getString(R.string.i18n_pages_edit_rule_group)
                } else pageResources.getString(R.string.i18n_pages_add_rule_group),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassTextField(
                value = vm.groupName,
                onValueChange = { vm.groupName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_rule_group_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_video_sites)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLocked
            )

            Spacer(modifier = Modifier.height(16.dp))

            LiquidGlassTextField(
                value = vm.groupQuickUrls,
                onValueChange = { vm.groupQuickUrls = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_add_urls_in_bulk_optional)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_one_per_line_for_example_nbilibili)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                minLines = 3,
                maxLines = 5,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UrlRuleEditorSheet(
    vm: UrlBlockVm,
    allGroups: List<UrlRuleGroup>,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            item {
                Text(
                    text = if (vm.editingUrlRule != null) {
                        if (isLocked) pageResources.getString(R.string.i18n_pages_view_rule_locked) else pageResources.getString(R.string.i18n_pages_edit_rule)
                    } else pageResources.getString(R.string.i18n_pages_add_rule),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(24.dp))

                LiquidGlassTextField(
                    value = vm.urlPattern,
                    onValueChange = { vm.urlPattern = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_url_pattern)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_bilibili_com)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLocked
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_omit_http_enter_a_domain_or),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                LiquidGlassTextField(
                    value = vm.urlName,
                    onValueChange = { vm.urlName = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_rule_name_optional)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_bilibili)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLocked
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 匹配模式
                Text(pageResources.getString(R.string.i18n_pages_match_method), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_domain),
                        selected = vm.urlMatchType == UrlBlockRule.MATCH_TYPE_DOMAIN,
                        onClick = { vm.urlMatchType = UrlBlockRule.MATCH_TYPE_DOMAIN },
                        enabled = !isLocked,
                    )
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_prefix),
                        selected = vm.urlMatchType == UrlBlockRule.MATCH_TYPE_PREFIX,
                        onClick = { vm.urlMatchType = UrlBlockRule.MATCH_TYPE_PREFIX },
                        enabled = !isLocked,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 所属组
                Text(pageResources.getString(R.string.i18n_pages_rule_group_8e9d26), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_no_group),
                        selected = vm.urlGroupId == 0L,
                        onClick = { vm.urlGroupId = 0L },
                        enabled = !isLocked,
                    )
                    allGroups.forEach { group ->
                        LiquidGlassChip(
                            label = group.name,
                            selected = vm.urlGroupId == group.id,
                            onClick = { vm.urlGroupId = group.id },
                            enabled = !isLocked,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))

                // ================== 时间规则设置 ==================
                Text(pageResources.getString(R.string.i18n_pages_schedule_when_blocking_applies), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                
                Spacer(modifier = Modifier.height(16.dp))

                // 模式选择
                Text(pageResources.getString(R.string.i18n_pages_rule_mode), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_blocked_time_window),
                        selected = !vm.timeRuleIsAllowMode,
                        onClick = { vm.timeRuleIsAllowMode = false },
                        enabled = !isLocked,
                    )
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_allowed_time_window_78bb3a),
                        selected = vm.timeRuleIsAllowMode,
                        onClick = { vm.timeRuleIsAllowMode = true },
                        enabled = !isLocked,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 时间段
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LiquidGlassTextField(
                        value = vm.timeRuleStartTime,
                        onValueChange = { vm.timeRuleStartTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked
                    )
                    LiquidGlassTextField(
                        value = vm.timeRuleEndTime,
                        onValueChange = { vm.timeRuleEndTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 星期选择
                Text(pageResources.getString(R.string.i18n_pages_active_days), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dayNames = listOf(pageResources.getString(R.string.i18n_pages_mon), pageResources.getString(R.string.i18n_pages_tue), pageResources.getString(R.string.i18n_pages_wed), pageResources.getString(R.string.i18n_pages_thu), pageResources.getString(R.string.i18n_pages_fri), pageResources.getString(R.string.i18n_pages_sat), pageResources.getString(R.string.i18n_pages_sun))
                    val currentDays = vm.timeRuleDaysOfWeek
                    (1..7).forEach { day ->
                        LiquidGlassChip(
                            label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                            selected = currentDays.contains(day),
                            onClick = {
                                val newDays = if (currentDays.contains(day)) {
                                    currentDays - day
                                } else {
                                    (currentDays + day).sorted()
                                }
                                vm.timeRuleDaysOfWeek = newDays
                            },
                            enabled = !isLocked,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (!isLocked) {
                    Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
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
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimeRuleEditorSheet(
    vm: UrlBlockVm,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showTemplateDialog by remember { mutableStateOf(false) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            item {
                Text(
                    text = if (vm.editingTimeRule != null) {
                        if (isLocked) pageResources.getString(R.string.i18n_pages_view_time_rule_locked) else pageResources.getString(R.string.i18n_pages_edit_time_rule)
                    } else pageResources.getString(R.string.i18n_pages_add_time_rule),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(24.dp))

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

                // 模式选择
                Text(pageResources.getString(R.string.i18n_pages_rule_mode), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_blocked_time_window),
                        selected = !vm.timeRuleIsAllowMode,
                        onClick = { vm.timeRuleIsAllowMode = false },
                        enabled = !isLocked,
                    )
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_allowed_time_window_78bb3a),
                        selected = vm.timeRuleIsAllowMode,
                        onClick = { vm.timeRuleIsAllowMode = true },
                        enabled = !isLocked,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 时间段
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LiquidGlassTextField(
                        value = vm.timeRuleStartTime,
                        onValueChange = { vm.timeRuleStartTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked
                    )
                    LiquidGlassTextField(
                        value = vm.timeRuleEndTime,
                        onValueChange = { vm.timeRuleEndTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 星期选择
                Text(pageResources.getString(R.string.i18n_pages_active_days), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dayNames = listOf(pageResources.getString(R.string.i18n_pages_mon), pageResources.getString(R.string.i18n_pages_tue), pageResources.getString(R.string.i18n_pages_wed), pageResources.getString(R.string.i18n_pages_thu), pageResources.getString(R.string.i18n_pages_fri), pageResources.getString(R.string.i18n_pages_sat), pageResources.getString(R.string.i18n_pages_sun))
                    val currentDays = vm.timeRuleDaysOfWeek
                    (1..7).forEach { day ->
                        LiquidGlassChip(
                            label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                            selected = currentDays.contains(day),
                            onClick = {
                                val newDays = if (currentDays.contains(day)) {
                                    currentDays - day
                                } else {
                                    (currentDays + day).sorted()
                                }
                                vm.timeRuleDaysOfWeek = newDays
                            },
                            enabled = !isLocked,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (!isLocked) {
                    Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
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

    if (showTemplateDialog) {
        TemplatePickerDialog(
            onDismiss = { showTemplateDialog = false },
            onSelect = { template ->
                vm.applyTimeTemplate(template)
                showTemplateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserListSheet(
    browsers: List<BrowserConfig>,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (BrowserConfig) -> Unit,
    onDelete: (BrowserConfig) -> Unit,
    onToggle: (BrowserConfig) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp) // Fixed height or use logic to fill appropriately
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_browser_compatibility),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onAdd) {
                    Icon(PerfIcon.Add, contentDescription = pageResources.getString(R.string.i18n_pages_add_browser))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn {
                items(browsers, key = { it.packageName }) { browser ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEdit(browser) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = browser.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                if (browser.isBuiltin) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = pageResources.getString(R.string.i18n_pages_built_in),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            Text(
                                text = browser.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!browser.isBuiltin) {
                            IconButton(onClick = { onDelete(browser) }) {
                                Icon(
                                    PerfIcon.Delete,
                                    contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                )
                            }
                        }

                        Switch(
                            checked = browser.enabled,
                            onCheckedChange = { onToggle(browser) }
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserEditSheet(
    vm: UrlBlockVm,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val isEditing = vm.editingBrowser != null
    val isBuiltin = vm.editingBrowser?.isBuiltin == true
    var showAppPicker by remember { mutableStateOf(false) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = if (isEditing) pageResources.getString(R.string.i18n_pages_edit_browser) else pageResources.getString(R.string.i18n_pages_add_browser),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            LiquidGlassTextField(
                value = vm.browserName,
                onValueChange = { vm.browserName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_browser_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_chrome)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassTextField(
                    value = vm.browserPackageName,
                    onValueChange = { if (!isBuiltin) vm.browserPackageName = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_package_name_a49504)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_com_android_chrome)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isBuiltin
                )
                if (!isBuiltin) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = { showAppPicker = true }) {
                        Text(pageResources.getString(R.string.i18n_pages_choose_app))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LiquidGlassTextField(
                value = vm.browserUrlBarId,
                onValueChange = { vm.browserUrlBarId = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_address_bar_node_id)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_com_android_chrome_id)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = pageResources.getString(R.string.i18n_pages_use_the_swipegap_snapshot_tool_to),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isEditing) pageResources.getString(R.string.i18n_pages_save_changes) else pageResources.getString(R.string.i18n_pages_add_browser))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAppPicker) {
        val appInfoMap by appInfoMapFlow.collectAsState()
        AppPickerDialog(
            currentApps = emptyList(),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                val pkg = selected.firstOrNull()
                if (pkg != null) {
                    vm.browserPackageName = pkg
                    if (vm.browserName.isBlank()) {
                        vm.browserName = appInfoMap[pkg]?.name ?: ""
                    }
                }
                showAppPicker = false
            },
            singleSelect = true
        )
    }
}
