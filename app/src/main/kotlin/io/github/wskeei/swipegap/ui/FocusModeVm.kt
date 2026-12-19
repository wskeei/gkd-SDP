package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.json
import io.github.wskeei.swipegap.util.toast

class FocusModeVm : BaseViewModel() {
    companion object {
        fun ensureSelfWhitelisted(packages: List<String>, selfPackage: String = META.appId): List<String> {
            if (packages.contains(selfPackage)) return packages
            return listOf(selfPackage) + packages
        }
    }

    val allRulesFlow = FocusModeEngine.allRulesFlow
    val activeSessionFlow = FocusModeEngine.activeSessionFlow
    val isActiveFlow = FocusModeEngine.isActiveFlow
    val currentWhitelistFlow = FocusModeEngine.currentWhitelistFlow

    // 编辑状态
    var editingRule by mutableStateOf<FocusRule?>(null)
    var showRuleEditor by mutableStateOf(false)

    // 规则表单字段
    var ruleName by mutableStateOf("")
    var ruleType by mutableIntStateOf(FocusRule.RULE_TYPE_QUICK_START)  // 默认快速启动
    var ruleStartTime by mutableStateOf("22:00")
    var ruleEndTime by mutableStateOf("23:00")
    var ruleDaysOfWeek by mutableStateOf(listOf(1, 2, 3, 4, 5, 6, 7))
    var ruleDurationHours by mutableIntStateOf(0)
    var ruleDurationMinutes by mutableIntStateOf(30)
    var ruleWhitelistApps by mutableStateOf(ensureSelfWhitelisted(emptyList()))
    var ruleInterceptMessage by mutableStateOf(pagesText(R.string.i18n_pages_focus_on_the_present))
    var ruleIsLocked by mutableStateOf(false)
    var ruleLockDurationMinutes by mutableIntStateOf(30)

    val ruleTotalDurationMinutes: Int
        get() = ruleDurationHours * 60 + ruleDurationMinutes

    // 手动启动表单
    var manualHours by mutableIntStateOf(0)
    var manualMinutes by mutableIntStateOf(30)
    val totalDurationMinutes: Int
        get() = manualHours * 60 + manualMinutes

    var manualWhitelistApps by mutableStateOf(ensureSelfWhitelisted(emptyList()))
    var manualMessage by mutableStateOf(pagesText(R.string.i18n_pages_focus_on_the_present))
    var manualIsLocked by mutableStateOf(false)
    var manualLockDurationMinutes by mutableIntStateOf(30)

    // 锁定时长选择
    internal val lockState = BlockerLockState()

    // 白名单选择器搜索和过滤
    var whitelistSearchQuery by mutableStateOf("")
    var showSystemAppsInWhitelist by mutableStateOf(false)

    fun resetRuleForm() {
        editingRule = null
        ruleName = ""
        ruleType = FocusRule.RULE_TYPE_QUICK_START
        ruleStartTime = "22:00"
        ruleEndTime = "23:00"
        ruleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        ruleDurationHours = 0
        ruleDurationMinutes = 30
        ruleWhitelistApps = ensureSelfWhitelisted(emptyList())
        ruleInterceptMessage = pagesText(R.string.i18n_pages_focus_on_the_present)
        ruleIsLocked = false
        ruleLockDurationMinutes = 30
        showRuleEditor = false
    }

    fun loadRuleForEdit(rule: FocusRule) {
        editingRule = rule
        ruleName = rule.name
        ruleType = rule.ruleType
        ruleStartTime = rule.startTime
        ruleEndTime = rule.endTime
        ruleDaysOfWeek = rule.getDaysOfWeekList()
        ruleDurationHours = rule.durationMinutes / 60
        ruleDurationMinutes = rule.durationMinutes % 60
        ruleWhitelistApps = rule.getWhitelistPackages()
        ruleInterceptMessage = rule.interceptMessage
        ruleIsLocked = rule.isLocked
        ruleLockDurationMinutes = rule.lockDurationMinutes
        showRuleEditor = true
    }

    fun saveRule() = viewModelScope.launch(Dispatchers.IO) {
        if (ruleName.isBlank()) {
            toast(pagesText(R.string.i18n_pages_enter_a_rule_name))
            return@launch
        }

        // 快速启动模板验证时长
        if (ruleType == FocusRule.RULE_TYPE_QUICK_START && ruleTotalDurationMinutes < 5) {
            toast(pagesText(R.string.i18n_pages_focus_sessions_must_last_at_least))
            return@launch
        }

        val rule = FocusRule(
            id = editingRule?.id ?: 0,
            name = ruleName.trim(),
            ruleType = ruleType,
            startTime = ruleStartTime,
            endTime = ruleEndTime,
            durationMinutes = ruleTotalDurationMinutes,
            daysOfWeek = ruleDaysOfWeek.joinToString(","),
            enabled = editingRule?.enabled ?: true,
            whitelistApps = json.encodeToString(ruleWhitelistApps),
            interceptMessage = ruleInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_focus_on_the_present) },
            isLocked = editingRule?.isLocked ?: false,
            lockEndTime = editingRule?.lockEndTime ?: 0,
            lockDurationMinutes = ruleLockDurationMinutes,
            orderIndex = editingRule?.orderIndex ?: 0
        )

        DbSet.focusRuleDao.insert(rule)
        toast(if (editingRule != null) pagesText(R.string.i18n_pages_rule_updated) else pagesText(R.string.i18n_pages_rule_added))
        resetRuleForm()
    }

    fun deleteRule(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        if (rule.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_7e2a34))
            return@launch
        }
        DbSet.focusRuleDao.delete(rule)
        toast(pagesText(R.string.i18n_pages_rule_deleted))
    }

    fun toggleRuleEnabled(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        // 锁定状态下不允许关闭规则
        if (rule.enabled && rule.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_e27c08))
            return@launch
        }
        DbSet.focusRuleDao.update(rule.copy(enabled = !rule.enabled))
    }

    fun startManualSession() = viewModelScope.launch(Dispatchers.IO) {
        if (totalDurationMinutes < 5) {
            toast(pagesText(R.string.i18n_pages_focus_sessions_must_last_at_least))
            return@launch
        }

        FocusModeEngine.startManualSession(
            durationMinutes = totalDurationMinutes,
            whitelistApps = manualWhitelistApps,
            interceptMessage = manualMessage.ifBlank { pagesText(R.string.i18n_pages_focus_on_the_present) },
            isLocked = manualIsLocked,
            lockDurationMinutes = if (manualIsLocked) manualLockDurationMinutes else 0
        )
        toast(pagesText(R.string.i18n_pages_focus_session_started))
    }

    fun stopManualSession() = viewModelScope.launch(Dispatchers.IO) {
        val session = activeSessionFlow.value
        if (session?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_this_focus_session_is_locked_and))
            return@launch
        }
        FocusModeEngine.stopManualSession()
        toast(pagesText(R.string.i18n_pages_focus_session_ended))
    }

    fun lockRule(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val now = System.currentTimeMillis()
        val currentEndTime = if (rule.isCurrentlyLocked) rule.lockEndTime else now

        val newEndTime = if (currentEndTime > now) {
            currentEndTime + durationMillis  // 延长锁定
        } else {
            now + durationMillis  // 新锁定
        }

        val updatedRule = rule.copy(
            isLocked = true,
            lockEndTime = newEndTime,
            enabled = true  // 锁定时自动启用
        )

        DbSet.focusRuleDao.update(updatedRule)
        toast(pagesText(R.string.i18n_pages_rule_locked))
    }

    fun removeFromRuleWhitelist(packageName: String) {
        ruleWhitelistApps = ruleWhitelistApps - packageName
    }

    fun removeFromManualWhitelist(packageName: String) {
        manualWhitelistApps = manualWhitelistApps - packageName
    }

    /**
     * 从当前会话白名单中移除应用
     */
    fun removeFromSessionWhitelist(packageName: String) = viewModelScope.launch(Dispatchers.IO) {
        FocusModeEngine.removeFromWhitelist(packageName)
    }

    /**
     * 从快速启动模板启动专注会话
     */
    fun startQuickRule(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        if (!rule.isQuickStart) {
            toast(pagesText(R.string.i18n_pages_not_a_quick_start_template))
            return@launch
        }

        if (rule.durationMinutes < 5) {
            toast(pagesText(R.string.i18n_pages_focus_sessions_must_last_at_least))
            return@launch
        }

        FocusModeEngine.startManualSession(
            durationMinutes = rule.durationMinutes,
            whitelistApps = rule.getWhitelistPackages(),
            interceptMessage = rule.interceptMessage,
            isLocked = rule.isLocked,
            lockDurationMinutes = rule.lockDurationMinutes
        )
        toast(pagesText(R.string.i18n_pages_focus_session_started))
    }
}
