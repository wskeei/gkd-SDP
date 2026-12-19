package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import java.time.LocalDateTime
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.service.InterceptOverlayService
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import java.util.concurrent.ConcurrentHashMap


object UrlBlockerEngine {
    private const val TAG = "UrlBlockerEngine"

    private data class Snapshot(
        val rules: List<UrlBlockRule>,
        val browsers: Map<String, BrowserConfig>,
        val schedule: UrlSchedule,
    )

    @Volatile
    private var snapshot: Snapshot? = null

    // 冷却时间缓存，防止重复触发
    private val cooldownMap = ConcurrentHashMap<String, Long>()
    private val pendingMap = ConcurrentHashMap<String, Boolean>()
    private const val COOLDOWN_MS = 5000L  // 5秒冷却时间

    // 是否启用 URL 拦截
    val enabledFlow = MutableStateFlow(true)

    init {
        // 监听规则和浏览器配置变化
        appScope.launch(Dispatchers.IO) {
            combine(
                DbSet.urlBlockRuleDao.queryEnabled(),
                DbSet.browserConfigDao.queryEnabled(),
                DbSet.urlRuleGroupDao.queryEnabled(),
                DbSet.urlTimeRuleDao.queryEnabled()
            ) { rules, browsers, groups, timeRules ->
                Snapshot(rules, browsers.associateBy { it.packageName }, UrlSchedule(groups, timeRules))
            }.collect { updated ->
                snapshot = updated
                recheckBrowser(updated)
            }
        }

        appScope.launch(Dispatchers.IO) {
            scheduleClock.collectScheduleChanges { before, now ->
                val current = snapshot ?: return@collectScheduleChanges
                if (topActivityFlow.value.appId !in current.browsers) return@collectScheduleChanges
                if (current.rules.any { current.schedule.active(it, now) && !current.schedule.active(it, before) }) {
                    recheckBrowser(current)
                }
            }
        }

        // 初始化内置浏览器配置
        appScope.launch(Dispatchers.IO) {
            DbSet.browserConfigDao.insertIgnore(BrowserConfig.BUILTIN_BROWSERS)
        }
    }

    private fun recheckBrowser(current: Snapshot) {
        val owner = sdpRuntimeFeatureCoordinator.currentOwner() ?: return
        val engine = owner.runtime?.ruleEngine ?: return
        val pkg = topActivityFlow.value.appId
        checkBrowser(pkg, engine, owner, current, scheduled = true)
    }

    /**
     * 处理无障碍事件，检测浏览器 URL
     */
    fun onAccessibilityEvent(
        event: AccessibilityEvent,
        ruleEngine: A11yRuleEngine?,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ) {
        // 只处理内容变化和窗口状态变化事件
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            return
        }

        val packageName = event.packageName?.toString() ?: return
        checkBrowser(packageName, ruleEngine ?: return, owner, snapshot ?: return, scheduled = false)
    }

    private fun checkBrowser(
        packageName: String,
        engine: A11yRuleEngine,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        current: Snapshot,
        scheduled: Boolean,
    ) {
        if (!enabledFlow.value || !isOwnerCurrent(owner) || current.rules.isEmpty()) return
        val browser = current.browsers[packageName] ?: return
        val last = cooldownMap[packageName]
        if (last != null && SystemClock.elapsedRealtime() - last < COOLDOWN_MS) return
        val url = tryReadUrl(engine, browser, scheduled) ?: return
        val rule = current.schedule.match(current.rules, url, LocalDateTime.now()) ?: return
        if (snapshot !== current || !isOwnerCurrent(owner)) return
        if (scheduled && topActivityFlow.value.appId != packageName) return
        if (pendingMap.putIfAbsent(packageName, true) != null) return
        sdpRuntimeFeatureCoordinator.recordDecision(owner, "url-blocker", packageName, "matched")
        executeBlock(rule, packageName, owner, scheduled)
    }

    /**
     * 尝试从浏览器读取当前 URL
     */
    private fun tryReadUrl(ruleEngine: A11yRuleEngine, browserConfig: BrowserConfig, scheduled: Boolean): String? {
        return try {
            val rootNode = ruleEngine.safeActiveWindow ?: return null
            if (rootNode.packageName?.toString() != browserConfig.packageName) return null
            // A timer has no originating browser event. Never treat page text as the address.
            if (scheduled) {
                rootNode.findAccessibilityNodeInfosByViewId(browserConfig.urlBarId)
                    .firstOrNull { it.isVisibleToUser }?.text?.toString()?.takeIf { it.isNotBlank() }
            } else {
                findUrlBarText(rootNode, browserConfig.urlBarId)
            }
        } catch (_: Exception) {
            if (META.debuggable) {
                Log.e(TAG, "Failed to read URL")
            }
            null
        }
    }

    /**
     * 在节点树中查找地址栏文本
     */
    private fun findUrlBarText(root: AccessibilityNodeInfo, urlBarId: String): String? {
        // 首先尝试通过 ID 查找
        val nodes = root.findAccessibilityNodeInfosByViewId(urlBarId)
        if (nodes.isNotEmpty()) {
            val text = nodes[0].text?.toString()
            if (!text.isNullOrBlank()) {
                return text
            }
        }

        // 备用方案：遍历查找可能的地址栏
        return findUrlBarTextRecursive(root, 0)
    }

    /**
     * 递归查找地址栏文本（备用方案）
     */
    private fun findUrlBarTextRecursive(node: AccessibilityNodeInfo, depth: Int): String? {
        if (depth > 10) return null  // 限制深度

        val text = node.text?.toString()
        if (text != null && looksLikeUrl(text)) {
            return text
        }

        for (i in 0 until node.childCount.coerceAtMost(20)) {
            val child = node.getChild(i) ?: continue
            val result = findUrlBarTextRecursive(child, depth + 1)
            if (result != null) return result
        }

        return null
    }

    /**
     * 判断文本是否看起来像 URL
     */
    private fun looksLikeUrl(text: String): Boolean {
        val t = text.trim().lowercase()
        return (t.startsWith("http://") || t.startsWith("https://") || t.contains(".com") ||
                t.contains(".cn") || t.contains(".net") || t.contains(".org")) &&
                !t.contains(" ") && t.length > 5
    }

    /**
     * 执行拦截操作
     */
    private fun executeBlock(
        rule: UrlBlockRule,
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        scheduled: Boolean,
    ) {
        appScope.launch(Dispatchers.Main) {
            try {
                if (!isOwnerCurrent(owner)) return@launch
                if (scheduled && topActivityFlow.value.appId != packageName) return@launch
                // 1. 先跳转到安全页面
                var redirectAccepted = false
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rule.redirectUrl)).apply {
                        setPackage(packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    io.github.wskeei.swipegap.app.startActivity(intent)
                    redirectAccepted = true
                    LogUtils.d("URL redirect succeeded", "package=$packageName", "ruleId=${rule.id}")
                } catch (e: Exception) {
                    LogUtils.d("URL redirect rejected", "package=$packageName", "ruleId=${rule.id}", e::class.java.simpleName)
                    // 如果无法在同一浏览器打开，尝试用默认浏览器
                    if (!isOwnerCurrent(owner)) return@launch
                    try {
                        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(rule.redirectUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        io.github.wskeei.swipegap.app.startActivity(fallbackIntent)
                        redirectAccepted = true
                    } catch (e2: Exception) {
                        LogUtils.d("URL fallback redirect rejected", "package=$packageName", "ruleId=${rule.id}", e2::class.java.simpleName)
                    }
                }

                // 2. 显示全屏拦截（如果启用）
                val accepted = if (rule.showIntercept) {
                    // 延迟一点显示全屏拦截，让跳转先完成
                    kotlinx.coroutines.delay(300)
                    if (!isOwnerCurrent(owner)) return@launch
                    showInterceptOverlay(rule) == OverlayLaunchResult.Accepted
                } else {
                    redirectAccepted
                }
                if (accepted && isOwnerCurrent(owner)) {
                    cooldownMap[packageName] = SystemClock.elapsedRealtime()
                    sdpRuntimeFeatureCoordinator.recordDecision(owner, "url-blocker", packageName, "overlay_accepted")
                } else if (!accepted) {
                    sdpRuntimeFeatureCoordinator.recordDecision(owner, "url-blocker", packageName, "overlay_rejected")
                }
            } finally {
                pendingMap.remove(packageName)
            }
        }
    }

    private fun isOwnerCurrent(owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?): Boolean {
        return owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)
    }

    /**
     * 显示全屏拦截界面
     */
    private fun showInterceptOverlay(rule: UrlBlockRule): OverlayLaunchResult {
        val intent = Intent(io.github.wskeei.swipegap.app, InterceptOverlayService::class.java).apply {
            putExtra(InterceptOverlayService.EXTRA_SUBS_ID, -2L)  // URL 拦截使用特殊 ID (-2 区别于默认的 -1)
            putExtra(InterceptOverlayService.EXTRA_GROUP_KEY, 0)
            putExtra(InterceptOverlayService.EXTRA_MESSAGE, rule.interceptMessage)
            putExtra(InterceptOverlayService.EXTRA_COOLDOWN, 10)
            putExtra(
                InterceptOverlayService.EXTRA_EVENT_KEY,
                SelfControlElapsedPolicy.urlInterceptEventKey(rule.id),
            )
            putExtra(
                InterceptOverlayService.EXTRA_EVENT_KIND,
                SelfControlAttempt.KIND_URL_INTERCEPT,
            )
            putExtra(InterceptOverlayService.EXTRA_SUBJECT_ID, rule.id.toString())
            putExtra(
                InterceptOverlayService.EXTRA_SUBJECT_LABEL,
                rule.name.ifBlank { app.getString(R.string.i18n_overlay_website_rule, rule.id.toString()) },
            )
            putExtra(InterceptOverlayService.EXTRA_URL_RULE_ID, rule.id)
            putExtra(InterceptOverlayService.EXTRA_URL_RULE_NAME, rule.name)
        }
        return selfControlOverlayLauncher.launch(intent)
    }

    /**
     * 清除冷却时间缓存
     */
    fun clearCooldown() {
        cooldownMap.clear()
        pendingMap.clear()
        sdpRuntimeFeatureCoordinator.invalidateCurrentApp("url-overlay-mount-failed")
    }
}
