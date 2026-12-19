package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import li.songe.selector.QueryContext
import li.songe.selector.Selector
import li.songe.selector.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JdDiscoveryTest {
    private class Node(
        val name: String,
        val id: String = "",
        val visible: Boolean = true,
        vararg val children: Node,
    )

    @Test
    fun onlyExitsTheVisibleDiscoveryPageEvenWhenTheBottomBarIsHidden() {
        val preset = AppRulePreset.forApp("com.jingdong.app.mall").single()
        val source = File("src/main/assets/${preset.asset}").readText()
        val local = preset.install(RawSubscription(LOCAL_SUBS_ID, "本地订阅", 1), source)
        assertSame(local, preset.install(local, source))
        val group = local.apps.single().groups.single()
        assertTrue(group.valid && group.matchRoot == true)
        val rule = group.rules.single()
        assertEquals(listOf(".MainFrameActivity"), rule.activityIds)
        assertEquals("back", rule.action)
        val selectors = rule.matches!!.map { Selector.parse(it) }
        val transform = Transform<Node>(
            getAttr = { target, name ->
                val node = ((target as? QueryContext<*>)?.current ?: target) as Node
                when (name) {
                    "id" -> node.id
                    "visibleToUser" -> node.visible
                    else -> null
                }
            },
            getName = { it.name },
            getChildren = { it.children.asSequence() },
            getParent = { null },
        )
        fun matches(vararg children: Node): Boolean {
            val root = Node("android.widget.FrameLayout", children = children)
            return selectors.all { transform.querySelector(root, it) != null }
        }
        val prefix = "com.jd.lib.Discovery.feature:id/"
        val pager = Node("androidx.viewpager.widget.ViewPager", prefix + "eo")
        val header = Node("android.widget.HorizontalScrollView", prefix + "d3")
        val home = Node("android.widget.HorizontalScrollView", "com.jingdong.app.mall:id/bjf")
        val bar = Node("android.widget.LinearLayout", "com.jingdong.app.mall:id/fl")
        assertFalse(matches(home, bar))
        assertFalse(matches(pager, home, bar))
        assertFalse(matches(header, bar))
        assertFalse(matches(Node(pager.name, pager.id, visible = false), header))
        assertFalse(matches(pager, Node(header.name, header.id, visible = false)))
        assertTrue(matches(pager, header, bar))
        assertTrue(matches(pager, header))
    }
}
