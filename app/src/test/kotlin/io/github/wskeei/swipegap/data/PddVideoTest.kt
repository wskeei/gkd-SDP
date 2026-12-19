package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import li.songe.selector.QueryContext
import li.songe.selector.Selector
import li.songe.selector.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PddVideoTest {
    private class Node(
        val name: String,
        val text: String? = null,
        val desc: String? = null,
        val visible: Boolean = true,
        val clickable: Boolean = false,
        vararg val children: Node,
    )

    @Test
    fun onlyClicksTheInPageBackButtonWithVisibleVideoTabs() {
        val preset = AppRulePreset.forApp("com.xunmeng.pinduoduo").single()
        val source = File("src/main/assets/${preset.asset}").readText()
        val local = preset.install(RawSubscription(LOCAL_SUBS_ID, "本地订阅", 2), source)
        assertSame(local, preset.install(local, source))
        val group = local.apps.single().groups.single()
        assertTrue(group.valid && group.matchRoot == true)
        val rule = group.rules.single()
        assertEquals(listOf(".ui.activity.MainFrameActivity"), rule.activityIds)
        assertEquals("clickNode", rule.action)
        val selectors = rule.matches!!.map { Selector.parse(it) }
        val transform = Transform<Node>(
            getAttr = { target, name ->
                val node = ((target as? QueryContext<*>)?.current ?: target) as Node
                when (name) {
                    "text" -> node.text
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
        fun target(vararg children: Node): Node? {
            val root = Node("FrameLayout", children = children)
            var target: Node? = null
            for (selector in selectors) {
                target = transform.querySelector(root, selector) ?: return null
            }
            return target
        }
        val entry = Node("TextView", "多多视频")
        val back = Node("ImageView", desc = "返回", clickable = true)
        fun tabs(visible: Boolean) = Node(
            "HorizontalScrollView",
            children = arrayOf(
                Node("TextView", "直播"),
                Node("TextView", "关注", visible = visible),
                Node("TextView", "推荐"),
            ),
        )
        assertNull(target(entry, Node("TextView", "推荐")))
        assertNull(target(entry, *tabs(true).children, back))
        assertNull(target(tabs(false), back))
        assertNull(target(tabs(true), Node("ImageView", desc = "返回")))
        assertNull(target(tabs(true), Node("ImageView", desc = "返回", visible = false, clickable = true)))
        assertSame(back, target(entry, tabs(true), back))
        assertSame(back, target(tabs(true), back))
    }
}
