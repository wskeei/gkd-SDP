package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.R
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.service.AppBlockerOverlayService
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import java.time.LocalDateTime

object AppBlockerEngine {
    private const val TAG = "AppBlockerEngine"

    // 缓存的规则和应用组
    @Volatile
    private var cachedSnapshot = AppBlockerDecisionPolicy.Snapshot()
    private val cachedRules: List<BlockTimeRule> get() = cachedSnapshot.rules
    private val cachedGroups: List<AppGroup> get() = cachedSnapshot.groups

    private val cooldown = AppBlockerCooldown(SystemClock::elapsedRealtime)

    // 是否启用应用拦截引擎
    val enabledFlow = MutableStateFlow(true)

    // 全局锁定状态
    val globalLockFlow = DbSet.appBlockerLockDao.getLock()
        .stateIn(appScope, SharingStarted.Eagerly, null)

    // 所有应用组
    val allGroupsFlow = DbSet.appGroupDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    // 启用的应用组
    val enabledGroupsFlow = DbSet.appGroupDao.queryEnabled()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    // 所有规则
    val allRulesFlow = DbSet.blockTimeRuleDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    // 启用的规则
    val enabledRulesFlow = DbSet.blockTimeRuleDao.queryEnabled()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    init {
        appScope.launch(Dispatchers.Default) {
            scheduleClock.collectScheduleChanges { before, now ->
                if (enabledFlow.value) {
                    sdpRuntimeFeatureCoordinator.reconcileSchedule { pkg ->
                        cachedSnapshot.blockingChanged(pkg, before, now)
                    }
                }
            }
        }
        // 监听规则和应用组变化
        appScope.launch(Dispatchers.IO) {
            combine(
                DbSet.blockTimeRuleDao.queryAll(),
                DbSet.appGroupDao.queryAll()
            ) { rules, groups ->
                rules to groups
            }.collect { (rules, groups) ->
                cachedSnapshot = AppBlockerDecisionPolicy.Snapshot(
                    rules = rules.toList(),
                    groups = groups.toList(),
                )
                if (META.debuggable) {
                    Log.d(TAG, "Rules updated: ${rules.size}, Groups: ${groups.size}")
                }
                sdpRuntimeFeatureCoordinator.reconcileCurrentApp("app-blocker-rules-updated")
            }
        }
    }

    /**
     * 判断应用是否应该被拦截
     * @return Pair<是否拦截, 拦截消息>
     */
    fun shouldBlock(packageName: String): Pair<Boolean, String?> {
        return when (val decision = evaluate(packageName)) {
            is AppBlockerDecision.Block -> true to decision.message
            else -> false to null
        }
    }

    fun evaluate(packageName: String, now: LocalDateTime = LocalDateTime.now()): AppBlockerDecision =
        AppBlockerDecisionPolicy.decide(
            packageName = packageName,
            snapshot = cachedSnapshot,
            now = now,
            enabled = enabledFlow.value,
        )

    /**
     * 处理应用切换事件
     */
    fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ) {
        LogUtils.d("$TAG: onAppChanged called for $packageName, enabled=${enabledFlow.value}")

        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        // 即使新应用由专注模式接管或引擎暂时关闭，也已离开上一次访问。
        val visit = cooldown.onForeground(packageName)
        if (!enabledFlow.value) {
            LogUtils.d("$TAG: App blocker disabled, skipping")
            return
        }
        if (FocusModeEngine.blocks(packageName)) {
            return
        }

        if (visit == null) {
            LogUtils.d("$TAG: Cooldown active for $packageName")
            return
        }

        // 判断是否应该拦截
        val decision = evaluate(packageName)
        val shouldBlock = decision is AppBlockerDecision.Block
        val blockDecision = decision as? AppBlockerDecision.Block
        val message = blockDecision?.message
        val blockingRule = blockDecision?.ruleSnapshot
        sdpRuntimeFeatureCoordinator.recordDecision(
            owner = owner,
            feature = "app-blocker",
            packageName = packageName,
            decision = decision::class.simpleName ?: "unknown",
        )
        LogUtils.d("$TAG: decision=${decision::class.simpleName} for $packageName, rules=${cachedRules.size}, groups=${cachedGroups.size}")
        
        if (shouldBlock) {
            LogUtils.d("App blocker blocking: $packageName")
            if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
            val result = showBlockerOverlay(
                packageName = packageName,
                visitId = visit.id,
                message = message ?: app.getString(R.string.i18n_overlay_does_this_really_matter_right_now),
                rule = blockingRule,
                owner = owner,
            )
            sdpRuntimeFeatureCoordinator.recordDecision(
                owner,
                "app-blocker",
                packageName,
                "overlay_${result::class.simpleName ?: "unknown"}",
            )
            if (result == OverlayLaunchResult.Accepted &&
                (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner))
            ) {
                cooldown.onLaunchAccepted(visit)
            }
        }
    }

    /**
     * 显示应用拦截全屏界面
     */
    private fun showBlockerOverlay(
        packageName: String,
        visitId: Long,
        message: String,
        rule: BlockTimeRule?,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ): OverlayLaunchResult {
        val intent = android.content.Intent(app, AppBlockerOverlayService::class.java).apply {
            putExtra(AppBlockerOverlayService.EXTRA_VISIT_ID, visitId)
            putExtra(AppBlockerOverlayService.EXTRA_MESSAGE, message)
            putExtra(AppBlockerOverlayService.EXTRA_BLOCKED_APP, packageName)
            putExtra(
                AppBlockerOverlayService.EXTRA_EVENT_KEY,
                SelfControlElapsedPolicy.appBlockerEventKey(packageName),
            )
            putExtra(
                AppBlockerOverlayService.EXTRA_EVENT_KIND,
                io.github.wskeei.swipegap.data.SelfControlAttempt.KIND_APP_BLOCKER,
            )
            val resolvedAppLabel = appInfoMapFlow.value[packageName]?.name
                ?.takeIf { it.isNotBlank() } ?: packageName
            putExtra(AppBlockerOverlayService.EXTRA_SUBJECT_ID, packageName)
            putExtra(AppBlockerOverlayService.EXTRA_SUBJECT_LABEL, resolvedAppLabel)
            rule?.let {
                putExtra(AppBlockerOverlayService.EXTRA_RULE_ID, it.id)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_TARGET_TYPE, it.targetType)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_TARGET_ID, it.targetId)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_START_TIME, it.startTime)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_END_TIME, it.endTime)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_DAYS, it.daysOfWeek)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_ALLOW_MODE, it.isAllowMode)
            }
        }
        return if (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
            val result = selfControlOverlayLauncher.launch(intent)
            if (result == OverlayLaunchResult.Accepted &&
                owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)
            ) {
                OverlayLaunchResult.RuntimeUnavailable
            } else {
                result
            }
        } else {
            OverlayLaunchResult.RuntimeUnavailable
        }
    }

    fun onBlockerDismissed(blockedApp: String, visitId: Long) {
        // The overlay can hide the launcher event after Home. Wait for a new
        // foreground report instead of immediately replaying the blocked app.
        if (!cooldown.clearIfCurrent(blockedApp, visitId)) return
        sdpRuntimeFeatureCoordinator.invalidateCurrentApp("app-blocker-dismissed", blockedApp)
    }

    /**
     * 清除冷却时间缓存
     */
    fun clearCooldown() {
        cooldown.clear()
        sdpRuntimeFeatureCoordinator.invalidateCurrentApp("app-blocker-overlay-mount-failed")
    }
}
