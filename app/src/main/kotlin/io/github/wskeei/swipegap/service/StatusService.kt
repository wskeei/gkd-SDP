package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.R
import android.app.Service
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.activityVisibleCountFlow
import io.github.wskeei.swipegap.a11y.useA11yServiceEnabledFlow
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.notif.abNotif
import io.github.wskeei.swipegap.permission.appOpsRestrictedFlow
import io.github.wskeei.swipegap.permission.foregroundServiceSpecialUseState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.permission.requiredPermission
import io.github.wskeei.swipegap.permission.shizukuGrantedState
import io.github.wskeei.swipegap.permission.writeSecureSettingsState
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.store.actionCountFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.DefaultSimpleLifeImpl
import io.github.wskeei.swipegap.util.OnSimpleLife
import io.github.wskeei.swipegap.util.RuleSummary
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.getSubsStatus
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.startForegroundServiceByClass
import io.github.wskeei.swipegap.util.stopServiceByClass
import io.github.wskeei.swipegap.util.toast

class StatusService : Service(), OnSimpleLife by DefaultSimpleLifeImpl() {
    private var accessibilityGuardCoordinator: AccessibilityGuardCoordinator? = null

    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        onCreated()
    }

    override fun onDestroy() {
        onDestroyed()
        super.onDestroy()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    val shizukuWarnFlow = combine(
        shizukuGrantedState.stateFlow,
        storeFlow.map { it.enableShizuku },
    ) { a, b ->
        !a && b
    }.stateIn(scope, SharingStarted.Eagerly, false)

    val a11yServiceEnabledFlow = useA11yServiceEnabledFlow()

    private val guardCurrentAppBlockedFlow = combine(
        a11yPartDisabledFlow,
        storeFlow.map { it.enableBlockA11yAppList },
    ) { appBlocked, blockListEnabled ->
        appBlocked && blockListEnabled
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        storeFlow.value.enableBlockA11yAppList && a11yPartDisabledFlow.value,
    )

    fun statusTriple(): Triple<String, String, String?> {
        val abRunning = A11yService.isRunning.value
        val automationRunning = uiAutomationFlow.value != null
        val store = storeFlow.value
        val ruleSummary = ruleSummaryFlow.value
        val count = actionCountFlow.value
        val shizukuWarn = shizukuWarnFlow.value
        val title = if (store.useCustomNotifText) {
            store.customNotifTitle.replaceTemplate(ruleSummary, count)
        } else {
            META.appName
        }
        return if (appOpsRestrictedFlow.value) {
            Triple(title, app.getString(R.string.i18n_overlay_permission_restricted_allow_restricted_settings_to_continu), "swipegap://page/3")
        } else if (shizukuWarn) {
            Triple(title, app.getString(R.string.i18n_overlay_shizuku_is_disconnected_authorize_it_or_turn_off_the_optim), "swipegap://page/1")
        } else if (!automationRunning && !abRunning) {
            if (currentAppUseA11y) {
                val text = if (a11yServiceEnabledFlow.value) {
                    app.getString(R.string.i18n_overlay_accessibility_service_error)
                } else if (writeSecureSettingsState.updateAndGet()) {
                    if (store.enableAutomator && store.enableBlockA11yAppList && a11yPartDisabledFlow.value) {
                        val name =
                            appInfoMapFlow.value[topAppIdFlow.value]?.name ?: topAppIdFlow.value
                        app.getString(R.string.i18n_overlay_partially_disabled, name)
                    } else {
                        app.getString(R.string.i18n_overlay_accessibility_turned_off)
                    }
                } else {
                    app.getString(R.string.i18n_overlay_accessibility_permission_required)
                }
                Triple(title, text, abNotif.uri)
            } else {
                val text =
                    if (store.enableAutomator && store.enableBlockA11yAppList && a11yPartDisabledFlow.value) {
                        val name =
                            appInfoMapFlow.value[topAppIdFlow.value]?.name ?: topAppIdFlow.value
                        app.getString(R.string.i18n_overlay_partially_disabled, name)
                    } else {
                        app.getString(R.string.i18n_overlay_automation_is_off)
                    }
                Triple(title, text, abNotif.uri)
            }
        } else if (!store.enableMatch) {
            Triple(title, app.getString(R.string.i18n_overlay_rule_matching_paused), "swipegap://page?tab=1")
        } else if (store.useCustomNotifText) {
            Triple(
                title,
                store.customNotifText.replaceTemplate(ruleSummary, count),
                abNotif.uri
            )
        } else {
            Triple(title, getSubsStatus(ruleSummary, count), abNotif.uri)
        }
    }

    init {
        useAliveFlow(isRunning)
        useAliveToast(
            name = app.getString(R.string.i18n_overlay_ongoing_notification),
            delayMillis = if (app.justStarted) 1000 else 0,
        )
        onCreated {
            abNotif.notifyService()
            accessibilityGuardCoordinator = AccessibilityGuardCoordinator(
                context = this@StatusService,
                scope = scope,
                a11yServiceEnabledFlow = a11yServiceEnabledFlow,
                currentAppBlockedFlow = guardCurrentAppBlockedFlow,
                activityVisibleCountFlow = activityVisibleCountFlow,
            ).also { coordinator ->
                coordinator.start()
            }
            scope.launch {
                combine(
                    A11yService.isRunning,
                    uiAutomationFlow,
                    storeFlow,
                    ruleSummaryFlow,
                    shizukuWarnFlow,
                    a11yServiceEnabledFlow,
                    writeSecureSettingsState.stateFlow,
                    appOpsRestrictedFlow,
                    topAppIdFlow,
                    actionCountFlow.debounce(1000L),
                ) {
                    statusTriple()
                }
                    .stateIn(
                        scope,
                        SharingStarted.Eagerly,
                        Triple(abNotif.title, abNotif.text, abNotif.uri)
                    )
                    .collect {
                        abNotif.copy(
                            title = it.first,
                            text = it.second,
                            uri = it.third,
                        ).notifyService()
                    }
            }
        }
        onDestroyed {
            accessibilityGuardCoordinator?.close()
            accessibilityGuardCoordinator = null
        }
    }

    companion object {
        val isRunning = MutableStateFlow(false)
        val needRestart
            get() = (storeFlow.value.enableStatusService || storeFlow.value.accessibilityGuardEnabled)
                    && !isRunning.value
                    && notificationState.updateAndGet()
                    && foregroundServiceSpecialUseState.updateAndGet()

        fun start() = startForegroundServiceByClass(StatusService::class)
        fun stop() {
            if (storeFlow.value.accessibilityGuardEnabled) {
                toast(app.getString(R.string.i18n_overlay_turn_off_accessibility_protection_first))
                return
            }
            stopServiceByClass(StatusService::class)
        }
        suspend fun requestStart(context: MainActivity): Boolean {
            requiredPermission(context, foregroundServiceSpecialUseState)
            requiredPermission(context, notificationState)
            if (!notificationState.updateAndGet() ||
                !foregroundServiceSpecialUseState.updateAndGet()
            ) {
                return false
            }
            if (!isRunning.value) {
                if (!start()) return false
                val started = withTimeoutOrNull(2_000L) {
                    isRunning.filter { it }.first()
                    true
                } ?: false
                if (!started) {
                    stopServiceByClass(StatusService::class)
                    return false
                }
            }
            storeFlow.update { it.copy(enableStatusService = true) }
            return true
        }

        private var lastAutoStart = 0L
        fun autoStart(forceForRuntime: Boolean = false) {
            if (System.currentTimeMillis() - lastAutoStart < 1000) return
            // 重启自动打开通知栏状态服务
            // 需要已有服务或前台才能自主启动，否则报错 startForegroundService() not allowed due to mAllowStartForeground false
            val canStart = notificationState.updateAndGet() && foregroundServiceSpecialUseState.updateAndGet()
            if (canStart && (forceForRuntime || needRestart)) {
                start()
                lastAutoStart = System.currentTimeMillis()
            }
        }
    }
}

private fun String.replaceTemplate(ruleSummary: RuleSummary, count: Long): String {
    return replace($$"${i}", ruleSummary.globalGroups.size.toString())
        .replace($$"${k}", ruleSummary.appSize.toString())
        .replace($$"${u}", ruleSummary.appGroupSize.toString())
        .replace($$"${n}", count.toString())
}
