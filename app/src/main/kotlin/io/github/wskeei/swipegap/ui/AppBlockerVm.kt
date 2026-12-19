package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.data.AppBlockerLock
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.json
import io.github.wskeei.swipegap.util.toast

class AppBlockerVm : BaseViewModel() {
    enum class GroupEditorMode {
        Create,
        Edit,
        AppendApps,
    }

    data class GroupPickerConfig(
        val initialSelection: List<String>,
        val excludedApps: Set<String>,
    )

    val allGroupsFlow = AppBlockerEngine.allGroupsFlow
    val allRulesFlow = AppBlockerEngine.allRulesFlow
    val globalLockFlow = AppBlockerEngine.globalLockFlow

    // 编辑状态
    var editingGroup by mutableStateOf<AppGroup?>(null)
    var editingRule by mutableStateOf<BlockTimeRule?>(null)
    var showGroupEditor by mutableStateOf(false)
    var showRuleEditor by mutableStateOf(false)

    // 应用组表单
    var groupName by mutableStateOf("")
    var groupApps by mutableStateOf<List<String>>(emptyList())
    var groupEditorMode by mutableStateOf(GroupEditorMode.Create)

    // 规则表单
    var ruleTargetType by mutableIntStateOf(BlockTimeRule.TARGET_TYPE_APP)
    var ruleTargetId by mutableStateOf("")
    var ruleStartTime by mutableStateOf("22:00")
    var ruleEndTime by mutableStateOf("08:00")
    var ruleDaysOfWeek by mutableStateOf(listOf(1, 2, 3, 4, 5, 6, 7))
    var ruleInterceptMessage by mutableStateOf(pagesText(R.string.i18n_pages_does_this_really_matter))
    var ruleIsAllowMode by mutableStateOf(false)  // 是否为允许模式（反选）

    // 锁定时长选择
    internal val lockState = BlockerLockState()

    fun resetGroupForm() {
        editingGroup = null
        groupEditorMode = GroupEditorMode.Create
        groupName = ""
        groupApps = emptyList()
        showGroupEditor = false
    }

    fun loadGroupForEdit(
        group: AppGroup,
        mode: GroupEditorMode = GroupEditorMode.Edit,
    ) {
        editingGroup = group
        groupEditorMode = mode
        groupName = group.name
        groupApps = group.getAppList()
        showGroupEditor = true
    }

    fun saveGroup() = viewModelScope.launch(Dispatchers.IO) {
        if (groupName.isBlank()) {
            toast(pagesText(R.string.i18n_pages_enter_an_app_group_name))
            return@launch
        }
        if (groupApps.isEmpty()) {
            toast(pagesText(R.string.i18n_pages_add_at_least_one_app))
            return@launch
        }

        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_edit_while_the_global_lock))
            return@launch
        }
        if (editingGroup?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_this_group_is_locked_and_cannot))
            return@launch
        }

        val group = AppGroup(
            id = editingGroup?.id ?: 0,
            name = groupName.trim(),
            appIds = json.encodeToString(groupApps),
            enabled = editingGroup?.enabled ?: true,
            isLocked = editingGroup?.isLocked ?: false,
            lockEndTime = editingGroup?.lockEndTime ?: 0,
            orderIndex = editingGroup?.orderIndex ?: 0
        )

        DbSet.appGroupDao.insert(group)
        toast(if (editingGroup != null) pagesText(R.string.i18n_pages_app_group_updated) else pagesText(R.string.i18n_pages_app_group_added))
        resetGroupForm()
    }

    fun deleteGroup(group: AppGroup) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_delete_while_the_global_lock))
            return@launch
        }
        if (group.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_app_group_is_locked_and))
            return@launch
        }
        DbSet.appGroupDao.delete(group)
        // 同时删除该应用组的所有规则
        DbSet.blockTimeRuleDao.deleteByTarget(BlockTimeRule.TARGET_TYPE_GROUP, group.id.toString())
        toast(pagesText(R.string.i18n_pages_app_group_deleted))
    }

    fun toggleGroupEnabled(group: AppGroup) = viewModelScope.launch(Dispatchers.IO) {
        if (group.enabled && (group.isCurrentlyLocked || globalLockFlow.value?.isCurrentlyLocked == true)) {
            toast(pagesText(R.string.i18n_pages_this_app_group_is_locked_and_19c7b9))
            return@launch
        }
        val requestedEnabled = !group.enabled
        if (shouldConsumeDisableQuota(currentEnabled = group.enabled, requestedEnabled = requestedEnabled)) {
            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
            if (!attempt.allowed) {
                toast(quotaBlockedToast(attempt.limit))
                return@launch
            }
        }
        DbSet.appGroupDao.update(group.copy(enabled = requestedEnabled))
    }

    fun applyPickedApps(pickedApps: List<String>) {
        groupApps = AppBlockerEditorPolicy.resolveGroupApps(
            existingApps = groupApps,
            pickedApps = pickedApps,
            appendOnly = groupEditorMode == GroupEditorMode.AppendApps,
        )
    }

    fun removeAppFromGroup(packageName: String) {
        groupApps = groupApps - packageName
    }

    fun resetRuleForm() {
        editingRule = null
        ruleTargetType = BlockTimeRule.TARGET_TYPE_APP
        ruleTargetId = ""
        ruleStartTime = "22:00"
        ruleEndTime = "08:00"
        ruleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        ruleInterceptMessage = pagesText(R.string.i18n_pages_does_this_really_matter)
        ruleIsAllowMode = false
        showRuleEditor = false
    }

    fun loadRuleForEdit(rule: BlockTimeRule) {
        editingRule = rule
        ruleTargetType = rule.targetType
        ruleTargetId = rule.targetId
        ruleStartTime = rule.startTime
        ruleEndTime = rule.endTime
        ruleDaysOfWeek = rule.getDaysOfWeekList()
        ruleInterceptMessage = rule.interceptMessage
        ruleIsAllowMode = rule.isAllowMode
        showRuleEditor = true
    }

    fun applyTemplate(template: TimeTemplate) {
        ruleStartTime = template.startTime
        ruleEndTime = template.endTime
        ruleDaysOfWeek = template.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }
    }

    fun saveRule() = viewModelScope.launch(Dispatchers.IO) {
        if (ruleTargetId.isBlank()) {
            toast(pagesText(R.string.i18n_pages_choose_what_to_block))
            return@launch
        }
        if (ruleTargetType != BlockTimeRule.TARGET_TYPE_APP &&
            ruleTargetType != BlockTimeRule.TARGET_TYPE_GROUP
        ) {
            toast(pagesText(R.string.i18n_pages_invalid_block_target_type))
            return@launch
        }
        if (!AppBlockerDecisionPolicy.isValidTime(ruleStartTime) ||
            !AppBlockerDecisionPolicy.isValidTime(ruleEndTime)
        ) {
            toast(pagesText(R.string.i18n_pages_use_hh_mm_format_for_example))
            return@launch
        }
        if (ruleDaysOfWeek.isEmpty() || ruleDaysOfWeek.any { it !in 1..7 }) {
            toast(pagesText(R.string.i18n_pages_choose_at_least_one_active_day))
            return@launch
        }

        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_edit_while_the_global_lock))
            return@launch
        }
        if (editingRule?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot))
            return@launch
        }

        // 检查目标对象是否锁定
        if (ruleTargetType == BlockTimeRule.TARGET_TYPE_GROUP) {
            val groupId = ruleTargetId.toLongOrNull()
            if (groupId == null || groupId <= 0L) {
                toast(pagesText(R.string.i18n_pages_choose_a_valid_app_group))
                return@launch
            }
            val group = DbSet.appGroupDao.getById(groupId)
            if (group == null) {
                toast(pagesText(R.string.i18n_pages_target_app_group_does_not_exist))
                return@launch
            }
            if (group.isCurrentlyLocked) {
                toast(pagesText(R.string.i18n_pages_the_target_group_is_locked_its))
                return@launch
            }
        }

        val rule = BlockTimeRule(
            id = editingRule?.id ?: 0,
            targetType = ruleTargetType,
            targetId = ruleTargetId,
            startTime = ruleStartTime,
            endTime = ruleEndTime,
            daysOfWeek = ruleDaysOfWeek.joinToString(","),
            enabled = editingRule?.enabled ?: true,
            isLocked = editingRule?.isLocked ?: false,
            lockEndTime = editingRule?.lockEndTime ?: 0,
            createdAt = editingRule?.createdAt ?: System.currentTimeMillis(),
            interceptMessage = ruleInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) },
            isAllowMode = ruleIsAllowMode
        )

        DbSet.blockTimeRuleDao.insert(rule)
        toast(if (editingRule != null) pagesText(R.string.i18n_pages_rule_updated) else pagesText(R.string.i18n_pages_rule_added))
        resetRuleForm()
    }

    fun deleteRule(rule: BlockTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_delete_while_the_global_lock))
            return@launch
        }
        if (rule.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_7e2a34))
            return@launch
        }
        DbSet.blockTimeRuleDao.delete(rule)
        toast(pagesText(R.string.i18n_pages_rule_deleted))
    }

    fun toggleRuleEnabled(rule: BlockTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val requestedEnabled = !rule.enabled
        if (shouldConsumeDisableQuota(currentEnabled = rule.enabled, requestedEnabled = requestedEnabled)) {
            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
            if (!attempt.allowed) {
                toast(quotaBlockedToast(attempt.limit))
                return@launch
            }
        }
        DbSet.blockTimeRuleDao.update(rule.copy(enabled = requestedEnabled))
    }

    fun lockGlobal() = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val now = System.currentTimeMillis()
        val currentLock = globalLockFlow.value
        val currentEndTime = currentLock?.lockEndTime ?: now

        val newEndTime = if (currentEndTime > now) {
            currentEndTime + durationMillis  // 延长锁定
        } else {
            now + durationMillis  // 新锁定
        }

        val lock = AppBlockerLock(
            id = 1,
            isLocked = true,
            lockEndTime = newEndTime
        )

        DbSet.appBlockerLockDao.insert(lock)
        toast(pagesText(R.string.i18n_pages_global_lock_set))
    }

    fun lockGroup(group: AppGroup) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val now = System.currentTimeMillis()
        val currentEndTime = if (group.isCurrentlyLocked) group.lockEndTime else now

        val newEndTime = if (currentEndTime > now) {
            currentEndTime + durationMillis
        } else {
            now + durationMillis
        }

        val updatedGroup = group.copy(
            isLocked = true,
            lockEndTime = newEndTime,
            enabled = true  // 锁定时自动启用
        )

        DbSet.appGroupDao.update(updatedGroup)
        toast(pagesText(R.string.i18n_pages_app_group_locked))
    }

    fun lockRule(rule: BlockTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val now = System.currentTimeMillis()
        val currentEndTime = if (rule.isCurrentlyLocked) rule.lockEndTime else now

        val newEndTime = if (currentEndTime > now) {
            currentEndTime + durationMillis
        } else {
            now + durationMillis
        }

        val updatedRule = rule.copy(
            isLocked = true,
            lockEndTime = newEndTime,
            enabled = true
        )

        DbSet.blockTimeRuleDao.update(updatedRule)
        toast(pagesText(R.string.i18n_pages_rule_locked))
    }

    companion object {
        fun buildGroupPickerConfig(
            currentApps: List<String>,
            mode: GroupEditorMode,
        ): GroupPickerConfig {
            return if (mode == GroupEditorMode.Create) {
                GroupPickerConfig(
                    initialSelection = currentApps,
                    excludedApps = emptySet(),
                )
            } else {
                GroupPickerConfig(
                    initialSelection = emptyList(),
                    excludedApps = currentApps.toSet(),
                )
            }
        }

        fun shouldConsumeDisableQuota(currentEnabled: Boolean, requestedEnabled: Boolean): Boolean {
            return currentEnabled && !requestedEnabled
        }

        private fun quotaBlockedToast(limit: Int): String {
            return pagesText(R.string.i18n_pages_daily_turn_off_limit_reached_resets, limit)
        }
    }
}
