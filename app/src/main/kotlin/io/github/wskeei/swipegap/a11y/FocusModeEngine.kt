package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.R
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    private fun isInFocusMode(): Boolean {
        val session = cachedSession
        if (session?.isValidNow() == true) return true
        return cachedRules.any { it.isActiveNow() }
    }

    private fun isWhitelisted(packageName: String): Boolean {
        return currentWhitelistFlow.value.contains(packageName)
    }

    private const val TAG = "FocusModeEngine"

    private var cachedRules: List<FocusRule> = emptyList()
    private var cachedSession: FocusSession? = null

    private val cooldownMap = ConcurrentHashMap<String, Long>()
    private const val COOLDOWN_MS = 2000L

    val enabledFlow = MutableStateFlow(true)

    val activeSessionFlow = DbSet.focusSessionDao.getSession()
        .stateIn(appScope, SharingStarted.Eagerly, null)

    val allRulesFlow = DbSet.focusRuleDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    val enabledRulesFlow = DbSet.focusRuleDao.queryEnabled()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    val isActiveFlow = combine(activeSessionFlow, enabledRulesFlow) { session, rules ->
        if (session?.isValidNow() == true) return@combine true
        rules.any { it.isActiveNow() }
    }.stateIn(appScope, SharingStarted.Eagerly, false)

    val currentWhitelistFlow = combine(activeSessionFlow, enabledRulesFlow) { session, rules ->
        getEffectiveWhitelist(session, rules)
    }.stateIn(appScope, SharingStarted.Eagerly, emptyList())

    val currentMessageFlow = combine(activeSessionFlow, enabledRulesFlow) { session, rules ->
        getEffectiveMessage(session, rules)
    }.stateIn(appScope, SharingStarted.Eagerly, app.getString(R.string.i18n_overlay_stay_focused))

    init {
        appScope.launch(Dispatchers.IO) {
            combine(
                DbSet.focusRuleDao.queryEnabled(),
                DbSet.focusSessionDao.getSession()
            ) { rules, session ->
                rules to session
            }.collect { (rules, session) ->
                cachedRules = rules
                cachedSession = session
                if (META.debuggable) {
                    Log.d(TAG, "Rules updated: ${rules.size}, activeSession: ${session?.isActive == true}")
                }
            }
        }

        appScope.launch(Dispatchers.IO) {
            while (true) {
                delay(30_000L)

                val session = cachedSession
                if (session != null && session.isActive && !session.isValidNow()) {
                    DbSet.focusSessionDao.deactivate()
                    LogUtils.d("Focus session expired, deactivated")

                    closeFocusOverlay()

                    focusEndNotif.notifySelf()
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

    private fun getEffectiveWhitelist(session: FocusSession?, rules: List<FocusRule>): List<String> {
        if (session?.isValidNow() == true) {
            return session.getWhitelistPackages()
        }
        val activeRule = rules.firstOrNull { it.isActiveNow() }
        return activeRule?.getWhitelistPackages() ?: emptyList()
    }

    private fun getEffectiveMessage(session: FocusSession?, rules: List<FocusRule>): String {
        if (session?.isValidNow() == true) {
            return session.interceptMessage
        }
        val activeRule = rules.firstOrNull { it.isActiveNow() }
        return activeRule?.interceptMessage ?: app.getString(R.string.i18n_overlay_stay_focused)
    }

    fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ) {
        if (!enabledFlow.value) return
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        if (!isInFocusMode()) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "focus", packageName, "outside_schedule")
            if (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
                closeFocusOverlay()
            }
            return
        }

        val now = System.currentTimeMillis()
        val lastTriggerTime = cooldownMap[packageName] ?: 0L
        if (now - lastTriggerTime < COOLDOWN_MS) {
            return
        }

        if (isWhitelisted(packageName)) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "focus", packageName, "whitelisted")
            if (META.debuggable) {
                Log.d(TAG, "Whitelisted app, allowing")
            }
            return
        }

        LogUtils.d("Focus mode blocking")
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        val result = showFocusOverlay(packageName, owner = owner)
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
        overrideWhitelist: List<String>? = null,
        overrideMessage: String? = null,
        overrideEndTime: Long? = null,
        overrideIsLocked: Boolean? = null,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ): OverlayLaunchResult {
        return try {
            val message = overrideMessage ?: currentMessageFlow.value
            val whitelist = overrideWhitelist ?: currentWhitelistFlow.value
            val session = cachedSession
            val activeRule = cachedRules.firstOrNull { it.isActiveNow() }
            val isLocked = overrideIsLocked ?: (session?.isCurrentlyLocked == true || activeRule?.isCurrentlyLocked == true)
            val endTime = overrideEndTime ?: session?.endTime ?: 0L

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
            overrideWhitelist = whitelistApps,
            overrideMessage = interceptMessage,
            overrideEndTime = endTime,
            overrideIsLocked = isLocked
        )
    }

    suspend fun stopManualSession() {
        val session = cachedSession
        if (session?.isManual == true && !session.isCurrentlyLocked) {
            DbSet.focusSessionDao.deactivate()
            LogUtils.d("Manual focus session stopped")
        }
    }

    suspend fun removeFromWhitelist(packageName: String) {
        val session = cachedSession ?: return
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
