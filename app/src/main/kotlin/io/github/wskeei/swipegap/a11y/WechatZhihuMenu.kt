package io.github.wskeei.swipegap.a11y

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import io.github.wskeei.swipegap.data.WechatPreset
import kotlinx.coroutines.delay

private fun AccessibilityNodeInfo.views(id: String) =
    findAccessibilityNodeInfosByViewId("${WechatPreset.APP_ID}:id/$id").filter { it.isVisibleToUser }

private fun AccessibilityNodeInfo.button(id: String) =
    views(id).singleOrNull()?.takeIf { it.isClickable && it.isEnabled }

// Only inspect the top-level WebView navigation, never search article or feed text.
private fun AccessibilityNodeInfo.homeNavigation(): AccessibilityNodeInfo? {
    var remaining = 72
    fun visit(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (--remaining < 0 || depth > 24) return null
        if (node.className?.toString() == "android.webkit.WebView") return node.getChild(2)
        for (i in 0 until node.childCount.coerceAtMost(8)) {
            val child = node.getChild(i) ?: continue
            visit(child, depth + 1)?.let { return it }
        }
        return null
    }
    return visit(this, 0)
}

private fun AccessibilityNodeInfo.homeMenuButton(): AccessibilityNodeInfo? {
    val tabs = views("a0g").map { it.text.toString() }
    if (tabs.size != 2 || button("gn") == null) return null
    val nav = homeNavigation() ?: return null
    val first = nav.getChild(0)?.text?.toString()
    val second = nav.getChild(1)?.text?.toString()
    if (!WechatZhihuLaunch.isCandidate(tabs, first, second)) return null
    return button("go")
}

private suspend fun A11yCommonImpl.awaitWechatWindow(
    current: () -> Boolean,
    ready: (AccessibilityNodeInfo) -> Boolean,
): AccessibilityNodeInfo? {
    repeat(10) {
        delay(100)
        if (!current()) return null
        val root = windowNodeInfo ?: return@repeat
        if (root.packageName?.toString() != WechatPreset.APP_ID) return null
        if (ready(root)) return root
    }
    return null
}

internal suspend fun WechatZhihuLaunch.checkWechatMenu(
    service: A11yCommonImpl,
    current: () -> Boolean,
): Boolean {
    try {
        val root = service.windowNodeInfo ?: return false
        if (root.packageName?.toString() != WechatPreset.APP_ID) return false
        val more = root.homeMenuButton() ?: return false
        if (!current() || !more.refresh() || !more.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return false
        val menu = service.awaitWechatWindow(current) {
            it.windowId != root.windowId && it.button("ohv") != null && it.views("b5v").isNotEmpty()
        } ?: return false
        // WeChat loads the publisher asynchronously. Never accept a name on its own.
        val details = service.awaitWechatWindow(current) {
            it.windowId == menu.windowId && it.views("r9v").singleOrNull()?.text != null &&
                it.views("k3f").singleOrNull()?.text != null
        }
        val name = details?.views("k3f")?.singleOrNull()?.text?.toString()
        val operator = details?.views("r9v")?.singleOrNull()?.text?.toString()
        // Dismiss only the menu we opened, even if verification failed. Never issue global Back.
        val active = service.windowNodeInfo ?: return false
        if (active.windowId != menu.windowId) return false
        val dismiss = active.button("ohv") ?: return false
        if (!current() || !dismiss.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return false
        if (details == null) return false
        // Let the menu dismissal and its click/window events finish before binding the restored window.
        delay(500)
        val restored = service.awaitWechatWindow(current) {
            it.windowId == root.windowId && it.homeMenuButton() != null
        } ?: return false
        return current() && confirmMenu(
            SystemClock.uptimeMillis(), root.windowId, restored.windowId, name, operator
        )
    } catch (_: IllegalStateException) {
        // The accessibility window was detached during the check.
        return false
    }
}
