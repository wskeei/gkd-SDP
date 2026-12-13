package io.github.wskeei.swipegap.a11y

/** A verified entry or menu authorizes only one mini-program window. */
internal class WechatZhihuLaunch {
    private var clickedAt: Long? = null
    private var windowId: Int? = null

    @Synchronized
    fun clear() {
        clickedAt = null
        windowId = null
    }

    @Synchronized
    fun click(time: Long, layout: String, titleId: String, title: String) {
        clear()
        if (isEntry(layout, titleId, title)) {
            clickedAt = time
        }
    }

    @Synchronized
    fun window(time: Long, activity: String, id: Int) {
        val start = clickedAt ?: return
        if (time - start !in 0..launchTimeoutMs || id < 0 || !miniProgram.matches(activity) ||
            (windowId != null && windowId != id)
        ) {
            clear()
            return
        }
        windowId = id
    }

    @Synchronized
    fun confirmMenu(time: Long, original: Int, restored: Int, name: String?, operator: String?): Boolean {
        if (original < 0 || restored != original ||
            name != "知乎" || operator != "北京智者天下科技有限公司"
        ) return false
        clickedAt = time
        windowId = original
        return true
    }

    @Synchronized
    fun matches(time: Long, id: Int): Boolean {
        val start = clickedAt ?: return false
        return windowId == id && time - start in 0..launchTimeoutMs
    }

    companion object {
        private const val launchTimeoutMs = 2_000L
        private val miniProgram = Regex("""com\.tencent\.mm\.plugin\.appbrand\.ui\.AppBrandUI[0-9]+""")

        fun isMiniProgram(activity: String?) = activity != null && miniProgram.matches(activity)

        fun isCandidate(tabs: List<String>, first: String?, second: String?) =
            tabs == listOf("首页", "我的") && first == "热榜" && second == "推荐"

        // WeChat 8.0.80: recent mini programs and global search use different entry layouts.
        fun isEntry(layout: String, titleId: String, title: String): Boolean =
            title == "知乎" && when (layout) {
                "h75" -> titleId == "obc"
                "mem" -> titleId == "odf"
                else -> false
            }
    }
}
