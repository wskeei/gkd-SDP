package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.R
import android.content.Intent
import android.util.Log
import android.os.SystemClock
import java.time.LocalDateTime
import io.github.wskeei.swipegap.util.mapState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.service.FocusOverlayService
import io.github.wskeei.swipegap.notif.focusEndNotif
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.json
import java.util.concurrent.ConcurrentHashMap

object FocusModeEngine {
    private const val TAG = "FocusModeEngine"

    private val cooldownMap = ConcurrentHashMap<String, Long>()
    private const val COOLDOWN_MS = 2000L

    val enabledFlow = MutableStateFlow(true)

    val activeSessionFlow = DbSet.focusSessionDao.getSession()
        .stateIn(appScope, SharingStarted.Eagerly, null)

    val allRulesFlow = DbSet.focusRuleDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    val enabledRulesFlow = DbSet.focusRuleDao.queryEnabled()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    private fun currentFocus() = effectiveFocus(
        activeSessionFlow.value, enabledRulesFlow.value, LocalDateTime.now(), System.currentTimeMillis(),
    )

    fun blocks(packageName: String): Boolean {
        if (!enabledFlow.value) return false
        val focus = currentFocus()
        return focus.active && packageName !in focus.whitelist
    }

    private val focusFlow = combine(activeSessionFlow, enabledRulesFlow, scheduleClock) { session, rules, _ ->
        effectiveFocus(session, rules, LocalDateTime.now(), System.currentTimeMillis())
    }.stateIn(appScope, SharingStarted.Eagerly, EffectiveFocus())

    val isActiveFlow = focusFlow.mapState(appScope) { it.active }
    val currentWhitelistFlow = focusFlow.mapState(appScope) { it.whitelist }

    init {
        appScope.launch(Dispatchers.Default) {
            var previous = EffectiveFocus()
            focusFlow.collect { focus ->
                if (previous == focus) return@collect
                val wasActive = previous.active
                previous = focus
                if (wasActive) {
                    closeFocusOverlay()
                    cooldownMap.clear()
                }
                sdpRuntimeFeatureCoordinator.reconcileSchedule { true }
            }
        }

        appScope.launch(Dispatchers.IO) {
            activeSessionFlow.collectLatest { session ->
                if (session?.isActive != true) return@collectLatest
                scheduleClock.awaitDeadline(session.endTime)
                // A newer session may have replaced this row while the timer was asleep.
                // The update itself emits a new session and cancels collectLatest.
                withContext(NonCancellable) {
                    val expired = DbSet.focusSessionDao.deactivateExpired(
                        session.startTime, session.endTime, System.currentTimeMillis(),
                    )
                    if (expired > 0) focusEndNotif.notifySelf()
                }
            }
        }
    }

    private fun closeFocusOverlay() {
        try {
            val intent = Intent(app, FocusOverlayService::class.java)
            selfControlOverlayLauncher.stop(intent)
            LogUtils.d("Focus overlay service stopped")
        } catch (e: Exception) {
            LogUtils.d("Failed to stop focus overlay", e::class.java.simpleName)
        }
    }

    fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ) {
        if (!enabledFlow.value) return
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        val focus = currentFocus()
        if (!focus.active) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "focus", packageName, "outside_schedule")
            if (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
                closeFocusOverlay()
            }
            return
        }

        val now = SystemClock.elapsedRealtime()
        val lastTriggerTime = cooldownMap[packageName]
        if (lastTriggerTime != null && now - lastTriggerTime < COOLDOWN_MS) {
            return
        }

        if (packageName in focus.whitelist) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "focus", packageName, "whitelisted")
            if (META.debuggable) {
                Log.d(TAG, "Whitelisted app, allowing")
            }
            return
        }

        LogUtils.d("Focus mode blocking")
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        val result = showFocusOverlay(packageName, focus, owner = owner)
        sdpRuntimeFeatureCoordinator.recordDecision(
            owner,
            "focus",
            packageName,
            "overlay_${result::class.simpleName ?: "unknown"}",
        )
        if (result == OverlayLaunchResult.Accepted &&
            (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner))
        ) {
            cooldownMap[packageName] = now
        }
    }

    private fun showFocusOverlay(
        packageName: String,
        focus: EffectiveFocus,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ): OverlayLaunchResult {
        return try {
            val message = focus.message ?: app.getString(R.string.i18n_overlay_stay_focused)
            val whitelist = focus.whitelist
            val scheduled = focus.rule ?: enabledRulesFlow.value.firstOrNull { it.isActiveNow() }
            val isLocked = focus.session?.isCurrentlyLocked == true || scheduled?.isCurrentlyLocked == true
            val endTime = focus.session?.endTime ?: 0L

            val resolvedAppLabel = appInfoMapFlow.value[packageName]?.name
                ?.takeIf { it.isNotBlank() } ?: packageName
            val intent = Intent(app, FocusOverlayService::class.java).apply {
                putExtra("message", message)
                putExtra("whitelist", json.encodeToString(whitelist))
                putExtra("blockedApp", packageName)
                putExtra("isLocked", isLocked)
                putExtra("endTime", endTime)
                putExtra(
                    FocusOverlayService.EXTRA_EVENT_KEY,
                    SelfControlElapsedPolicy.focusInterceptEventKey(packageName),
                )
                putExtra(
                    FocusOverlayService.EXTRA_EVENT_KIND,
                    SelfControlAttempt.KIND_FOCUS_INTERCEPT,
                )
                putExtra(FocusOverlayService.EXTRA_SUBJECT_ID, packageName)
                putExtra(FocusOverlayService.EXTRA_SUBJECT_LABEL, resolvedAppLabel)
            }
            if (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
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
        } catch (e: Exception) {
            LogUtils.d("focus overlay start rejected", e::class.java.simpleName)
            OverlayLaunchResult.Rejected(OverlayFailureCategory.UNKNOWN)
        }
    }

    suspend fun startManualSession(
        durationMinutes: Int,
        whitelistApps: List<String>,
        interceptMessage: String = app.getString(R.string.i18n_overlay_stay_focused),
        isLocked: Boolean = false,
        lockDurationMinutes: Int = 0
    ) {
        val now = System.currentTimeMillis()
        val endTime = now + durationMinutes * 60 * 1000L
        val lockEndTime = if (isLocked) now + lockDurationMinutes * 60 * 1000L else 0L

        val session = FocusSession(
            id = 1,
            isActive = true,
            ruleId = null,
            startTime = now,
            endTime = endTime,
            whitelistApps = json.encodeToString(whitelistApps),
            interceptMessage = interceptMessage,
            isManual = true,
            isLocked = isLocked,
            lockEndTime = lockEndTime
        )

        DbSet.focusSessionDao.insert(session)
        LogUtils.d("Manual focus session started: ${durationMinutes}min, whitelist: ${whitelistApps.size} apps")

        // Room may not have emitted the new session yet. Use the values just persisted.
        showFocusOverlay(
            packageName = "manual_start",
            focus = EffectiveFocus(session = session),
        )
    }

    suspend fun stopManualSession() {
        val session = activeSessionFlow.value
        if (session?.isManual == true && !session.isCurrentlyLocked) {
            DbSet.focusSessionDao.deactivate()
            LogUtils.d("Manual focus session stopped")
        }
    }

    suspend fun removeFromWhitelist(packageName: String) {
        val session = activeSessionFlow.value ?: return
        if (!session.isActive) return

        val currentWhitelist = session.getWhitelistPackages().toMutableList()
        if (currentWhitelist.remove(packageName)) {
            val newWhitelistJson = json.encodeToString(currentWhitelist)
            DbSet.focusSessionDao.updateWhitelist(newWhitelistJson)
            LogUtils.d("Removed app from focus whitelist")
        }
    }

    fun clearCooldown() {
        cooldownMap.clear()
        sdpRuntimeFeatureCoordinator.invalidateCurrentApp("focus-overlay-mount-failed")
    }
}
