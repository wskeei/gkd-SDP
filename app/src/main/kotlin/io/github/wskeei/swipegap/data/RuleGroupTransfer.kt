package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import io.github.wskeei.swipegap.data.RawSubscription.RawAppGroup
import io.github.wskeei.swipegap.data.RawSubscription.RawGroupProps
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

// Reserve every explicit key before filling omissions, even keys appearing later in the input.
internal fun JsonObject.fillRuleGroupKeys(defaultKey: Int): JsonObject {
    val groups = this["groups"]
    if (groups !is JsonArray) {
        return if ("name" in this && "key" !in this) {
            JsonObject(this + ("key" to JsonPrimitive(defaultKey)))
        } else {
            this
        }
    }

    val used = mutableSetOf<Int>()
    for (group in groups) {
        val key = ((group as? JsonObject)?.get("key") as? JsonPrimitive)?.intOrNull ?: continue
        // The subscription parser would silently drop a group with the same explicit key.
        check(used.add(key)) { localizedCoreText(R.string.i18n_core_duplicate_rule_id, key) }
    }
    var next = defaultKey
    val filled = groups.map { group ->
        if (group is JsonObject && "name" in group && "key" !in group) {
            while (!used.add(next)) next = if (next == Int.MAX_VALUE) Int.MIN_VALUE else next + 1
            JsonObject(group + ("key" to JsonPrimitive(next)))
        } else {
            group
        }
    }
    return JsonObject(this + ("groups" to JsonArray(filled)))
}

// Preserve the existing max + 1 convention; at Int.MAX_VALUE, find a free signed key instead.
internal class RuleGroupKeys(existing: List<RawGroupProps> = emptyList()) {
    private val used = existing.mapTo(mutableSetOf()) { it.key }
    private var largest = used.maxOrNull() ?: Int.MIN_VALUE
    private var wrapped = Int.MIN_VALUE

    fun assign(preferred: Int): Int {
        if (used.add(preferred)) {
            largest = maxOf(largest, preferred)
            return preferred
        }
        if (largest < Int.MAX_VALUE) {
            largest++
            used.add(largest)
            return largest
        }
        while (!used.add(wrapped)) wrapped++
        return wrapped
    }
}

internal fun prepareAppGroupsForCopy(groups: List<Pair<Long, RawAppGroup>>): List<RawAppGroup> {
    val firstSource = groups.firstOrNull()?.first ?: return emptyList()
    val identities = groups.mapTo(mutableSetOf()) { (source, group) -> source to group.key }
    check(identities.size == groups.size) { localizedCoreText(R.string.i18n_core_duplicate_rule_ids_in_the_same_subscription) }
    if (groups.all { it.first == firstSource }) return groups.map { it.second }

    val keys = RuleGroupKeys()
    val assigned = groups.associate { (source, group) ->
        (source to group.key) to keys.assign(group.key)
    }
    return groups.map { (source, group) ->
        group.copy(
            key = assigned.getValue(source to group.key),
            // A combined export can only resolve selected peers from the same subscription.
            scopeKeys = group.scopeKeys?.mapNotNull { key ->
                if (key == group.key) null else assigned[source to key]
            },
        )
    }
}

internal fun prepareAppGroupsForAppend(
    existing: List<RawAppGroup>,
    incoming: List<RawAppGroup>,
): List<RawAppGroup> {
    val names = existing.mapTo(mutableSetOf()) { it.name }
    val keys = RuleGroupKeys(existing)
    val assigned = incoming.associate { group ->
        check(names.add(group.name)) { localizedCoreText(R.string.i18n_core_a_rule_named_already_exists, group.name) }
        group.key to keys.assign(group.key)
    }
    check(assigned.size == incoming.size) { localizedCoreText(R.string.i18n_core_the_new_rules_contain_a_duplicate_id) }
    return incoming.map { group ->
        group.copy(
            key = assigned.getValue(group.key),
            // Self-links must stay self-links; ResolvedRule ignores them. Preserve external links.
            scopeKeys = group.scopeKeys?.map { key -> assigned[key] ?: key },
        )
    }
}
