package li.songe.selector

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class QueryUnitTest {

    @Test
    fun regexp() {
        val selector = Selector.parse("[text~=`.*\\\\d+`]")
        val nodes = transform.querySelectorAll(Snapshots.history, selector).toList()
        assertEquals(
            listOf(
                126, 124, 105, 106, 102, 99, 96, 93, 94, 90, 91, 87, 88, 84,
                85, 81, 78, 61, 58, 55, 52, 49, 46, 43, 40, 37, 34,
            ),
            nodes.map { it.id },
        )
    }

    @Test
    fun example1() {
        val selector = Selector.parse(
            "@TextView[getPrev(0).text=`签到提醒`] - [text=`签到提醒`] <<n [vid=`webViewContainer`]"
        )
        val nodes = transform.querySelectorAll(Snapshots.reminder, selector).toList()
        assertEquals(32, nodes.single().id)
    }

    @Test
    fun example2() {
        val selector = Selector.parse(
            "@[id=`com.byted.pangle.m:id/tt_splash_skip_btn`] <<n [id=`com.coolapk.market:id/ad_container`]"
        )
        val nodes = transform.querySelectorAll(Snapshots.splash, selector).toList()
        assertEquals(17, nodes.single().id)
    }

    @Test
    fun example3() {
        val selector = Selector.parse(
            "[text=`搜索历史`] + [_id=161] -> [text=`清除`] <2 [id=`com.coolapk.market:id/close_view`]"
        )
        val nodes = transform.querySelectorAll(Snapshots.history, selector).toList()
        assertEquals(161, nodes.single().id)
        val contexts = transform.querySelectorAllContext(Snapshots.history, selector).toList()
        assertEquals(
            listOf("163 <2 161", "161 -> 163", "160 + 161"),
            contexts.single().unitResults.single().path(),
        )
    }

    @Test
    fun example4() {
        val selector = Selector.parse(
            "([_id=62] <<n [_id=28]) && (ImageView < FrameLayout <n ViewGroup[desc^=\"直播\"] - ViewGroup >4 FrameLayout[index=0] +2 FrameLayout > @TextView[index=parent.childCount.minus(1)] <<n FrameLayout[vid=\"content\"])"
        )
        val nodes = transform.querySelectorAllContext(Snapshots.layout, selector).toList()
        val result = nodes.single()
        assertEquals(77, result.target.id)
        assertEquals(
            listOf(
                listOf("62 <<34 28"),
                listOf("77 <<49 28", "75 > 77", "69 +2 75", "65 >4 69", "82 - 65", "83 < 82", "84 < 83"),
            ),
            result.unitResults.map { it.path() },
        )
    }

    @Test
    fun example5() {
        val selector =
            Selector.parse("ImageView[width>540] + View -> ImageView[width<71] - View[text=null][clickable=true]")
        val nodes = transform.querySelectorAllContext(Snapshots.images, selector).toList()
        val result = nodes.single()
        assertEquals(43, result.target.id)
        assertEquals(listOf("44 - 43", "43 -> 44", "42 + 43"), result.unitResults.single().path())
    }

    @Test
    fun example6() {
        val selector = Selector.parse("[parent=null]")
        val targetNode = selector.match(Snapshots.layout, transform, MatchOption.default)
        assertSame(Snapshots.layout, targetNode)
        val nodes = transform.querySelectorAllContext(Snapshots.layout, selector).toList()
        assertTrue(nodes.isEmpty())
    }

    private fun QueryResult.UnitResult<Node>.path() =
        getNodeConnectPath(transform).map { "${it.target.id} ${it.formatConnectOffset} ${it.source.id}" }
}
