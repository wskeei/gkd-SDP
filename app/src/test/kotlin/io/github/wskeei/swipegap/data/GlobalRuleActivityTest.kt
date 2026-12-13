package io.github.wskeei.swipegap.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalRuleActivityTest {
    private val appId = "example.app"

    private fun rule(
        groupApp: String,
        exclude: String = "",
        childApp: String? = null,
    ): GlobalRule {
        val child = childApp?.let { "apps: [{id:'$appId', $it}]," }.orEmpty()
        val subscription = RawSubscription.parse(
            """
            {
                id:1, name:'Test', version:1,
                globalGroups:[{
                    key:1, name:'Global',
                    matchAnyApp:false, matchLauncher:true, matchSystemApp:true,
                    apps:[{id:'$appId', $groupApp}],
                    rules:[{$child matches:'*'}]
                }]
            }
            """.trimIndent()
        )
        val group = subscription.globalGroups.single()
        val config = SubsConfig(
            type = SubsConfig.GlobalGroupType,
            subsId = subscription.id,
            groupKey = group.key,
            exclude = exclude,
        )
        val resolved = ResolvedGlobalGroup(
            group, subscription, SubsItem(id = subscription.id, order = 0, enable = true), config,
        )
        return GlobalRule(group.rules.single(), resolved, emptyMap())
    }

    @Test
    fun activityMustStartWithTheConfiguredPrefixNotTheReverse() {
        val rule = rule("activityIds:['.Feed','other.Entry']")
        assertTrue(rule.matchActivity(appId, "$appId.Feed"))
        assertTrue(rule.matchActivity(appId, "$appId.Feed.Detail"))
        assertTrue(rule.matchActivity(appId, "other.Entry.Detail"))
        assertFalse(rule.matchActivity(appId, "$appId.Fee"))
        assertFalse(rule.matchActivity(appId, "$appId.Chat"))
        assertTrue(rule.matchActivity(appId, null))
    }

    @Test
    fun builtInExclusionsApplyEvenWithoutAnInclusionList() {
        val rule = rule("excludeActivityIds:['.Chat']")
        assertFalse(rule.matchActivity(appId, "$appId.Chat"))
        assertFalse(rule.matchActivity(appId, "$appId.Chat.Detail"))
        assertTrue(rule.matchActivity(appId, "$appId.Ch"))
        assertTrue(rule.matchActivity(appId, "$appId.Feed"))
    }

    @Test
    fun excludedPrefixWinsOverAnExplicitlyIncludedActivity() {
        val rule = rule("activityIds:['.Feed.Detail'], excludeActivityIds:['.Feed']")
        assertFalse(rule.matchActivity(appId, "$appId.Feed.Detail"))
    }

    @Test
    fun explicitlyEnabledAppBypassesInclusionsButNotExclusions() {
        val rule = rule("activityIds:['.Feed'], excludeActivityIds:['.Chat']", "!$appId")
        assertTrue(rule.matchActivity(appId, "$appId.Other"))
        assertTrue(rule.matchActivity(appId, "$appId.Ch"))
        assertFalse(rule.matchActivity(appId, "$appId.Chat.Detail"))
        assertTrue(rule.matchActivity(appId, null))
    }

    @Test
    fun personalExclusionsRemainExactAndAppDisablesTakePrecedence() {
        val personal = rule("enable:true", "!$appId\n$appId/$appId.Chat")
        assertFalse(personal.matchActivity(appId, "$appId.Chat"))
        assertTrue(personal.matchActivity(appId, "$appId.Chat.Detail"))
        assertFalse(rule("enable:false", "!$appId").matchActivity(appId, "$appId.Other"))
        assertFalse(rule("enable:true", appId).matchActivity(appId, null))
    }

    @Test
    fun childScopeStillReplacesGroupScopeAndDoesNotEnableOtherApps() {
        val rule = rule(
            groupApp = "activityIds:['.Parent'], excludeActivityIds:['.Child']",
            childApp = "activityIds:['.Child']",
        )
        assertTrue(rule.matchActivity(appId, "$appId.Child"))
        assertFalse(rule.matchActivity(appId, "$appId.Parent"))
        assertFalse(rule.matchActivity("other.app", "other.app.Child"))
    }
}
