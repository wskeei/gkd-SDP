package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.AppRulePreset
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.ResolvedGroup
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID

/** Never localize names from a third-party subscription, a renamed rule, or a different app. */
internal fun builtInRulePreset(
    subsId: Long,
    appId: String?,
    group: RawSubscription.RawGroupProps?,
): AppRulePreset? {
    if (subsId != LOCAL_SUBS_ID || appId == null || group == null) return null
    return AppRulePreset.entries.find { it.appId == appId && it.isPreset(group) }
}

internal val ResolvedGroup.localizedName: String
    get() = builtInRulePreset(subscription.id, appId, group)?.displayGroupName ?: group.name
