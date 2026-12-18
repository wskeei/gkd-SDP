package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import li.songe.selector.QueryContext
import li.songe.selector.Selector
import li.songe.selector.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class XVideoTest {
    private val source = File("src/main/assets/x-video.json").readText()

    @Test
    fun installsOnlyForXAndPreservesLocalRulesAfterReload() {
        val preset = AppRulePreset.XVideo
        assertEquals(listOf(preset), AppRulePreset.forApp("com.twitter.android"))
        assertEquals(listOf(AppRulePreset.Channels, AppRulePreset.Zhihu), AppRulePreset.forApp("com.tencent.mm"))
        assertTrue(AppRulePreset.forApp("example.app").isEmpty())
        val local = RawSubscription(LOCAL_SUBS_ID, "本地订阅", 2)
        val channels = AppRulePreset.Channels
        val existing = channels.install(local, File("src/main/assets/${channels.asset}").readText())
        val installed = preset.install(existing, source)
        assertSame(existing.apps.single(), installed.apps.first())
        val saved = RawSubscription.parse(Json.encodeToString(installed), json5 = false)
        val x = saved.apps.last()
        assertEquals("com.twitter.android", x.id)
        assertTrue(preset.isPreset(x.groups.single()))
        assertSame(saved, preset.install(saved, source))
        val conflict = x.copy(groups = listOf(x.groups.single().copy(name = "自定义")))
        assertThrows(IllegalStateException::class.java) {
            preset.install(local.copy(apps = listOf(conflict)), source)
        }
        assertThrows(IllegalStateException::class.java) { channels.install(local, source) }
    }

    private class Node(
        val id: String,
        val visible: Boolean = true,
        val desc: String? = null,
        vararg val children: Node,
    )

    @Test
    fun onlyClicksTheBackButtonInsideTheVisibleVideoTab() {
        val group = RawSubscription.parseAppGroup(Json.parseToJsonElement(source).jsonObject)
        assertTrue(group.valid && group.matchRoot == true)
        val rule = group.rules.single()
        assertEquals("clickNode", rule.action)
        val selectors = rule.matches!!.map { Selector.parse(it) }
        val transform = Transform<Node>(
            getAttr = { target, name ->
                val node = ((target as? QueryContext<*>)?.current ?: target) as Node
                when (name) {
                    "id" -> node.id
                    "visibleToUser" -> node.visible
                    "desc" -> node.desc
                    "clickable" -> node.desc != null
                    else -> null
                }
            },
            getName = { if (it.desc != null) "android.widget.ImageView" else "android.view.View" },
            getChildren = { it.children.asSequence() },
            getParent = { null },
        )
        val outside = Node("", desc = "返回")
        fun target(vararg nodes: Node): Node? {
            val root = Node("root", children = arrayOf(outside, *nodes))
            var result: Node? = null
            for (selector in selectors) {
                result = transform.querySelector(root, selector) ?: return null
            }
            return result
        }
        val player = Node("ImmersiveVideo")
        val back = Node("", desc = "返回")
        fun tab(vararg nodes: Node) = Node("VideoTab", children = arrayOf(Node("", children = nodes)))
        for (label in listOf("返回", "Back")) {
            val button = Node("", desc = label)
            assertSame(button, target(tab(player, button)))
        }
        assertSame(null, target(Node("MainLanding"), Node("timeline_post"), back))
        assertSame(null, target(tab(Node("ImmersiveVideo", false), back)))
        assertSame(null, target(tab(Node("ImmersiveVideoPreview"), back)))
        assertSame(null, target(tab(player)))
        assertSame(null, target(tab(player, Node("", false, "返回"))))
        assertSame(null, target(tab(player, Node("", desc = "更多"))))
        assertSame(null, target())
    }
}
