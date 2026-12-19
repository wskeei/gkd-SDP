package io.github.wskeei.swipegap.permission

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.app.AppOpsManagerHidden
import android.content.pm.PackageManager
import android.provider.Settings
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hjq.permissions.permission.base.IPermission
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.MainViewModel
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.shizuku.SafeAppOpsService
import io.github.wskeei.swipegap.shizuku.SafePackageManager
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.ui.AppOpsAllowRoute
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateAllAppInfo
import io.github.wskeei.swipegap.util.updateAppMutex
import rikka.shizuku.Shizuku

class PermissionState(
    private val nameText: () -> String,
    val check: () -> Boolean,
    val request: (suspend (context: MainActivity) -> PermissionResult)? = null,
    /**
     * show it when user doNotAskAgain
     */
    val reason: AuthReason? = null,
) {
    val name get() = nameText()
    val stateFlow = MutableStateFlow(false)
    val value get() = stateFlow.value

    fun updateAndGet(): Boolean {
        return stateFlow.updateAndGet { check() }
    }

    fun updateChanged(): Boolean {
        return value != updateAndGet()
    }

    fun checkOrToast(): Boolean = if (!updateAndGet()) {
        val r = updateAndGet()
        if (!r) {
            reason?.text?.let { toast(it()) }
        }
        r
    } else {
        true
    }
}

private suspend fun asyncRequestPermission(
    context: Activity,
    permission: IPermission,
): PermissionResult {
    if (XXPermissions.isGrantedPermission(context, permission)) {
        return PermissionResult.Granted
    }
    val deferred = CompletableDeferred<PermissionResult>()
    XXPermissions.with(context)
        .unchecked()
        .permission(permission)
        .request { grantedList, _ ->
            if (grantedList.contains(permission)) {
                PermissionResult.Granted
            } else {
                PermissionResult.Denied(
                    XXPermissions.isDoNotAskAgainPermissions(
                        context,
                        arrayOf(permission)
                    )
                )
            }.let { deferred.complete(it) }
        }
    return deferred.await()
}

private fun checkAllowedOp(op: String): Boolean = app.appOpsManager.checkOpNoThrow(
    op,
    android.os.Process.myUid(),
    app.packageName
).let {
    it != AppOpsManager.MODE_IGNORED && it != AppOpsManager.MODE_ERRORED
}

// https://github.com/gkd-kit/gkd/issues/954
// https://github.com/gkd-kit/gkd/issues/887
val foregroundServiceSpecialUseState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_special_use_foreground_service) },
        check = {
            if (AndroidTarget.UPSIDE_DOWN_CAKE) {
                checkAllowedOp(AppOpsManagerHidden.OPSTR_FOREGROUND_SERVICE_SPECIAL_USE)
            } else {
                true
            }
        },
        reason = AuthReason(
            text = { localizedCoreText(R.string.i18n_core_access_to_special_use_foreground_services_is_restricted_remove) },
            confirm = {
                MainViewModel.instance.navigatePage(AppOpsAllowRoute)
            },
        ),
    )
}

// https://github.com/orgs/gkd-kit/discussions/1234
val accessA11yState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_accessibility_access) },
        check = {
            if (AndroidTarget.Q) {
                checkAllowedOp(AppOpsManagerHidden.OPSTR_ACCESS_ACCESSIBILITY)
            } else {
                true
            }
        },
    )
}

val createA11yOverlayState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_create_accessibility_overlays) },
        check = {
            if (SafeAppOpsService.supportCreateA11yOverlay) {
                checkAllowedOp(AppOpsManagerHidden.OPSTR_CREATE_ACCESSIBILITY_OVERLAY)
            } else {
                true
            }
        },
    )
}

const val Manifest_permission_GET_APP_OPS_STATS = "android.permission.GET_APP_OPS_STATS"

val getAppOpsStatsState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_read_app_permission_status) },
        check = {
            app.checkGrantedPermission(Manifest_permission_GET_APP_OPS_STATS)
        },
    )
}

private var canRestrictsRead = true
val accessRestrictedSettingsState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_access_restricted_settings) },
        check = {
            if (canRestrictsRead && AndroidTarget.UPSIDE_DOWN_CAKE && getAppOpsStatsState.updateAndGet()) {
                try {
                    // https://cs.android.com/android/platform/superproject/+/android-14.0.0_r55:frameworks/base/services/core/java/com/android/server/appop/AppOpsService.java;l=4237
                    checkAllowedOp(AppOpsManagerHidden.OPSTR_ACCESS_RESTRICTED_SETTINGS)
                } catch (_: SecurityException) {
                    // https://cs.android.com/android/platform/superproject/+/android-14.0.0_r54:frameworks/base/services/core/java/com/android/server/appop/AppOpsService.java;l=4227
                    canRestrictsRead = false
                    true
                }
            } else {
                true
            }
        },
    )
}

val appOpsRestrictStateList by lazy {
    arrayOf(
        accessA11yState,
        createA11yOverlayState,
        accessRestrictedSettingsState,
        foregroundServiceSpecialUseState,
    )
}

val appOpsRestrictedFlow by lazy {
    combine(
        *appOpsRestrictStateList.map { it.stateFlow }.toTypedArray(),
    ) { list ->
        list.any { !it }
    }.stateIn(appScope, SharingStarted.Eagerly, false)
}

// Same OS notification-settings destination on pre-33 devices and devices with runtime permission.
fun openNotificationPermissionSettings(context: android.content.Context) {
    XXPermissions.startPermissionActivity(context, PermissionLists.getNotificationServicePermission())
}

val notificationState by lazy {
    val permission = PermissionLists.getNotificationServicePermission()
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_notifications) },
        check = {
            XXPermissions.isGrantedPermission(app, permission)
        },
        request = { asyncRequestPermission(it, permission) },
        reason = AuthReason(
            text = { localizedCoreText(R.string.i18n_core_this_action_requires_permission_to_send_notifications_grant_it) },
            confirm = ::openNotificationPermissionSettings,
        ),
    )
}

val canQueryPkgState by lazy {
    val permission = PermissionLists.getGetInstalledAppsPermission()
    val supported by lazy { permission.isSupportRequestPermission(app) }
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_installed_apps) },
        check = {
            if (supported) {
                // 此框架内部有两个 printStackTrace 导致每次检测都会打印日志污染控制台
                XXPermissions.isGrantedPermission(app, permission)
            } else {
                true
            }
        },
        request = {
            asyncRequestPermission(it, permission)
        },
        reason = AuthReason(
            text = { localizedCoreText(R.string.i18n_core_this_action_requires_access_to_the_list_of_installed_apps_grant) },
            confirm = {
                XXPermissions.startPermissionActivity(app, permission)
            }
        ),
    )
}

val canDrawOverlaysState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_display_over_other_apps) },
        check = {
            // https://developer.android.com/security/fraud-prevention/activities?hl=zh-cn#hide_overlay_windows
            Settings.canDrawOverlays(app)
        },
        reason = AuthReason(
            text = {
                localizedCoreText(R.string.i18n_core_this_action_requires_permission_to_display_over_other_apps_gran)
            },
            confirm = {
                XXPermissions.startPermissionActivity(
                    app,
                    PermissionLists.getSystemAlertWindowPermission()
                )
            }
        ),
    )
}

val canWriteExternalStorage by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_write_to_external_storage) },
        check = {
            if (AndroidTarget.Q) {
                true
            } else {
                app.checkGrantedPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        },
        request = {
            if (AndroidTarget.Q) {
                PermissionResult.Granted
            } else {
                asyncRequestPermission(it, PermissionLists.getWriteExternalStoragePermission())
            }
        },
        reason = AuthReason(
            text = { localizedCoreText(R.string.i18n_core_this_action_requires_write_access_to_external_storage_grant_it) },
            confirm = {
                XXPermissions.startPermissionActivity(
                    app,
                    PermissionLists.getWriteExternalStoragePermission()
                )
            }
        ),
    )
}

val ignoreBatteryOptimizationsState by lazy {
    val permission = PermissionLists.getRequestIgnoreBatteryOptimizationsPermission()
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_ignore_battery_optimizations) },
        check = {
            app.powerManager.isIgnoringBatteryOptimizations(app.packageName)
        },
        request = {
            asyncRequestPermission(it, permission)
        },
        reason = AuthReason(
            text = { localizedCoreText(R.string.i18n_core_this_action_requires_an_exemption_from_battery_optimizations_gr) },
            confirm = {
                XXPermissions.startPermissionActivity(
                    app,
                    permission
                )
            }
        ),
    )
}

val writeSecureSettingsState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_write_secure_settings) },
        check = { app.checkGrantedPermission(Manifest.permission.WRITE_SECURE_SETTINGS) },
    )
}

private fun shizukuCheckGranted(): Boolean {
    if (Shizuku.getBinder()?.isBinderAlive != true) return false
    val granted = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }
    if (!granted) return false
    val u = shizukuContextFlow.value.packageManager ?: SafePackageManager.newBinder()
    return u?.isSafeMode != null
}

val shizukuGrantedState by lazy {
    PermissionState(
        nameText = { localizedCoreText(R.string.i18n_core_shizuku_access) },
        check = { shizukuCheckGranted() },
    )
}

val allPermissionStates by lazy {
    listOf(
        notificationState,
        foregroundServiceSpecialUseState,
        accessA11yState,
        createA11yOverlayState,
        getAppOpsStatsState,
        accessRestrictedSettingsState,
        canDrawOverlaysState,
        canWriteExternalStorage,
        ignoreBatteryOptimizationsState,
        writeSecureSettingsState,
        canQueryPkgState,
        shizukuGrantedState,
    )
}

fun updatePermissionState() {
    allPermissionStates.forEach {
        if (it === canQueryPkgState && !updateAppMutex.mutex.isLocked) {
            if (canQueryPkgState.updateChanged()) {
                updateAllAppInfo()
            }
        } else {
            it.updateAndGet()
        }
    }
}