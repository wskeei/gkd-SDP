package io.github.wskeei.swipegap.a11y

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WechatZhihuLaunchTest {
    private val launch = WechatZhihuLaunch()
    private val mini = "com.tencent.mm.plugin.appbrand.ui.AppBrandUI00"

    @Test
    fun onlyBindsNextMiniProgramWindowForBriefInterval() {
        launch.click(100, "h75", "obc", "知乎")
        assertFalse(launch.matches(150, 7))
        launch.window(200, mini, 7)
        launch.window(210, mini, 7)
        assertTrue(launch.matches(300, 7))
        assertFalse(launch.matches(300, 8))
        assertFalse(launch.matches(3100, 7))
        launch.window(3200, mini, 8)
        assertFalse(launch.matches(3201, 8))
    }

    @Test
    fun rejectsLookalikesAndInterruptedLaunches() {
        for ((id, name) in listOf("d98" to "知乎", "odf" to "知乎日报", "obc" to "其他")) {
            launch.click(100, if (id == "obc") "h75" else "mem", id, name)
            launch.window(150, mini, 7)
            assertFalse(launch.matches(200, 7))
        }
        launch.click(100, "mem", "odf", "知乎")
        launch.window(120, "com.tencent.mm.ui.LauncherUI", 1)
        launch.window(150, mini, 7)
        assertFalse(launch.matches(200, 7))
        launch.click(300, "mem", "odf", "知乎")
        launch.window(350, mini, 7)
        assertTrue(launch.matches(360, 7))
        launch.clear()
        assertFalse(launch.matches(370, 7))
        launch.click(400, "h75", "obc", "知乎")
        launch.window(390, mini, 7)
        assertFalse(launch.matches(410, 7))
    }

    @Test
    fun duplicateOrDelayedWindowsCannotAuthorizeAnotherMiniProgram() {
        launch.click(100, "h75", "obc", "知乎")
        launch.window(120, mini, 7)
        launch.window(130, mini, 8)
        assertFalse(launch.matches(140, 8))
        assertFalse(launch.matches(140, 7))
        launch.click(200, "mem", "odf", "知乎")
        launch.window(2300, mini, 8)
        assertFalse(launch.matches(2301, 8))
        launch.click(3000, "mem", "odf", "知乎")
        launch.window(3010, mini + "Fake", 9)
        assertFalse(launch.matches(3020, 9))
        launch.click(4000, "h75", "obc", "知乎")
        launch.click(4010, "h75", "obc", "其他")
        launch.window(4020, mini, 10)
        assertFalse(launch.matches(4030, 10))
    }

    @Test
    fun doesNotMixSearchAndRecentEntryLayouts() {
        assertFalse(WechatZhihuLaunch.isEntry("mem", "obc", "知乎"))
        assertFalse(WechatZhihuLaunch.isEntry("h75", "odf", "知乎"))
        assertFalse(WechatZhihuLaunch.isEntry("other", "odf", "知乎"))
        assertTrue(WechatZhihuLaunch.isEntry("mem", "odf", "知乎"))
        assertTrue(WechatZhihuLaunch.isEntry("h75", "obc", "知乎"))
    }

    @Test
    fun delayedCheckRequiresBothOfficialFieldsAndTheOriginalWindow() {
        fun verify(name: String?, operator: String?, restored: Int = 7) {
            launch.confirmMenu(30_000, 7, restored, name, operator)
        }
        val operator = "北京智者天下科技有限公司"
        verify("知乎", null)
        assertFalse(launch.matches(30_001, 7))
        verify("知乎", "其他")
        assertFalse(launch.matches(30_001, 7))
        verify("知乎日报", operator)
        assertFalse(launch.matches(30_001, 7))
        verify("知乎", operator, 8)
        assertFalse(launch.matches(30_001, 8))
        verify("知乎", operator)
        assertTrue(launch.matches(30_001, 7))
        assertFalse(launch.matches(30_001, 8))
        assertFalse(launch.matches(32_001, 7))
        launch.window(30_100, mini, 9)
        assertFalse(launch.matches(30_101, 9))
    }

    @Test
    fun neverChecksOrdinaryWechatScreensOrSimilarLayouts() {
        assertTrue(WechatZhihuLaunch.isMiniProgram(mini))
        assertFalse(WechatZhihuLaunch.isMiniProgram("com.tencent.mm.ui.LauncherUI"))
        assertFalse(WechatZhihuLaunch.isMiniProgram(mini + "Other"))
        assertFalse(WechatZhihuLaunch.isMiniProgram(null))
        assertTrue(WechatZhihuLaunch.isCandidate(listOf("首页", "我的"), "热榜", "推荐"))
        assertFalse(WechatZhihuLaunch.isCandidate(listOf("首页", "其他", "我的"), "热榜", "推荐"))
        assertFalse(WechatZhihuLaunch.isCandidate(listOf("首页", "我的"), "热门", "推荐"))
    }
}
