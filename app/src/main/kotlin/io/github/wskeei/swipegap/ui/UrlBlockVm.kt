package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlBlockerLock
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.toast

class UrlBlockVm : BaseViewModel() {

    // ======================== Flows ========================

    // 所有的规则组
    val allGroupsFlow = DbSet.urlRuleGroupDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 所有的时间规则
    val allTimeRulesFlow = DbSet.urlTimeRuleDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 所有的网址规则
    val allUrlRulesFlow = DbSet.urlBlockRuleDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 全局锁定状态
    val globalLockFlow = DbSet.urlBlockerLockDao.getLock()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // 浏览器配置（原有功能保留）
    val browsersFlow = DbSet.browserConfigDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ======================== UI States ========================

    // 编辑器显示状态
    var showGroupEditor by mutableStateOf(false)
    var showUrlEditor by mutableStateOf(false)
    var showTimeRuleEditor by mutableStateOf(false)
    var showBrowserEditor by mutableStateOf(false)
    var showBrowserList by mutableStateOf(false)

    // 当前编辑的对象
    var editingGroup by mutableStateOf<UrlRuleGroup?>(null)
    var editingUrlRule by mutableStateOf<UrlBlockRule?>(null)
    var editingTimeRule by mutableStateOf<UrlTimeRule?>(null)
    var editingBrowser by mutableStateOf<BrowserConfig?>(null)

    // 锁定时长选择
    internal val lockState = BlockerLockState()

    // --- 规则组表单 ---
    var groupName by mutableStateOf("")
    var groupQuickUrls by mutableStateOf("")

    // --- 网址规则表单 ---
    var urlPattern by mutableStateOf("")
    var urlMatchType by mutableIntStateOf(UrlBlockRule.MATCH_TYPE_DOMAIN)
    var urlName by mutableStateOf("")
    var urlRedirectUrl by mutableStateOf(UrlBlockRule.DEFAULT_REDIRECT_URL)
    var urlShowIntercept by mutableStateOf(true)
    var urlInterceptMessage by mutableStateOf(pagesText(R.string.i18n_pages_does_this_really_matter))
    var urlGroupId by mutableStateOf(0L)  // 0 表示未分组

    // --- 时间规则表单 ---
    var timeRuleTargetType by mutableIntStateOf(UrlTimeRule.TARGET_TYPE_RULE)
    var timeRuleTargetId by mutableStateOf(0L)
    var timeRuleStartTime by mutableStateOf("22:00")
    var timeRuleEndTime by mutableStateOf("08:00")
    var timeRuleDaysOfWeek by mutableStateOf(listOf(1, 2, 3, 4, 5, 6, 7))
    var timeRuleInterceptMsg by mutableStateOf(pagesText(R.string.i18n_pages_does_this_really_matter))
    var timeRuleIsAllowMode by mutableStateOf(false)

    // --- 浏览器表单 ---
    var browserName by mutableStateOf("")
    var browserPackageName by mutableStateOf("")
    var browserUrlBarId by mutableStateOf("")

    // ======================== 规则组 Logic ========================

    fun resetGroupForm() {
        editingGroup = null
        groupName = ""
        groupQuickUrls = ""
        showGroupEditor = false
    }

    fun loadGroupForEdit(group: UrlRuleGroup) {
        editingGroup = group
        groupName = group.name
        showGroupEditor = true
    }

    fun saveGroup() = viewModelScope.launch(Dispatchers.IO) {
        if (groupName.isBlank()) {
            toast(pagesText(R.string.i18n_pages_enter_a_rule_group_name))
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

        val group = UrlRuleGroup(
            id = editingGroup?.id ?: 0,
            name = groupName.trim(),
            enabled = editingGroup?.enabled ?: true,
            isLocked = editingGroup?.isLocked ?: false,
            lockEndTime = editingGroup?.lockEndTime ?: 0,
            orderIndex = editingGroup?.orderIndex ?: 0
        )

        val groupId = DbSet.urlRuleGroupDao.insert(group)

        // 批量添加网址
        val urls = groupQuickUrls.split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        urls.forEach { url ->
            val rule = UrlBlockRule(
                pattern = url,
                name = url,
                groupId = groupId
            )
            DbSet.urlBlockRuleDao.insert(rule)
        }

        toast(if (editingGroup != null) pagesText(R.string.i18n_pages_rule_group_updated) else pagesText(R.string.i18n_pages_rule_group_added))
        resetGroupForm()
    }

    fun deleteGroup(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_delete_while_the_global_lock))
            return@launch
        }
        if (group.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_rule_group_is_locked_and))
            return@launch
        }
        
        // 级联删除：删除该组下的所有时间规则
        DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_GROUP, group.id)
        
        // 级联删除：删除该组下的所有网址规则
        val rulesInGroup = DbSet.urlBlockRuleDao.queryByGroupId(group.id).firstOrNull() ?: emptyList()
        rulesInGroup.forEach { rule ->
            DbSet.urlBlockRuleDao.delete(rule)
        }

        DbSet.urlRuleGroupDao.delete(group)
        toast(pagesText(R.string.i18n_pages_rule_group_deleted))
    }

    fun toggleGroupEnabled(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
        if (group.enabled && (group.isCurrentlyLocked || globalLockFlow.value?.isCurrentlyLocked == true)) {
             // 锁定时允许开启，但不允许关闭 (AppBlocker 逻辑：锁定时无法修改)
             // 实际上 AppBlocker 逻辑是：isLocked 则无法 toggle。
             if (group.isCurrentlyLocked) {
                 toast(pagesText(R.string.i18n_pages_this_rule_group_is_locked_and_b82b36))
                 return@launch
             }
        }
        val requestedEnabled = !group.enabled
        if (shouldConsumeDisableQuota(currentEnabled = group.enabled, requestedEnabled = requestedEnabled)) {
            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
            if (!attempt.allowed) {
                toast(quotaBlockedToast(attempt.limit))
                return@launch
            }
        }
        DbSet.urlRuleGroupDao.update(group.copy(enabled = requestedEnabled))
    }

    // ======================== URL 规则 Logic ========================

    fun resetUrlForm() {
        editingUrlRule = null
        editingTimeRule = null
        urlPattern = ""
        urlMatchType = UrlBlockRule.MATCH_TYPE_DOMAIN
        urlName = ""
        urlRedirectUrl = UrlBlockRule.DEFAULT_REDIRECT_URL
        urlShowIntercept = true
        urlInterceptMessage = pagesText(R.string.i18n_pages_does_this_really_matter)
        urlGroupId = 0L
        
        // 重置时间规则字段为默认值 (全天拦截)
        timeRuleStartTime = "00:00"
        timeRuleEndTime = "23:59"
        timeRuleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        timeRuleIsAllowMode = false
        
        showUrlEditor = false
    }

    fun loadUrlForEdit(rule: UrlBlockRule) = viewModelScope.launch {
        editingUrlRule = rule
        urlPattern = rule.pattern
        urlMatchType = rule.matchType
        urlName = rule.name
        urlRedirectUrl = rule.redirectUrl
        urlShowIntercept = rule.showIntercept
        urlInterceptMessage = rule.interceptMessage
        urlGroupId = rule.groupId
        
        // 尝试加载该规则下的第一个时间规则
        val timeRules = DbSet.urlTimeRuleDao.queryByTarget(UrlTimeRule.TARGET_TYPE_RULE, rule.id).firstOrNull() ?: emptyList()
        if (timeRules.isNotEmpty()) {
            val tr = timeRules.first()
            editingTimeRule = tr
            timeRuleStartTime = tr.startTime
            timeRuleEndTime = tr.endTime
            timeRuleDaysOfWeek = tr.getDaysOfWeekList()
            timeRuleInterceptMsg = tr.interceptMessage
            timeRuleIsAllowMode = tr.isAllowMode
        } else {
            // 如果没有时间规则，重置为默认值
            editingTimeRule = null
            timeRuleStartTime = "00:00"
            timeRuleEndTime = "23:59"
            timeRuleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
            timeRuleIsAllowMode = false
        }
        
        showUrlEditor = true
    }

    fun saveUrlRule() = viewModelScope.launch(Dispatchers.IO) {
        if (urlPattern.isBlank()) {
            toast(pagesText(R.string.i18n_pages_enter_a_url_match_pattern))
            return@launch
        }

        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_edit_while_the_global_lock))
            return@launch
        }
        if (editingUrlRule?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot))
            return@launch
        }
        if (urlGroupId > 0) {
            val group = DbSet.urlRuleGroupDao.getById(urlGroupId)
            if (group?.isCurrentlyLocked == true) {
                toast(pagesText(R.string.i18n_pages_this_rule_group_is_locked_its))
                return@launch
            }
        }

        val rule = UrlBlockRule(
            id = editingUrlRule?.id ?: 0,
            pattern = urlPattern.trim(),
            matchType = urlMatchType,
            enabled = editingUrlRule?.enabled ?: true,
            name = urlName.ifBlank { urlPattern.trim() },
            redirectUrl = urlRedirectUrl.ifBlank { UrlBlockRule.DEFAULT_REDIRECT_URL },
            showIntercept = urlShowIntercept,
            interceptMessage = urlInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) },
            orderIndex = editingUrlRule?.orderIndex ?: 0,
            groupId = urlGroupId,
            isLocked = editingUrlRule?.isLocked ?: false,
            lockEndTime = editingUrlRule?.lockEndTime ?: 0
        )

        val ruleId = DbSet.urlBlockRuleDao.insert(rule)

        // 同时保存/更新关联的时间规则
        val tr = UrlTimeRule(
            id = if (editingUrlRule != null) (editingTimeRule?.id ?: 0) else 0,
            targetType = UrlTimeRule.TARGET_TYPE_RULE,
            targetId = ruleId,
            startTime = timeRuleStartTime,
            endTime = timeRuleEndTime,
            daysOfWeek = timeRuleDaysOfWeek.joinToString(","),
            enabled = true,
            isAllowMode = timeRuleIsAllowMode,
            interceptMessage = urlInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) }
        )
        DbSet.urlTimeRuleDao.insert(tr)

        toast(if (editingUrlRule != null) pagesText(R.string.i18n_pages_rule_updated) else pagesText(R.string.i18n_pages_rule_added))
        resetUrlForm()
    }

    fun deleteUrlRule(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_delete_while_the_global_lock))
            return@launch
        }
        if (rule.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_7e2a34))
            return@launch
        }
        // 删除关联的时间规则
        DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_RULE, rule.id)
        
        DbSet.urlBlockRuleDao.delete(rule)
        toast(pagesText(R.string.i18n_pages_rule_deleted))
    }

    fun toggleUrlRuleEnabled(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
        // 锁定受 Global Lock 和 自身 Lock 控制
        val globalLock = globalLockFlow.value
        if (rule.enabled && (globalLock?.isCurrentlyLocked == true || rule.isCurrentlyLocked)) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_e27c08))
            return@launch
        }
        val requestedEnabled = !rule.enabled
        if (shouldConsumeDisableQuota(currentEnabled = rule.enabled, requestedEnabled = requestedEnabled)) {
            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
            if (!attempt.allowed) {
                toast(quotaBlockedToast(attempt.limit))
                return@launch
            }
        }
        DbSet.urlBlockRuleDao.update(rule.copy(enabled = requestedEnabled))
    }

    // ======================== 时间规则 Logic ========================

    fun resetTimeRuleForm() {
        editingTimeRule = null
        timeRuleTargetType = UrlTimeRule.TARGET_TYPE_RULE
        timeRuleTargetId = 0L
        timeRuleStartTime = "22:00"
        timeRuleEndTime = "08:00"
        timeRuleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        timeRuleInterceptMsg = pagesText(R.string.i18n_pages_does_this_really_matter)
        timeRuleIsAllowMode = false
        showTimeRuleEditor = false
    }

    fun loadTimeRuleForEdit(rule: UrlTimeRule) {
        editingTimeRule = rule
        timeRuleTargetType = rule.targetType
        timeRuleTargetId = rule.targetId
        timeRuleStartTime = rule.startTime
        timeRuleEndTime = rule.endTime
        timeRuleDaysOfWeek = rule.getDaysOfWeekList()
        timeRuleInterceptMsg = rule.interceptMessage
        timeRuleIsAllowMode = rule.isAllowMode
        showTimeRuleEditor = true
    }

    fun applyTimeTemplate(template: TimeTemplate) {
        timeRuleStartTime = template.startTime
        timeRuleEndTime = template.endTime
        timeRuleDaysOfWeek = template.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }
    }

    fun saveTimeRule() = viewModelScope.launch(Dispatchers.IO) {
        if (timeRuleTargetId == 0L) {
            toast(pagesText(R.string.i18n_pages_choose_what_to_block))
            return@launch
        }

        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_edit_while_the_global_lock))
            return@launch
        }
        if (editingTimeRule?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_this_time_rule_is_locked_and))
            return@launch
        }
        
        // 检查目标对象（规则或组）是否锁定
        if (timeRuleTargetType == UrlTimeRule.TARGET_TYPE_RULE) {
            val rule = DbSet.urlBlockRuleDao.getById(timeRuleTargetId)
            if (rule?.isCurrentlyLocked == true) {
                toast(pagesText(R.string.i18n_pages_the_target_rule_is_locked_its))
                return@launch
            }
        } else {
            val group = DbSet.urlRuleGroupDao.getById(timeRuleTargetId)
            if (group?.isCurrentlyLocked == true) {
                toast(pagesText(R.string.i18n_pages_the_target_group_is_locked_its_407094))
                return@launch
            }
        }

        val rule = UrlTimeRule(
            id = editingTimeRule?.id ?: 0,
            targetType = timeRuleTargetType,
            targetId = timeRuleTargetId,
            startTime = timeRuleStartTime,
            endTime = timeRuleEndTime,
            daysOfWeek = timeRuleDaysOfWeek.joinToString(","),
            enabled = editingTimeRule?.enabled ?: true,
            isLocked = editingTimeRule?.isLocked ?: false,
            lockEndTime = editingTimeRule?.lockEndTime ?: 0,
            createdAt = editingTimeRule?.createdAt ?: System.currentTimeMillis(),
            interceptMessage = timeRuleInterceptMsg.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) },
            isAllowMode = timeRuleIsAllowMode
        )

        DbSet.urlTimeRuleDao.insert(rule)
        toast(if (editingTimeRule != null) pagesText(R.string.i18n_pages_time_rule_updated) else pagesText(R.string.i18n_pages_time_rule_added))
        resetTimeRuleForm()
    }

    fun deleteTimeRule(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_delete_while_the_global_lock))
            return@launch
        }
        if (rule.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_3a385f))
            return@launch
        }
        DbSet.urlTimeRuleDao.delete(rule)
        toast(pagesText(R.string.i18n_pages_time_rule_deleted))
    }

    fun toggleTimeRuleEnabled(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        if (rule.enabled && (rule.isCurrentlyLocked || globalLockFlow.value?.isCurrentlyLocked == true)) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_e27c08))
            return@launch
        }
        val requestedEnabled = !rule.enabled
        if (shouldConsumeDisableQuota(currentEnabled = rule.enabled, requestedEnabled = requestedEnabled)) {
            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
            if (!attempt.allowed) {
                toast(quotaBlockedToast(attempt.limit))
                return@launch
            }
        }
        DbSet.urlTimeRuleDao.update(rule.copy(enabled = requestedEnabled))
    }

    // ======================== 锁定 Logic ========================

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
            currentEndTime + durationMillis
        } else {
            now + durationMillis
        }

        val lock = UrlBlockerLock(
            id = 1,
            isLocked = true,
            lockEndTime = newEndTime
        )

        DbSet.urlBlockerLockDao.insert(lock)
        toast(pagesText(R.string.i18n_pages_global_lock_set))
    }

    fun lockGroup(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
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

        DbSet.urlRuleGroupDao.update(updatedGroup)
        toast(pagesText(R.string.i18n_pages_rule_group_locked))
    }

    fun lockUrlRule(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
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
            enabled = true  // 锁定时自动启用
        )

        DbSet.urlBlockRuleDao.update(updatedRule)
        toast(pagesText(R.string.i18n_pages_rule_locked))
    }

    fun lockTimeRule(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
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

        DbSet.urlTimeRuleDao.update(updatedRule)
        toast(pagesText(R.string.i18n_pages_time_rule_locked))
    }

    // ======================== 浏览器 Logic (保留) ========================
    
    fun resetBrowserForm() {
        editingBrowser = null
        browserName = ""
        browserPackageName = ""
        browserUrlBarId = ""
        showBrowserEditor = false
    }

    fun loadBrowserForEdit(browser: BrowserConfig) {
        editingBrowser = browser
        browserName = browser.name
        browserPackageName = browser.packageName
        browserUrlBarId = browser.urlBarId
        showBrowserEditor = true
    }

    fun saveBrowser() = viewModelScope.launch(Dispatchers.IO) {
        if (browserPackageName.isBlank() || browserUrlBarId.isBlank()) {
            toast(pagesText(R.string.i18n_pages_complete_the_browser_details))
            return@launch
        }

        val browser = BrowserConfig(
            packageName = browserPackageName.trim(),
            name = browserName.ifBlank { browserPackageName.trim() },
            urlBarId = browserUrlBarId.trim(),
            enabled = editingBrowser?.enabled ?: true,
            isBuiltin = editingBrowser?.isBuiltin ?: false
        )

        DbSet.browserConfigDao.insert(browser)
        toast(if (editingBrowser != null) pagesText(R.string.i18n_pages_browser_settings_updated) else pagesText(R.string.i18n_pages_browser_added))
        resetBrowserForm()
    }

    fun deleteBrowser(browser: BrowserConfig) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
             toast(pagesText(R.string.i18n_pages_cannot_delete_browsers_while_the_global))
             return@launch
        }
        if (browser.isBuiltin) {
            toast(pagesText(R.string.i18n_pages_built_in_browsers_cannot_be_deleted))
            return@launch
        }
        DbSet.browserConfigDao.delete(browser)
        toast(pagesText(R.string.i18n_pages_browser_settings_deleted))
    }
    
    fun toggleBrowserEnabled(browser: BrowserConfig) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (browser.enabled && globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_turn_off_while_the_global))
            return@launch
        }
        DbSet.browserConfigDao.update(browser.copy(enabled = !browser.enabled))
    }

    companion object {
        fun shouldConsumeDisableQuota(currentEnabled: Boolean, requestedEnabled: Boolean): Boolean {
            return currentEnabled && !requestedEnabled
        }

        private fun quotaBlockedToast(limit: Int): String {
            return pagesText(R.string.i18n_pages_daily_turn_off_limit_reached_resets, limit)
        }
    }
}
