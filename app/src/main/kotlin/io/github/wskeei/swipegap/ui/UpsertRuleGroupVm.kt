package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.RuleGroupKeys
import io.github.wskeei.swipegap.data.fillRuleGroupKeys
import io.github.wskeei.swipegap.data.prepareAppGroupsForAppend
import io.github.wskeei.swipegap.ui.style.clearJson5TransformationCache
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubscription
import li.songe.json5.Json5

class UpsertRuleGroupVm(val route: UpsertRuleGroupRoute) : ViewModel() {
    val groupKey = route.groupKey
    val appId = route.appId

    val isEdit = groupKey != null
    val isApp = appId != null
    val isAddAnyApp = appId == ""

    private val initialGroup: RawSubscription.RawGroupProps? = run {
        val subs = subsMapFlow.value[route.subsId]
        subs ?: return@run null
        if (groupKey != null) {
            if (appId != null) {
                subs.getAppGroups(appId)
            } else {
                subs.globalGroups
            }.find { it.key == route.groupKey }
        } else {
            null
        }
    }

    private val initText = initialGroup?.cacheStr ?: ""
    val textFlow = MutableStateFlow(initText)

    fun hasTextChanged(): Boolean {
        val text = textFlow.value
        if (!isEdit) return !text.isBlank()
        if (initText == text) return false
        return initialGroup?.cacheJsonObject != runCatching { Json5.parseToJson5Element(text) }.getOrNull()
    }


    var addAppId: String? = null

    fun saveRule() {
        val subs = subsMapFlow.value[route.subsId] ?: error(pagesText(R.string.i18n_pages_subscription_not_found))
        val text = textFlow.value
        if (text.isBlank()) {
            error(pagesText(R.string.i18n_pages_rule_cannot_be_empty))
        }
        if (text == initText) {
            toast(pagesText(R.string.i18n_pages_rule_unchanged))
            return
        }
        val parsed = runCatching { Json5.parseToJson5Element(text) }.run {
            if (isFailure) {
                error(pagesText(R.string.i18n_pages_invalid_format_n, exceptionOrNull()?.message))
            }
            getOrThrow()
        }
        if (parsed !is JsonObject) {
            error(pagesText(R.string.i18n_pages_rule_must_be_an_object))
        }
        val jsonObject = parsed.fillRuleGroupKeys(groupKey ?: 0)

        if (jsonObject == initialGroup?.cacheJsonObject) {
            toast(pagesText(R.string.i18n_pages_rule_unchanged))
            return
        }
        if (groupKey != null) {
            var newGroup = try {
                if (appId != null) {
                    if (jsonObject["groups"] is JsonArray) {
                        val id = jsonObject["id"] ?: error(pagesText(R.string.i18n_pages_missing_id))
                        if (!(id is JsonPrimitive && id.isString && id.content == appId)) {
                            error(pagesText(R.string.i18n_pages_id_does_not_match_the_current))
                        }
                        RawSubscription.parseApp(jsonObject).let { newApp ->
                            if (newApp.groups.isEmpty()) {
                                error(pagesText(R.string.i18n_pages_enter_at_least_one_rule))
                            }
                            newApp.groups.first()
                        }
                    } else {
                        null
                    } ?: RawSubscription.parseAppGroup(jsonObject)
                } else {
                    RawSubscription.parseGlobalGroup(jsonObject)
                }
            } catch (e: Exception) {
                LogUtils.d(e)
                error(pagesText(R.string.i18n_pages_invalid_rule_n, e.message))
            }
            newGroup.errorDesc?.let(::error)
            if (newGroup.key != groupKey) {
                // 自动修正 key 与原来一致
                newGroup = when (newGroup) {
                    is RawSubscription.RawAppGroup -> newGroup.copy(key = groupKey)
                    is RawSubscription.RawGlobalGroup -> newGroup.copy(key = groupKey)
                }
            }
            if (newGroup == initialGroup) {
                toast(pagesText(R.string.i18n_pages_rule_unchanged))
                return
            }
            val newSubs = if (appId != null) {
                newGroup as RawSubscription.RawAppGroup
                val app = subs.apps.find { a -> a.id == appId } ?: error(pagesText(R.string.i18n_pages_app_not_found))
                subs.copy(apps = subs.apps.toMutableList().apply {
                    set(
                        indexOfFirst { a -> a.id == appId },
                        app.copy(groups = app.groups.toMutableList().apply {
                            set(
                                indexOfFirst { g -> g.key == newGroup.key },
                                newGroup
                            )
                        })
                    )
                })
            } else {
                newGroup as RawSubscription.RawGlobalGroup
                subs.copy(globalGroups = subs.globalGroups.toMutableList().apply {
                    set(indexOfFirst { g -> g.key == newGroup.key }, newGroup)
                })
            }
            updateSubscription(newSubs)
        } else {
            if (isAddAnyApp) {
                val parsedApp = try {
                    RawSubscription.parseApp(jsonObject).apply {
                        if (groups.isEmpty()) {
                            error(pagesText(R.string.i18n_pages_enter_at_least_one_rule))
                        }
                    }
                } catch (e: Exception) {
                    LogUtils.d(e)
                    error(pagesText(R.string.i18n_pages_invalid_rule_n, e.message))
                }
                val existing = subs.getAppGroups(parsedApp.id)
                val newApp = parsedApp.copy(
                    groups = prepareAppGroupsForAppend(existing, parsedApp.groups),
                )
                val newSubs = subs.copy(apps = subs.apps.toMutableList().apply {
                    val i = indexOfFirst { a -> a.id == newApp.id }
                    if (i >= 0) {
                        set(
                            i,
                            get(i).copy(groups = get(i).groups + newApp.groups),
                        )
                    } else {
                        add(newApp)
                    }
                })
                addAppId = newApp.id
                updateSubscription(newSubs)
            } else if (appId != null) {
                // add specified app group
                val incoming = try {
                    if (jsonObject["groups"] is JsonArray) {
                        val id = jsonObject["id"] ?: error(pagesText(R.string.i18n_pages_missing_id))
                        if (!(id is JsonPrimitive && id.isString && id.content == appId)) {
                            error(pagesText(R.string.i18n_pages_id_does_not_match_the_current))
                        }
                        RawSubscription.parseApp(jsonObject).apply {
                            if (groups.isEmpty()) {
                                error(pagesText(R.string.i18n_pages_enter_at_least_one_rule))
                            }
                        }.groups
                    } else {
                        null
                    } ?: listOf(RawSubscription.parseAppGroup(jsonObject))
                } catch (e: Exception) {
                    LogUtils.d(e)
                    error(pagesText(R.string.i18n_pages_invalid_rule_n, e.message))
                }
                val oldApp = subs.getApp(appId)
                val newGroups = prepareAppGroupsForAppend(oldApp.groups, incoming)
                newGroups.forEach { it.errorDesc?.let(::error) }
                val newSubs = subs.copy(apps = subs.apps.toMutableList().apply {
                    val newApp = oldApp.copy(groups = oldApp.groups + newGroups)
                    val i = indexOfFirst { a -> a.id == newApp.id }
                    if (i >= 0) {
                        set(
                            i,
                            newApp
                        )
                    } else {
                        add(newApp)
                    }
                })
                updateSubscription(newSubs)
            } else {
                // add global group
                var newGroup = try {
                    RawSubscription.parseGlobalGroup(jsonObject)
                } catch (e: Exception) {
                    LogUtils.d(e)
                    error(pagesText(R.string.i18n_pages_invalid_rule_n, e.message))
                }
                checkGroupKeyName(subs.globalGroups, newGroup)
                if (subs.globalGroups.any { it.key == newGroup.key }) {
                    newGroup = newGroup.copy(key = RuleGroupKeys(subs.globalGroups).assign(newGroup.key))
                }
                updateSubscription(
                    subs.copy(
                        globalGroups = subs.globalGroups + newGroup
                    )
                )
            }
        }
        if (isEdit) {
            toast(pagesText(R.string.i18n_pages_updated))
        } else {
            toast(pagesText(R.string.i18n_pages_added_6950d0))
        }
    }

    init {
        addCloseable { clearJson5TransformationCache() }
    }
}

private fun checkGroupKeyName(
    groups: List<RawSubscription.RawGroupProps>,
    newGroup: RawSubscription.RawGroupProps
) {
    if (groups.any { it.name == newGroup.name }) {
        error(pagesText(R.string.i18n_pages_a_rule_named_already_exists, newGroup.name))
    }
}
