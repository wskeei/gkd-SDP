package io.github.wskeei.swipegap.data

import kotlinx.serialization.json.Json
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WechatChannelsTest {
    private val source = File("src/main/assets/${AppRulePreset.Channels.asset}").readText()
    private val local = RawSubscription(LOCAL_SUBS_ID, "本地订阅", 2)

    @Test
    fun presetSurvivesSerializationAndTargetsOnlyFinder() {
        val installed = AppRulePreset.Channels.install(local, source)
        val saved = RawSubscription.parse(Json.encodeToString(installed), json5 = false)
        val app = saved.apps.single()
        assertEquals("com.tencent.mm", app.id)
        val group = app.groups.single()
        assertTrue(group.valid)
        assertTrue(group.matchRoot == true && group.fastQuery == true)
        assertEquals(listOf("back", "clickNode", "back"), group.rules.map { it.action })
        group.rules.forEach {
            val ids = it.activityIds.orEmpty()
            assertTrue(ids.isNotEmpty() && ids.all { id -> id.startsWith(".plugin.finder.") })
            assertTrue(!it.anyMatches.isNullOrEmpty())
        }
        assertTrue(group.rules[0].excludeActivityIds.orEmpty().contains(".plugin.finder.live."))
        assertTrue(group.rules[1].anyMatches.orEmpty().all { "clickable=true" in it })
        assertSame(saved, AppRulePreset.Channels.install(saved, source))
    }

    @Test
    fun keepsExistingRulesAndRejectsKeyConflicts() {
        val preset = AppRulePreset.Channels.install(local, source).apps.single()
        val group = preset.groups.single()
        val custom = group.copy(key = 77, name = "自定义")
        val other = RawSubscription.RawApp("example.app", "Example")
        val existing = local.copy(apps = listOf(other, preset.copy(groups = listOf(custom))))
        val installed = AppRulePreset.Channels.install(existing, source)
        assertSame(other, installed.apps.first())
        assertSame(custom, installed.apps.last().groups.first())
        assertEquals(2, installed.apps.last().groups.size)
        val conflict = preset.copy(groups = listOf(group.copy(name = "已有规则")))
        assertThrows(IllegalStateException::class.java) {
            AppRulePreset.Channels.install(local.copy(apps = listOf(conflict)), source)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppRulePreset.Channels.install(local.copy(id = 123), source)
        }
    }

    @Test
    fun zhihuRequiresVerifiedLaunchAndCoexistsWithChannels() {
        val channels = AppRulePreset.Channels.install(local, source)
        val preset = AppRulePreset.Zhihu
        val json = File("src/main/assets/${preset.asset}").readText()
        val both = preset.install(channels, json)
        val saved = RawSubscription.parse(Json.encodeToString(both), json5 = false)
        val groups = saved.apps.single().groups
        assertEquals(2, groups.size)
        assertTrue(AppRulePreset.Channels.isPreset(groups.first()))
        assertTrue(preset.isPreset(groups.last()) && groups.last().valid)
        val rule = groups.last().rules.single()
        assertEquals("clickNode", rule.action)
        assertEquals(listOf(".plugin.appbrand.ui.AppBrandUI"), rule.activityIds)
        assertTrue(rule.matches!!.last().contains("[wechatZhihuLaunch=true]"))
        assertSame(saved, preset.install(saved, json))
        assertThrows(IllegalStateException::class.java) { preset.install(local, source) }
    }
}
