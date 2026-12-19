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

class AlipayFinanceTest {
    private data class Node(val name: String, val text: String, val visible: Boolean = true, val id: String? = null)

    private val appId = "com.eg.android.AlipayGphone"
    private val webActivity = "com.alipay.mobile.nebulax.xriver.activity.XRiverActivity"
    private val titleId = "com.alipay.multiplatform.phone.xriver_integration:id/textView_title"
    private val stockId = "com.antfortune.wealth.stock:id/text"

    @Test
    fun installsIndependentlyAndOnlyMatchesTheVisibleDestination() {
        val presets = AppRulePreset.forApp(appId)
        assertEquals(5, presets.size)
        var local = RawSubscription(LOCAL_SUBS_ID, "本地订阅", 2)
        val pages = mapOf(
            "指数+" to Node("android.widget.Image", "指数+背景图"),
            "黄金" to Node("android.widget.TextView", "黄金", id = titleId),
            "股票" to Node("android.widget.TextView", "行情", id = stockId),
            "基金" to Node("android.widget.TextView", "基金", id = titleId),
        )
        for ((label, page) in pages) {
            val preset = presets.single { it.groupName == "$label-打开即退出" }
            val source = File("src/main/assets/${preset.asset}").readText()
            local = preset.install(local, source)
            assertSame(local, preset.install(local, source))
            val app = local.apps.single()
            assertEquals(appId, app.id)
            val group = app.groups.single(preset::isPreset)
            assertTrue(group.valid && group.matchRoot == true)
            val rule = group.rules.single()
            val activity = if (label == "股票") "com.antfortune.wealth.stock.StockMainActivity" else webActivity
            assertEquals(listOf(activity), rule.activityIds)
            assertEquals("back", rule.action)
            val selector = Selector.parse(rule.matches!!.single())
            assertTrue(label, matches(selector, page))
            assertFalse(label, matches(selector, page.copy(visible = false)))
            assertFalse(label, matches(selector, page.copy(text = "黄金基金")))
            for ((other, node) in pages) {
                if (other != label) assertFalse(matches(selector, node))
                assertFalse(matches(selector, Node("android.widget.TextView", other,
                    id = "com.alipay.android.widget.fortunehome:id/title")))
            }
        }
        assertEquals(4, local.apps.single().groups.size)
    }

    @Test
    fun quoteDetailsRequireBothVisibleControlsAndLeaveSearchResultsAlone() {
        val preset = AppRulePreset.AlipayQuoteDetail
        val source = File("src/main/assets/${preset.asset}").readText()
        val local = preset.install(RawSubscription(LOCAL_SUBS_ID, "本地订阅", 2), source)
        val app = local.apps.single()
        assertEquals(appId, app.id)
        val group = app.groups.single()
        assertTrue(group.valid && group.matchRoot == true)
        val rule = group.rules.single()
        assertEquals(listOf("com.antfortune.wealth.stock.common.cube.page.CubePageActivity"), rule.activityIds)
        assertEquals("back", rule.action)
        val selectors = rule.matches!!.map { Selector.parse(it) }
        fun triggers(vararg nodes: Node) = selectors.all { matches(it, *nodes) }

        val prefix = "com.antfortune.wealth.stock:id/"
        val title = Node("android.widget.RelativeLayout", "", id = prefix + "stock_detail_titlebar_container")
        val chart = title.copy(id = prefix + "stockdetail_chart_view_container")
        val input = Node("android.widget.EditText", "示例指数", id = "com.alipay.mobile.antui:id/search_input_box")
        val results = Node(
            "androidx.recyclerview.widget.RecyclerView",
            "示例股票",
            id = "com.alipay.android.phone.businesscommon.globalsearch:id/feed_list",
        )
        assertTrue(triggers(title, chart))
        assertFalse(triggers(input, results))
        assertFalse(triggers(title))
        assertFalse(triggers(chart))
        assertFalse(triggers(title.copy(visible = false), chart))
        assertFalse(triggers(title, chart.copy(visible = false)))
        assertTrue(triggers(chart, title))
    }

    private fun matches(selector: Selector, vararg children: Node): Boolean {
        val root = Node("android.widget.FrameLayout", "")
        val transform = Transform<Node>(
            getAttr = { target, name ->
                val node = ((target as? QueryContext<*>)?.current ?: target) as Node
                when (name) {
                    "id" -> node.id
                    "text" -> node.text
                    "visibleToUser" -> node.visible
                    else -> null
                }
            },
            getName = { it.name },
            getChildren = { if (it === root) children.asSequence() else emptySequence() },
            getParent = { if (it === root) null else root },
        )
        return transform.querySelector(root, selector) != null
    }
}
