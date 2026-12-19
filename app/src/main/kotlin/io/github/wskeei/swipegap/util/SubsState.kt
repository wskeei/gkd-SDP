package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.AppRule
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.data.GlobalRule
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.ResolvedAppGroup
import io.github.wskeei.swipegap.data.ResolvedGlobalGroup
import io.github.wskeei.swipegap.data.SelectorRuleSnapshot
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.data.SubsVersion
import io.github.wskeei.swipegap.db.DbSet
import li.songe.json5.decodeFromJson5String
import java.net.URI

val subsItemsFlow by lazy {
    DbSet.subsItemDao.query().stateIn(appScope, SharingStarted.Eagerly, emptyList())
}

private fun getCheckUpdateUrl(
    subsItem: SubsItem,
    subscription: RawSubscription?,
): String? {
    val checkUpdateUrl = subscription?.checkUpdateUrl ?: return null
    val updateUrl = subscription.updateUrl ?: subsItem.updateUrl ?: return checkUpdateUrl
    try {
        return URI(updateUrl).resolve(checkUpdateUrl).toString()
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return null
}

sealed class SubsEntryType {
    abstract val subsItem: SubsItem
    abstract val subscription: RawSubscription?
    val checkUpdateUrl by lazy { getCheckUpdateUrl(subsItem, subscription) }
}

data class SubsEntry(
    override val subsItem: SubsItem,
    override val subscription: RawSubscription?,
) : SubsEntryType()

data class UsedSubsEntry(
    override val subsItem: SubsItem,
    override val subscription: RawSubscription,
) : SubsEntryType()

val subsLoadErrorsFlow = MutableStateFlow<Map<Long, Exception>>(emptyMap())
val subsRefreshErrorsFlow = MutableStateFlow<Map<Long, Exception>>(emptyMap())
val subsMapFlow = MutableStateFlow<Map<Long, RawSubscription>>(emptyMap())

val latestRecordFlow by lazy {
    DbSet.actionLogDao.queryLatest().stateIn(appScope, SharingStarted.Eagerly, null)
}
val latestRecordDescFlow by lazy {
    combine(
        latestRecordFlow,
        subsMapFlow,
        appInfoMapFlow,
    ) { record, subsMap, appMap ->
        if (record == null) return@combine null
        val isAppRule = record.groupType == SubsConfig.AppGroupType
        val currentGroupName = if (isAppRule) {
            subsMap[record.subsId]?.apps?.find { a -> a.id == record.appId }?.groups?.find { g -> g.key == record.groupKey }?.name
        } else {
            subsMap[record.subsId]?.globalGroups?.find { g -> g.key == record.groupKey }?.name
        }
        val groupName = SelectorRuleSnapshot.normalizeLabel(currentGroupName)
            ?: SelectorRuleSnapshot.normalizeLabel(record.groupNameSnapshot)
        val ruleName = SelectorRuleSnapshot.normalizeLabel(record.ruleNameSnapshot)
        val appName = appMap[record.appId]?.name
        val appShowName = appName ?: record.appId
        if (groupName != null) {
            val groupDesc = if (groupName.startsWith(appShowName)) {
                groupName
            } else {
                if (isAppRule) {
                    "$appShowName/$groupName"
                } else {
                    "$groupName/$appShowName"
                }
            }
            if (ruleName != null) "$groupDesc/$ruleName" else groupDesc
        } else {
            ruleName?.let { "$appShowName/$it" } ?: appShowName
        }
    }.stateIn(appScope, SharingStarted.Eagerly, null)
}

val subsEntriesFlow by lazy {
    combine(
        subsItemsFlow,
        subsMapFlow,
    ) { subsItems, subsIdToRaw ->
        subsItems.map { s ->
            SubsEntry(
                subsItem = s,
                subscription = subsIdToRaw[s.id],
            )
        }
    }.stateIn(appScope, SharingStarted.Eagerly, emptyList())
}

val usedSubsEntriesFlow by lazy {
    subsEntriesFlow.map { list ->
        list.filter { s -> s.subsItem.enable && s.subscription?.hasRule == true }
            .map { UsedSubsEntry(it.subsItem, it.subscription!!) }
    }.stateIn(appScope, SharingStarted.Eagerly, emptyList())
}

fun updateSubscription(subscription: RawSubscription) = updateSubscription { subscription }

internal fun updateSubscription(resolve: () -> RawSubscription?) {
    appScope.launchTry {
        updateSubsMutex.withStateLock {
            val subscription = resolve() ?: return@withStateLock
            val subsId = subscription.id
            val subsName = subscription.name
            val newMap = subsMapFlow.value.toMutableMap()
            val nextSubsRaw = if (subsId < 0 && newMap[subsId]?.version == subscription.version) {
                subscription.run {
                    copy(
                        version = version + 1,
                        apps = apps.filterIfNotAll { it.groups.isNotEmpty() }
                            .distinctByIfAny { it.id },
                    )
                }
            } else {
                subscription
            }
            newMap[subsId] = nextSubsRaw
            subsMapFlow.value = newMap
            if (subsLoadErrorsFlow.value.contains(subsId)) {
                subsLoadErrorsFlow.update {
                    it.toMutableMap().apply {
                        remove(subsId)
                    }
                }
            }
            withContext(Dispatchers.IO) {
                cleanupSubsConfig(subsId, nextSubsRaw)
                DbSet.subsItemDao.updateMtime(subsId, System.currentTimeMillis())
                subsFolder.resolve("${subsId}.json")
                    .writeText(json.encodeToString(nextSubsRaw))
            }
            LogUtils.d("更新订阅文件:id=${subsId},name=${subsName}")
        }
    }
}

fun deleteSubscription(vararg subsIds: Long) = removeSubscriptions(subsIds, userRequest = true)

/** The temporary HTTP subscription follows the lifetime of the local debugger, not the management UI. */
fun clearTemporaryHttpSubscription() = removeSubscriptions(longArrayOf(LOCAL_HTTP_SUBS_ID), userRequest = false)

private fun removeSubscriptions(requested: LongArray, userRequest: Boolean) {
    appScope.launchTry(Dispatchers.IO) {
        updateSubsMutex.mutex.withLock {
            val removed = DbSet.withTransaction {
                val ids = if (userRequest) {
                    DbSet.subsItemDao.userDeletableIds(requested.toList(), LOCAL_SUBS_ID, System.currentTimeMillis()).toLongArray()
                } else {
                    requested
                }
                if (ids.isEmpty() || DbSet.subsItemDao.deleteById(*ids) == 0) return@withTransaction longArrayOf()
                DbSet.subsConfigDao.deleteBySubsId(*ids)
                DbSet.actionLogDao.deleteBySubsId(*ids)
                DbSet.categoryConfigDao.deleteBySubsId(*ids)
                ids
            }
            if (removed.isNotEmpty()) {
                val newMap = subsMapFlow.value.toMutableMap()
                removed.forEach { id ->
                    newMap.remove(id)
                    subsFolder.resolve("$id.json").apply {
                        if (exists()) delete()
                    }
                }
                subsMapFlow.value = newMap
                LogUtils.d("deleteSubscription", removed)
            }
            if (userRequest && removed.size < requested.size) {
                toast(localizedCoreText(R.string.pause_protected_subscriptions_kept))
            } else if (removed.isNotEmpty()) {
                toast(localizedCoreText(R.string.i18n_core_deleted))
            }
        }
    }
}

fun getCategoryEnable(
    category: RawSubscription.RawCategory?,
    categoryConfig: CategoryConfig?,
): Boolean? = if (categoryConfig != null) {
    // 批量配置
    categoryConfig.enable
} else {
    // 批量默认
    category?.enable
}

fun getGroupEnable(
    group: RawSubscription.RawGroupProps,
    subsConfig: SubsConfig?,
    category: RawSubscription.RawCategory? = null,
    categoryConfig: CategoryConfig? = null,
): Boolean = group.valid && when (group) {
    // 优先级: 规则用户配置 > 批量配置 > 批量默认 > 规则默认
    is RawSubscription.RawAppGroup -> {
        subsConfig?.enable ?: getCategoryEnable(category, categoryConfig) ?: group.enable ?: true
    }

    is RawSubscription.RawGlobalGroup -> {
        subsConfig?.enable ?: group.enable ?: true
    }
}

data class RuleSummary(
    val globalRules: List<GlobalRule> = emptyList(),
    val globalGroups: List<ResolvedGlobalGroup> = emptyList(),
    val appIdToRules: Map<String, List<AppRule>> = emptyMap(),
    val appIdToGroups: Map<String, List<RawSubscription.RawAppGroup>> = emptyMap(),
    val appIdToAllGroups: Map<String, List<ResolvedAppGroup>> = emptyMap(),
) {
    val appSize = appIdToRules.keys.size
    val appGroupSize = appIdToGroups.values.sumOf { s -> s.size }

    val numText: String get() = if (globalGroups.size + appGroupSize > 0) {
        if (globalGroups.isNotEmpty()) {
            localizedCoreText(R.string.i18n_core_global_2, globalGroups.size) + if (appGroupSize > 0) {
                "/"
            } else {
                ""
            }
        } else {
            ""
        } + if (appGroupSize > 0) {
            localizedCoreText(R.string.i18n_core_apps_rules_3, appSize, appGroupSize)
        } else {
            ""
        }
    } else {
        EMPTY_RULE_TIP
    }

    val slowGlobalGroups =
        globalRules.filter { r -> r.isSlow }.distinctBy { r -> r.group }
            .map { r -> r.group to r }
    val slowAppGroups =
        appIdToRules.values.flatten().filter { r -> r.isSlow }.distinctBy { r -> r.group }
            .map { r -> r.group to r }
    val slowGroupCount = slowGlobalGroups.size + slowAppGroups.size
}

val ruleSummaryFlow by lazy {
    combine(
        usedSubsEntriesFlow,
        appInfoMapFlow,
        DbSet.appConfigDao.queryUsedList(),
        DbSet.subsConfigDao.queryUsedList(),
        DbSet.categoryConfigDao.queryUsedList(),
    ) { subsEntries, appInfoCache, appConfigs, subsConfigs, categoryConfigs ->
        val globalSubsConfigs = subsConfigs.filter { c -> c.type == SubsConfig.GlobalGroupType }
        val groupSubsConfigs = subsConfigs.filter { c -> c.type == SubsConfig.AppGroupType }
        val appRules = HashMap<String, MutableList<AppRule>>()
        val appGroups = HashMap<String, List<RawSubscription.RawAppGroup>>()
        val appAllGroups =
            HashMap<String, List<ResolvedAppGroup>>()
        val globalRules = mutableListOf<GlobalRule>()
        val globalGroups = mutableListOf<ResolvedGlobalGroup>()
        subsEntries.forEach { (subsItem, rawSubs) ->
            // global scope
            val subGlobalSubsConfigs = globalSubsConfigs.filter { c -> c.subsId == subsItem.id }
            val subGlobalGroupToRules =
                mutableMapOf<RawSubscription.RawGlobalGroup, List<GlobalRule>>()
            rawSubs.globalGroups.filter { g ->
                (subGlobalSubsConfigs.find { c -> c.groupKey == g.key }?.enable
                    ?: g.enable ?: true) && g.valid
            }.forEach { groupRaw ->
                val config = subGlobalSubsConfigs.find { c -> c.groupKey == groupRaw.key }
                val g = ResolvedGlobalGroup(
                    group = groupRaw,
                    subscription = rawSubs,
                    subsItem = subsItem,
                    config = config
                )
                globalGroups.add(g)
                val subRules = groupRaw.rules.map { ruleRaw ->
                    GlobalRule(
                        rule = ruleRaw,
                        g = g,
                        appInfoCache = appInfoCache,
                    )
                }
                subGlobalGroupToRules[groupRaw] = subRules
                globalRules.addAll(subRules)
            }
            subGlobalGroupToRules.values.forEach {
                it.forEach { r ->
                    r.groupToRules = subGlobalGroupToRules
                }
            }
            subGlobalGroupToRules.clear()

            // app scope
            val subAppConfigs = appConfigs.filter { c -> c.subsId == subsItem.id }
            val subGroupSubsConfigs = groupSubsConfigs.filter { c -> c.subsId == subsItem.id }
            val subCategoryConfigs = categoryConfigs.filter { c -> c.subsId == subsItem.id }
            rawSubs.apps.filter { appRaw ->
                // 筛选 当前启用的 app 订阅规则
                appRaw.groups.isNotEmpty() && (subAppConfigs.find { c -> c.appId == appRaw.id }?.enable
                    ?: (appInfoCache[appRaw.id] != null))
            }.forEach { appRaw ->
                val subAppGroups = mutableListOf<RawSubscription.RawAppGroup>()
                val appGroupConfigs = subGroupSubsConfigs.filter { c -> c.appId == appRaw.id }
                val subAppGroupToRules = mutableMapOf<RawSubscription.RawAppGroup, List<AppRule>>()
                val groupAndEnables = appRaw.groups.map { group ->
                    val config = appGroupConfigs.find { c -> c.groupKey == group.key }
                    val category = rawSubs.getCategory(group.name)
                    val categoryConfig =
                        subCategoryConfigs.find { c -> c.categoryKey == category?.key }
                    val enable = getGroupEnable(
                        group,
                        config,
                        category,
                        categoryConfig
                    ) && group.valid
                    ResolvedAppGroup(
                        group = group,
                        subscription = rawSubs,
                        subsItem = subsItem,
                        config = config,
                        app = appRaw,
                        enable = enable,
                    )
                }
                appAllGroups[appRaw.id] = (appAllGroups[appRaw.id] ?: emptyList()) + groupAndEnables
                groupAndEnables.forEach { g ->
                    if (g.enable) {
                        subAppGroups.add(g.group)
                        val subRules = g.group.rules.map { ruleRaw ->
                            AppRule(
                                rule = ruleRaw,
                                g = g,
                                appInfo = appInfoCache[appRaw.id]
                            )
                        }.filter { r -> r.enable }
                        subAppGroupToRules[g.group] = subRules
                        if (subRules.isNotEmpty()) {
                            val rules = appRules[appRaw.id] ?: mutableListOf()
                            appRules[appRaw.id] = rules
                            rules.addAll(subRules)
                        }
                    }
                }
                if (subAppGroups.isNotEmpty()) {
                    appGroups[appRaw.id] = subAppGroups
                }
                subAppGroupToRules.values.forEach {
                    it.forEach { r ->
                        r.groupToRules = subAppGroupToRules
                    }
                }
            }
        }
        RuleSummary(
            globalRules = globalRules,
            globalGroups = globalGroups,
            appIdToRules = appRules,
            appIdToGroups = appGroups,
            appIdToAllGroups = appAllGroups
        )
    }.flowOn(Dispatchers.Default).stateIn(appScope, SharingStarted.Eagerly, RuleSummary())
}

fun getSubsStatus(ruleSummary: RuleSummary, count: Long): String {
    return if (count > 0) {
        localizedCoreText(R.string.i18n_core_triggers, ruleSummary.numText, count)
    } else {
        ruleSummary.numText
    }
}

private fun loadSubs(id: Long): RawSubscription {
    val file = subsFolder.resolve("${id}.json")
    if (!file.exists()) {
        // 某些设备出现这种情况
        if (id == LOCAL_SUBS_ID) {
            return RawSubscription(
                id = LOCAL_SUBS_ID,
                name = "本地订阅",
                version = 0
            )
        }
        if (id == LOCAL_HTTP_SUBS_ID) {
            return RawSubscription(
                id = LOCAL_HTTP_SUBS_ID,
                name = "内存订阅",
                version = 0
            )
        }
        error(localizedCoreText(R.string.i18n_core_subscription_file_not_found))
    }
    val subscription = try {
        RawSubscription.parse(file.readText(), json5 = false)
    } catch (e: Exception) {
        throw Exception(localizedCoreText(R.string.i18n_core_could_not_read_subscription_file), e)
    }
    if (subscription.id != id) {
        error(localizedCoreText(R.string.i18n_core_subscription_file_id_does_not_match))
    }
    return subscription
}

private fun refreshRawSubsList(items: List<SubsItem>): Boolean {
    if (items.isEmpty()) return false
    val subscriptions = subsMapFlow.value.toMutableMap()
    val errors = subsLoadErrorsFlow.value.toMutableMap()
    var changed = false
    items.forEach { s ->
        try {
            subscriptions[s.id] = loadSubs(s.id)
            errors.remove(s.id)
            changed = true
        } catch (e: Exception) {
            errors[s.id] = e
        }
    }
    subsMapFlow.value = subscriptions
    subsLoadErrorsFlow.value = errors
    return changed
}

fun initSubsState() {
    subsItemsFlow.value
    appScope.launchTry(Dispatchers.IO) {
        updateSubsMutex.withStateLock {
            val items = DbSet.subsItemDao.queryAll()
            refreshRawSubsList(items)
        }
    }
}

private suspend fun cleanupSubsConfig(subsId: Long, subsRaw: RawSubscription): Int {
    val globalGroupKeys = subsRaw.globalGroups.map { it.key }.toHashSet()
    val appIdToGroupKeys = subsRaw.apps.associate { a ->
        a.id to a.groups.map { g -> g.key }.toHashSet()
    }
    val configs = DbSet.subsConfigDao.querySubsItemConfig(listOf(subsId))
    val deleteList = configs.filter { c ->
        when (c.type) {
            SubsConfig.AppGroupType -> {
                val groupKeys = appIdToGroupKeys[c.appId]
                groupKeys == null || !groupKeys.contains(c.groupKey)
            }

            SubsConfig.GlobalGroupType -> !globalGroupKeys.contains(c.groupKey)
            else -> false
        }
    }
    if (deleteList.isEmpty()) return 0
    DbSet.subsConfigDao.delete(*deleteList.toTypedArray())
    LogUtils.d("清理已移除规则配置", "subsId=$subsId, delete=${deleteList.size}")
    return deleteList.size
}

val updateSubsMutex = MutexState()

private suspend fun updateSubs(subsEntry: SubsEntry): RawSubscription? {
    val subsItem = subsEntry.subsItem
    val subsRaw = subsEntry.subscription
    if (subsItem.updateUrl == null || subsItem.id < 0) return null
    val checkUpdateUrl = subsEntry.checkUpdateUrl
    if (checkUpdateUrl != null && subsRaw != null) {
        try {
            val subsVersion = json.decodeFromJson5String<SubsVersion>(
                client.get(checkUpdateUrl).bodyAsText()
            )
            if (subsVersion.id == subsRaw.id && subsVersion.version <= subsRaw.version) {
                return null
            }
        } catch (e: Exception) {
            LogUtils.d("快速检测更新失败", subsItem, e.message)
        }
    }
    val updateUrl = subsRaw?.updateUrl ?: subsItem.updateUrl
    val text = try {
        client.get(updateUrl).bodyAsText()
    } catch (e: Exception) {
        throw Exception(localizedCoreText(R.string.i18n_core_could_not_request_update_url), e)
    }
    val newSubsRaw = try {
        RawSubscription.parse(text)
    } catch (e: Exception) {
        throw Exception(localizedCoreText(R.string.i18n_core_could_not_parse_text), e)
    }
    if (newSubsRaw.id != subsItem.id) {
        error(localizedCoreText(R.string.i18n_core_new_id_does_not_match_previous_id, newSubsRaw.id, subsItem.id))
    }
    if (subsRaw != null && newSubsRaw.version <= subsRaw.version) {
        LogUtils.d(
            localizedCoreText(R.string.i18n_core_version_requirement_not_met_for_id, subsItem.id),
            "${subsRaw.version} -> ${newSubsRaw.version}"
        )
        return null
    }
    return newSubsRaw
}

fun checkSubsUpdate(showToast: Boolean = false) = appScope.launchTry(Dispatchers.IO) {
    if (updateSubsMutex.mutex.isLocked) {
        return@launchTry
    }
    updateSubsMutex.withStateLock {
        if (subsEntriesFlow.value.any { !it.subsItem.isLocal } && !NetworkUtils.isAvailable()) {
            if (showToast) {
                toast(localizedCoreText(R.string.i18n_core_network_unavailable))
            }
            return@withStateLock
        }
        LogUtils.d("开始检测更新")
        // 文件不存在, 重新加载
        val changed = refreshRawSubsList(subsEntriesFlow.value.filter { it.subscription == null }
            .map { it.subsItem })
        if (changed) {
            delay(500)
        }
        var successNum = 0
        subsEntriesFlow.value.filter { !it.subsItem.isLocal }.forEach { subsEntry ->
            try {
                val newSubsRaw = updateSubs(subsEntry)
                if (newSubsRaw != null) {
                    updateSubscription(newSubsRaw)
                    successNum++
                }
                if (subsRefreshErrorsFlow.value.contains(subsEntry.subsItem.id)) {
                    subsRefreshErrorsFlow.update {
                        it.toMutableMap().apply {
                            remove(subsEntry.subsItem.id)
                        }
                    }
                }
            } catch (e: Exception) {
                subsRefreshErrorsFlow.update {
                    it.toMutableMap().apply {
                        set(subsEntry.subsItem.id, e)
                    }
                }
                LogUtils.d("检测更新失败", e.message)
            }
        }
        if (showToast) {
            if (successNum > 0) {
                toast(localizedCoreText(R.string.i18n_core_subscriptions_updated, successNum))
            } else {
                toast(localizedCoreText(R.string.i18n_core_no_updates))
            }
        }
        LogUtils.d("结束检测更新")
        delay(500)
    }
}
