package io.github.wskeei.swipegap.a11y

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.getAndUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.ActionPerformer
import io.github.wskeei.swipegap.data.ActionResult
import io.github.wskeei.swipegap.data.AppRule
import io.github.wskeei.swipegap.data.GkdAction
import io.github.wskeei.swipegap.data.ResolvedRule
import io.github.wskeei.swipegap.data.RpcError
import io.github.wskeei.swipegap.data.RuleStatus
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.WechatPreset
import io.github.wskeei.swipegap.data.toSelectorRuleSnapshot
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.isActivityVisible
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.service.EventService
import io.github.wskeei.swipegap.service.InterceptOverlayService
import io.github.wskeei.swipegap.service.topAppIdFlow
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.store.actualBlockA11yAppList
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.AutomatorModeOption
import io.github.wskeei.swipegap.util.InterceptUtils
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.RuleSummary
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.runMainPost
import io.github.wskeei.swipegap.util.showActionToast
import io.github.wskeei.swipegap.util.systemUiAppId
import li.songe.selector.MatchOption
import li.songe.selector.Selector
import java.util.concurrent.Executors
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume


private val eventDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
private val queryDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
private val actionDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

private val latestServiceMode = atomic(0)
private val latestServiceTime = atomic(0L)

class A11yRuleEngine(val service: A11yCommonImpl) {
    private val a11yContext = A11yContext(this)
    private val effective
        get() = latestServiceMode.value == service.mode.value &&
            runtimeOwner?.let(sdpRuntimeFeatureCoordinator::isCurrent) == true
    private val hasOthersService = when (service.mode) {
        AutomatorModeOption.A11yMode -> uiAutomationFlow.value != null
        AutomatorModeOption.AutomationMode -> A11yService.instance != null
    }
    private var runtimeOwner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null

    fun onA11yConnected() {
        val serviceTime = System.currentTimeMillis()
        latestServiceMode.value = service.mode.value
        latestServiceTime.value = serviceTime
        runtimeOwner = sdpRuntimeFeatureCoordinator.attach(service)
        zhihuLaunch.clear()
        observeZhihuRechecks()
        if (service is AccessibilityService) {
            observeWechatClicks(service)
        }
        if (storeFlow.value.enableBlockA11yAppList && !actualBlockA11yAppList.contains(topAppIdFlow.value)) {
            startQueryJob(byForced = true)
        }
        runMainPost(1000L) {// 共存 1000ms, 等待另一个服务稳定
            if (latestServiceTime.value == serviceTime) {
                when (service.mode) {
                    AutomatorModeOption.A11yMode -> uiAutomationFlow.value?.shutdown(true)
                    AutomatorModeOption.AutomationMode -> A11yService.instance?.shutdown(true)
                }
            }
        }
    }

    fun onA11yDisconnected() {
        zhihuRechecks?.cancel()
        wechatObserver?.cancel()
        zhihuLaunch.clear()
        runtimeOwner?.let { owner ->
            runtimeOwner = null
            sdpRuntimeFeatureCoordinator.detach(owner)
        }
    }

    fun onScreenForcedActive() {
        // 关闭屏幕 -> Activity::onStop -> 点亮屏幕 -> Activity::onStart -> Activity::onResume
        val a = topActivityFlow.value
        synchronized(topActivityFlow) {
            updateTopActivity(
                a.appId,
                a.activityId,
                scene = ActivityScene.ScreenOn
            )
        }
        startQueryJob()
    }

    val safeActiveWindow: AccessibilityNodeInfo?
        get() = try {
            // 某些应用耗时 554ms
            // java.lang.SecurityException: Call from user 0 as user -2 without permission INTERACT_ACROSS_USERS or INTERACT_ACROSS_USERS_FULL not allowed.
            service.windowNodeInfo?.setGeneratedTime()
        } catch (_: Throwable) {
            null
        }.apply {
            a11yContext.rootCache.value = this
        }

    val safeActiveWindowAppId: String?
        get() = safeActiveWindow?.packageName?.toString()

    private val scope get() = service.scope

    @Volatile
    private var latestStateEvent: A11yEvent? = null
    private data class QueuedA11yEvent(
        val event: A11yEvent,
        val owner: SdpRuntimeFeatureCoordinator.RuntimeOwner,
    )

    private val zhihuLaunch = WechatZhihuLaunch()

    private var wechatObserver: Job? = null
    private var zhihuRechecks: Job? = null

    private fun observeZhihuRechecks() {
        zhihuRechecks?.cancel()
        zhihuRechecks = scope.launch(Dispatchers.IO) {
            combine(activityRuleFlow, storeFlow) { activity, store ->
                val top = activity.topActivity
                if (store.enableMatch && top.appId == WechatPreset.APP_ID &&
                    WechatZhihuLaunch.isMiniProgram(top.activityId)
                ) {
                    activity.activityRules.firstOrNull {
                        it.subsItem.id == LOCAL_SUBS_ID && WechatPreset.Zhihu.isPreset(it.group)
                    }?.let { top.activityId to it }
                } else null
            }.distinctUntilChanged().collectLatest { visit ->
                if (visit == null) return@collectLatest
                val (activityId, rule) = visit
                fun current() = effective && storeFlow.value.enableMatch && isInteractive &&
                    topActivityFlow.value.sameAs(WechatPreset.APP_ID, activityId) &&
                    rule in activityRuleFlow.value.activityRules
                // Allow the entry rule to act first. Recheck a late-loading or restored page.
                delay(3_000)
                var nextDelay = 27_000L
                while (effective) {
                    if (current() && rule.status == RuleStatus.StatusOk) {
                        val confirmed = zhihuLaunch.checkWechatMenu(service, ::current)
                        if (confirmed && current()) {
                            startQueryJob(byDelayRule = rule)
                        }
                    }
                    delay(nextDelay)
                    nextDelay = 30_000L
                }
            }
        }
    }

    private fun RuleSummary.hasZhihuPreset() = appIdToRules[WechatPreset.APP_ID].orEmpty().any {
        it.subsItem.id == LOCAL_SUBS_ID && WechatPreset.Zhihu.isPreset(it.group)
    }

    // WeChat detaches the entry before the normal 100 ms event batch arrives.
    // Keep the service defaults elsewhere. UiAutomation already delivers immediately.
    private fun observeWechatClicks(accessibility: AccessibilityService) {
        wechatObserver?.cancel()
        val defaults = accessibility.serviceInfo ?: return
        val defaultTimeout = defaults.notificationTimeout
        val defaultEvents = defaults.eventTypes
        wechatObserver = scope.launch {
            combine(topActivityFlow, ruleSummaryFlow, storeFlow) { top, summary, store ->
                store.enableMatch && top.appId == WechatPreset.APP_ID && summary.hasZhihuPreset()
            }.distinctUntilChanged().collect { enabled ->
                zhihuLaunch.clear()
                val info = accessibility.serviceInfo ?: return@collect
                val events = if (enabled) defaultEvents or AccessibilityEvent.TYPE_VIEW_CLICKED else defaultEvents
                val timeout = if (enabled) 0L else defaultTimeout
                if (info.eventTypes == events && info.notificationTimeout == timeout) return@collect
                info.eventTypes = events
                info.notificationTimeout = timeout
                accessibility.serviceInfo = info
            }
        }
    }

    internal fun isZhihuWindow(node: AccessibilityNodeInfo): Boolean =
        node.packageName?.toString() == WechatPreset.APP_ID &&
            zhihuLaunch.matches(SystemClock.uptimeMillis(), node.windowId)

    private fun trackWechatLaunch(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED && event.eventType != STATE_CHANGED) return
        if (event.packageName?.toString() != WechatPreset.APP_ID ||
            (AndroidTarget.TIRAMISU && event.displayId != Display.DEFAULT_DISPLAY)
        ) {
            zhihuLaunch.clear()
            return
        }
        if (event.eventType == STATE_CHANGED) {
            zhihuLaunch.window(event.eventTime, event.className.toString(), event.windowId)
            return
        }
        zhihuLaunch.clear()
        if (event.className?.toString() != "android.widget.RelativeLayout") return
        if (!storeFlow.value.enableMatch || !ruleSummaryFlow.value.hasZhihuPreset()) return
        if (event.text.none { it.toString() == "知乎" }) return
        try {
            val entry = if (AndroidTarget.TIRAMISU) {
                event.getSource(
                    AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_BREADTH_FIRST or
                        AccessibilityNodeInfo.FLAG_PREFETCH_UNINTERRUPTIBLE
                )
            } else {
                event.source
            } ?: return
            val first = entry.getChild(0) ?: return
            val layout = first.getVid()?.toString() ?: return
            val title = when (layout) {
                "h75" -> entry.getChild(1)
                "mem" -> first.getChild(1)?.getChild(0)?.getChild(0)?.getChild(0)
                else -> null
            } ?: return
            zhihuLaunch.click(event.eventTime, layout, title.getVid().toString(), title.text.toString())
        } catch (_: IllegalStateException) {
            // A detached accessibility node cannot establish the mini program's identity.
            zhihuLaunch.clear()
        }
    }

    private var lastContentEventTime = 0L
    private var lastEventTime = 0L
    private val eventDeque = ArrayDeque<QueuedA11yEvent>()
    fun onA11yEvent(event: AccessibilityEvent?) {
        if (!effective) return
        val eventOwner = runtimeOwner ?: return
        if (!sdpRuntimeFeatureCoordinator.isCurrent(eventOwner)) return
        if (event != null) {
            trackWechatLaunch(event)
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) return
            sdpRuntimeFeatureCoordinator.onAccessibilityEvent(eventOwner, event)
        }
        if (!event.isUseful()) return
        if (!sdpRuntimeFeatureCoordinator.isCurrent(eventOwner)) return
        // 拒绝副屏无障碍事件
        if (AndroidTarget.TIRAMISU && event.displayId != Display.DEFAULT_DISPLAY) return
        onA11yFeatEvent(event)
        if (event.eventType == CONTENT_CHANGED) {
            if (!isInteractive) return // 屏幕关闭后仍然有无障碍事件 type:2048, time:8094, app:com.miui.aod, cls:android.widget.TextView
            if (event.packageName == systemUiAppId && event.packageName != topActivityFlow.value.appId) return
        }
        // 过滤部分输入法事件
        if (event.packageName == imeAppId && topActivityFlow.value.appId != imeAppId) {
            if (event.recordCount == 0 && event.action == 0 && !event.isFullScreen) return
        }
        // 直接丢弃自身事件，自行更新 topActivity
        if ((event.eventType == CONTENT_CHANGED || !isActivityVisible) && event.packageName == META.appId) return

        val a11yEvent = event.toA11yEvent() ?: return
        if (a11yEvent.type == CONTENT_CHANGED) {
            // 防止 content 类型事件过快
            if (a11yEvent.time - lastContentEventTime < 100 && a11yEvent.time - appChangeTime > 5000 && a11yEvent.time - lastTriggerTime > 3000) {
                return
            }
            lastContentEventTime = a11yEvent.time
        }
        if (!sdpRuntimeFeatureCoordinator.isCurrent(eventOwner)) return
        EventService.logEvent(event)
        if (META.debuggable) {
            Log.d(
                "onNewA11yEvent",
                "type:${event.eventType}, time:${event.eventTime - lastEventTime}, app:${event.packageName}, cls:${event.className}"
            )
        }
        if (event.eventTime < lastEventTime) {
            // 某些应用会发送负时间事件, 直接丢弃
            // type:32, time:-104, app:com.miui.home, cls:com.miui.home.launcher.Launcher
            return
        }
        if (!sdpRuntimeFeatureCoordinator.isCurrent(eventOwner)) return
        lastEventTime = event.eventTime
        if (event.eventType == STATE_CHANGED) {
            latestStateEvent = a11yEvent
        }
        synchronized(eventDeque) { eventDeque.addLast(QueuedA11yEvent(a11yEvent, eventOwner)) }
        scope.launch(eventDispatcher) { consumeEvent(a11yEvent, eventOwner) }
    }

    private val queryEvents = mutableListOf<A11yEvent>()
    private suspend fun consumeEvent(
        headEvent: A11yEvent,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner,
    ) {
        if (!sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
            synchronized(eventDeque) {
                eventDeque.removeAll { it.owner === owner && it.event === headEvent }
            }
            return
        }
        val consumedEvents = synchronized(eventDeque) {
            val first = eventDeque.firstOrNull() ?: return
            if (first.owner !== owner || first.event !== headEvent) return
            val consumed = mutableListOf<A11yEvent>()
            while (true) {
                val next = eventDeque.firstOrNull() ?: break
                if (next.owner !== owner || !next.event.sameAs(headEvent)) break
                consumed += eventDeque.removeFirst().event
            }
            consumed
        }
        if (!sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        val latestEvent = consumedEvents.last()
        val evAppId = latestEvent.appId
        val evActivityId = latestEvent.name
        val oldAppId = topActivityFlow.value.appId
        val rightAppId = if (oldAppId == evAppId) {
            evAppId
        } else {
            getTimeoutAppId() ?: return
        }
        if (rightAppId == evAppId) {
            if (latestEvent.type == STATE_CHANGED) {
                if (!sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
                synchronized(topActivityFlow) {
                    // tv.danmaku.bili, com.miui.home, com.miui.home.launcher.Launcher
                    if (isActivity(evAppId, evActivityId)) {
                        updateTopActivity(evAppId, evActivityId)
                    }
                }
            }
        }
        if (rightAppId != topActivityFlow.value.appId) {
            if (!sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
            synchronized(topActivityFlow) {
                // 从 锁屏，下拉通知栏 返回等情况, 应用不会发送事件, 但是系统组件会发送事件
                val topCpn = shizukuContextFlow.value.topCpn()
                if (topCpn?.packageName == rightAppId) {
                    updateTopActivity(topCpn.packageName, topCpn.className)
                } else {
                    updateTopActivity(rightAppId, null)
                }
            }
        }
        val activityRule = activityRuleFlow.value
        if (evAppId != rightAppId || activityRule.skipConsumeEvent || !storeFlow.value.enableMatch) {
            return
        }
        if (!sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        synchronized(queryEvents) { queryEvents.addAll(consumedEvents) }
        a11yContext.interruptKey++
        startQueryJob(byEvent = latestEvent)
    }

    private var lastGetAppIdTime = 0L
    private var lastAppId: String? = null
    private suspend fun getTimeoutAppId(): String? {
        if (lastAppId != null && System.currentTimeMillis() - lastGetAppIdTime <= 100) return lastAppId
        // 某些应用通过无障碍获取 safeActiveWindow 耗时长，导致多个事件连续堆积堵塞，无法检测到 appId 切换导致状态异常
        // https://github.com/gkd-kit/gkd/issues/622
        lastAppId = withTimeoutOrNull(100) {
            runInterruptible(Dispatchers.IO) { safeActiveWindowAppId }
        } ?: shizukuContextFlow.value.topCpn()?.packageName
        lastGetAppIdTime = System.currentTimeMillis()
        return lastAppId
    }

    // 某些场景耗时 5000 ms
    private suspend fun getTimeoutActiveWindow(): AccessibilityNodeInfo? {
        return suspendCancellableCoroutine { s ->
            val temp = atomic<Continuation<AccessibilityNodeInfo?>?>(s)
            scope.launch(Dispatchers.IO) {
                delay(500L)
                if (s.isActive) {
                    temp.getAndUpdate { null }?.resume(null)
                }
            }
            scope.launch(Dispatchers.IO) {
                val a = safeActiveWindow
                if (s.isActive) {
                    temp.getAndUpdate { null }?.resume(a)
                }
            }
        }
    }

    @Volatile
    private var querying = false

    @Synchronized
    private fun startQueryJob(
        byEvent: A11yEvent? = null,
        byForced: Boolean = false,
        byDelayRule: ResolvedRule? = null,
    ) {
        if (!effective) return
        if (!storeFlow.value.enableMatch) return
        if (activityRuleFlow.value.currentRules.isEmpty()) return
        if (querying) return
        // 无障碍从零启动时获取 safeActiveWindow 非常耗时
        if (byEvent == null && service.justStarted && !hasOthersService) return checkFutureStartJob()
        scope.launchTry(queryDispatcher) {
            querying = true
            val st = if (META.debuggable) System.currentTimeMillis() else 0L
            try {
                if (META.debuggable) {
                    Log.d(
                        "A11yRuleEngine",
                        "startQueryJob start byEvent=${byEvent != null}, byForced=$byForced, byDelayRule=${byDelayRule != null}"
                    )
                }
                queryAction(byEvent, byForced, byDelayRule)
            } finally {
                checkFutureStartJob()
                if (META.debuggable) {
                    val et = System.currentTimeMillis() - st
                    Log.d("A11yRuleEngine", "startQueryJob end $et ms")
                }
                querying = false
            }
        }
    }

    private fun checkFutureStartJob() {
        val t = System.currentTimeMillis()
        if (t - lastTriggerTime < 3000L || t - appChangeTime < 3000L) {
            scope.launch(actionDispatcher) {
                delay(300)
                startQueryJob()
            }
        } else if (activityRuleFlow.value.hasFeatureAction) {
            scope.launch(actionDispatcher) {
                delay(300)
                startQueryJob(byForced = true)
            }
        }
    }

    private fun fixAppId(rightAppId: String) {
        if (topActivityFlow.value.appId == rightAppId) return
        synchronized(topActivityFlow) {
            val topCpn = shizukuContextFlow.value.topCpn()
            if (topCpn?.packageName == rightAppId) {
                updateTopActivity(topCpn.packageName, topCpn.className)
            } else {
                updateTopActivity(rightAppId, null)
            }
        }
        scope.launch(actionDispatcher) {
            delay(300)
            startQueryJob()
        }
    }

    private suspend fun queryAction(
        byEvent: A11yEvent? = null,
        byForced: Boolean = false,
        delayRule: ResolvedRule? = null,
    ) {
        val queryOwner = runtimeOwner ?: return
        if (!sdpRuntimeFeatureCoordinator.isCurrent(queryOwner)) return
        val tempStateEvent = latestStateEvent
        val newEvents = if (delayRule != null) {// 延迟规则不消耗事件
            null
        } else {
            synchronized(queryEvents) {
                if (byEvent != null && queryEvents.isEmpty()) {
                    return
                }
                (if (queryEvents.size > 1) {
                    val hasDiffItem = queryEvents.any { e ->
                        queryEvents.any { e2 -> !e.sameAs(e2) }
                    }
                    if (hasDiffItem) {
                        // 存在不同的事件节点, 全部丢弃使用 root 查询
                        null
                    } else {
                        // type,appId,className 一致, 需要在 synchronized 外验证是否是同一节点
                        arrayOf(
                            queryEvents[queryEvents.size - 2],
                            queryEvents.last(),
                        )
                    }
                } else if (queryEvents.size == 1) {
                    arrayOf(queryEvents.last())
                } else {
                    null
                }).apply {
                    queryEvents.clear()
                }
            }
        }
        val activityRule = synchronized(topActivityFlow) { activityRuleFlow.value }
        activityRule.currentRules.forEach { rule ->
            if (rule.status == RuleStatus.Status3 && rule.matchDelayJob.value == null) {
                rule.matchDelayJob.value = scope.launch(actionDispatcher) {
                    delay(rule.matchDelay)
                    rule.matchDelayJob.value = null
                    startQueryJob(byDelayRule = rule)
                }
            }
        }
        if (activityRule.skipMatch) {
            // 如果当前应用没有规则/暂停匹配, 则不去调用获取事件节点避免阻塞
            return
        }
        var lastNode = if (newEvents == null || newEvents.size <= 1) {
            newEvents?.firstOrNull()?.safeSource
        } else {
            // 获取最后两个事件, 如果最后两个事件的节点不一致, 则丢弃
            // 相等则是同一个节点发出的连续事件, 常见于倒计时界面
            val lastNode = newEvents.last().safeSource
            if (lastNode == null || lastNode == newEvents[0].safeSource) {
                lastNode
            } else {
                null
            }
        }
        var lastNodeUsed = false
        if (!a11yContext.clearOldAppNodeCache()) {
            if (byEvent != null) { // 此为多数情况
                // 新事件到来时, 若缓存清理不及时会导致无法查询到节点
                a11yContext.clearNodeCache(lastNode)
            }
        }
        for (rule in activityRule.priorityRules) { // 规则数量有可能过多导致耗时过长
            if (!effective || runtimeOwner !== queryOwner) return
            if (checkOutDate(activityRule, tempStateEvent)) break
            if (delayRule != null && delayRule !== rule) continue
            if (rule.status != RuleStatus.StatusOk) continue
            if (byForced && !rule.checkForced()) continue
            lastNode?.let { n ->
                val refreshOk = (!lastNodeUsed) || (try {
                    val e = n.refresh()
                    if (e) {
                        n.setGeneratedTime()
                    }
                    e
                } catch (_: Throwable) {
                    false
                })
                lastNodeUsed = true
                if (!refreshOk) {
                    lastNode = null
                }
            }
            val nodeVal = (lastNode ?: getTimeoutActiveWindow()) ?: continue
            val rightAppId = nodeVal.packageName?.toString() ?: break
            val matchApp = rule.matchActivity(rightAppId)
            if (topActivityFlow.value.appId != rightAppId || (!matchApp && rule is AppRule)) {
                scope.launch(eventDispatcher) { fixAppId(rightAppId) }
                return
            }
            if (!matchApp) continue
            val target = a11yContext.queryRule(rule, nodeVal) ?: continue
            if (rule.checkDelay() && rule.actionDelayJob.value == null) {
                rule.actionDelayJob.value = scope.launch(actionDispatcher) {
                    delay(rule.actionDelay)
                    rule.actionDelayJob.value = null
                    startQueryJob(byDelayRule = rule)
                }
                continue
            }
            if (rule.status != RuleStatus.StatusOk) break
            if (checkOutDate(activityRule, tempStateEvent)) break
            val interceptConfig = DbSet.interceptConfigDao.get(
                rule.subsItem.id,
                rule.g.appId ?: "",
                rule.g.group.key,
            )
            if (interceptConfig?.enabled == true &&
                !InterceptUtils.isAllowed(interceptConfig.subsId, interceptConfig.groupKey)
            ) {
                if (!effective || runtimeOwner !== queryOwner) return
                val matchedAt = System.currentTimeMillis()
                val snapshot = rule.toSelectorRuleSnapshot(
                    appId = rightAppId,
                    activityId = topActivityFlow.value.activityId,
                    matchedAt = matchedAt,
                )
                val intent = android.content.Intent(app, InterceptOverlayService::class.java).apply {
                    putExtra(InterceptOverlayService.EXTRA_SUBS_ID, interceptConfig.subsId)
                    putExtra(InterceptOverlayService.EXTRA_GROUP_KEY, interceptConfig.groupKey)
                    putExtra(InterceptOverlayService.EXTRA_MESSAGE, interceptConfig.message)
                    putExtra(InterceptOverlayService.EXTRA_COOLDOWN, interceptConfig.cooldownSeconds)
                    putExtra(
                        InterceptOverlayService.EXTRA_EVENT_KEY,
                        snapshot.eventKey(),
                    )
                    putExtra(
                        InterceptOverlayService.EXTRA_EVENT_KIND,
                        SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
                    )
                    putExtra(InterceptOverlayService.EXTRA_SUBJECT_ID, rightAppId)
                    putExtra(
                        InterceptOverlayService.EXTRA_SUBJECT_LABEL,
                        snapshot.displayRuleIdentity(),
                    )
                    putExtra(InterceptOverlayService.EXTRA_RECORD_TOKEN, "${snapshot.eventKey()}:$matchedAt")
                    putExtra(InterceptOverlayService.EXTRA_MATCHED_AT, matchedAt)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_SUBS_VERSION, snapshot.subsVersion)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_APP_ID, snapshot.appId)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_ACTIVITY_ID, snapshot.activityId)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_GROUP_TYPE, snapshot.groupType)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_GROUP_KEY, snapshot.groupKey)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_RULE_INDEX, snapshot.ruleIndex)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_RULE_KEY_PRESENT, snapshot.ruleKey != null)
                    snapshot.ruleKey?.let { putExtra(InterceptOverlayService.EXTRA_SELECTOR_RULE_KEY, it) }
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_RULE_NAME, snapshot.ruleName)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_GROUP_NAME, snapshot.groupName)
                    putExtra(InterceptOverlayService.EXTRA_SELECTOR_SUBS_NAME, snapshot.subscriptionName)
                }
                val launchResult = selfControlOverlayLauncher.launch(intent)
                LogUtils.d(
                    "selector intercept overlay",
                    "package=$rightAppId",
                    "result=$launchResult",
                )
                if (launchResult != OverlayLaunchResult.Accepted) return
                return
            }
            if (!effective || runtimeOwner !== queryOwner) return
            val actionResult = rule.performAction(target)
            if (actionResult.result && effective && runtimeOwner === queryOwner) {
                val topActivity = topActivityFlow.value
                rule.trigger()
                scope.launch(actionDispatcher) {
                    delay(300)
                    startQueryJob()
                }
                if (actionResult.action != ActionPerformer.None.action) {
                    showActionToast(rule)
                }
                addActionLog(rule, topActivity, target, actionResult)
            }
        }
    }

    private fun checkOutDate(
        activityRule: ActivityRule,
        stateEvent: A11yEvent?
    ): Boolean {
        if (stateEvent !== latestStateEvent) return true
        synchronized(topActivityFlow) {
            if (activityRule !== activityRuleFlow.value) return true
        }
        return false
    }

    companion object {
        val service: A11yCommonImpl?
            get() = uiAutomationFlow.value?.takeIf {
                it.mode.value == latestServiceMode.value
            } ?: A11yService.instance
        val instance: A11yRuleEngine? get() = service?.ruleEngine

        fun compatWindows(): List<AccessibilityWindowInfo> {
            return try {
                service?.windowInfos
            } catch (_: Throwable) {
                null
            } ?: emptyList()
        }

        fun onScreenForcedActive() {
            instance?.onScreenForcedActive()
        }

        fun performActionBack(): Boolean {
            val r1 = shizukuContextFlow.value.inputManager?.key(KeyEvent.KEYCODE_BACK)
            if (r1 == true) return true
            return A11yService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) == true
        }

        fun onInterceptOverlayMountFailed() {
            sdpRuntimeFeatureCoordinator.invalidateCurrentApp("selector-overlay-mount-failed")
        }

        fun performActionHome(): Boolean {
            val result = SystemActionController(
                inputHome = { shizukuContextFlow.value.inputManager?.key(KeyEvent.KEYCODE_HOME) },
                accessibilityHome = {
                    A11yService.instance?.performGlobalAction(
                        AccessibilityService.GLOBAL_ACTION_HOME
                    ) == true
                },
            ).performHome()
            LogUtils.d("self-control HOME action", "success=$result")
            return result
        }

        suspend fun screenshot(): Bitmap? = service?.screenshot()

        suspend fun execAction(gkdAction: GkdAction): ActionResult {
            val selector = Selector.parseOrNull(gkdAction.selector) ?: throw RpcError("非法选择器")
            runCatching { selector.checkType(typeInfo) }.exceptionOrNull()?.let {
                throw RpcError("选择器类型错误:${it.message}")
            }
            val s = instance ?: throw RpcError("服务未连接")
            val a = s.safeActiveWindow ?: throw RpcError("界面没有节点信息")
            val targetNode = A11yContext(s, interruptable = false).querySelfOrSelector(
                a, selector, MatchOption(fastQuery = gkdAction.fastQuery)
            ) ?: throw RpcError("没有查询到节点")
            return withContext(Dispatchers.IO) {
                ActionPerformer
                    .getAction(gkdAction.action ?: ActionPerformer.None.action)
                    .perform(targetNode, gkdAction)
            }
        }

    }
}
