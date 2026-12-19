package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import li.songe.selector.QueryContext
import li.songe.selector.Selector
import li.songe.selector.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TaobaoVideoTest {
    private class Node(
        val name: String,
        val id: String? = null,
        val desc: String? = null,
        val visible: Boolean = true,
        val clickable: Boolean = false,
        vararg val children: Node,
    )

    @Test
    fun restoresHiddenNavigationThenClicksOnlyTheHomeTabOnTheVideoFeed() {
        val preset = AppRulePreset.forApp("com.taobao.taobao").single()
        val source = File("src/main/assets/${preset.asset}").readText()
        val local = preset.install(RawSubscription(LOCAL_SUBS_ID, "本地订阅", 2), source)
        assertSame(local, preset.install(local, source))
        val group = local.apps.single().groups.single()
        assertTrue(group.valid && group.matchRoot == true)
        group.rules.forEach {
            assertEquals(listOf("com.taobao.tao.welcome.Welcome"), it.activityIds)
        }
        val transform = Transform<Node>(
            getAttr = { target, name ->
                val node = ((target as? QueryContext<*>)?.current ?: target) as Node
                when (name) {
                    "id" -> node.id
                    "desc" -> node.desc
                    "visibleToUser" -> node.visible
                    "clickable" -> node.clickable
                    else -> null
                }
            },
            getName = { "android.widget.${it.name}" },
            getChildren = { it.children.asSequence() },
            getParent = { null },
        )
        fun actions(vararg children: Node) = group.rules.mapNotNull { rule ->
            val root = Node("FrameLayout", children = children)
            fun find(s: String) = transform.querySelector(root, Selector.parse(s))
            if (rule.excludeMatches.orEmpty().any { find(it) != null }) return@mapNotNull null
            val target = rule.matches!!.map { find(it) ?: return@mapNotNull null }.last()
            rule.action to target
        }
        val prefix = "com.taobao.taobao.turboflow_biz_remote:id/"
        val header = Node("HorizontalScrollView", prefix + "tab_layout")
        fun feed(visible: Boolean) = Node(
            "FrameLayout", prefix + "turbo_root_view", visible = visible, children = arrayOf(header),
        )
        val home = Node("FrameLayout", desc = "首页", clickable = true)
        val video = Node("FrameLayout", desc = "视频", clickable = true)
        fun tabs(vararg items: Node) = Node("TabWidget", "android:id/tabs", children = items)
        val bar = tabs(home, video)
        assertTrue(actions(bar).isEmpty())
        assertTrue(actions(header, bar).isEmpty())
        assertTrue(actions(feed(false), bar).isEmpty())
        assertTrue(actions(feed(true), tabs(video), home).isEmpty())
        assertTrue(actions(feed(true), tabs(home)).isEmpty())
        val disabledHome = Node("FrameLayout", desc = "首页")
        assertTrue(actions(feed(true), tabs(disabledHome, video)).isEmpty())
        assertEquals("back", actions(feed(true)).single().first)
        assertEquals(listOf("clickNode" to home), actions(feed(true), bar))
    }
}
