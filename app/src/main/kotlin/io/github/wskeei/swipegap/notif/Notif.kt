package io.github.wskeei.swipegap.notif

import io.github.wskeei.swipegap.util.localizedCoreText

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.net.toUri
import kotlinx.atomicfu.atomic
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.permission.foregroundServiceSpecialUseState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.service.ActivityService
import io.github.wskeei.swipegap.service.ButtonService
import io.github.wskeei.swipegap.service.EventService
import io.github.wskeei.swipegap.service.HttpService
import io.github.wskeei.swipegap.service.ScreenshotService
import io.github.wskeei.swipegap.service.TrackService
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.AccessibilityGuardNotificationPolicy
import io.github.wskeei.swipegap.util.componentName
import kotlin.reflect.KClass

// 相同的 request code 会导致后续 PendingIntent 失效
private val pendingIntentReqId = atomic(0)

data class Notif(
    val channel: NotifChannel = NotifChannel.Default,
    val id: Int,
    val smallIcon: Int = R.drawable.ic_status,
    val title: String,
    val text: String? = null,
    val ongoing: Boolean = true,
    val autoCancel: Boolean = false,
    val priority: Int = NotificationCompat.PRIORITY_DEFAULT,
    val category: String? = null,
    val uri: String? = null,
    val whenEpochMs: Long? = null,
    val usesChronometer: Boolean = false,
    val chronometerCountDown: Boolean = false,
    val onlyAlertOnce: Boolean = false,
    val stopService: KClass<out Service>? = null,
) {
    private fun toNotification(): Notification {
        val contextIntent = PendingIntent.getActivity(
            app,
            pendingIntentReqId.incrementAndGet(),
            Intent().apply {
                component = MainActivity::class.componentName
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                data = uri?.toUri()
            },
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(app, channel.id)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contextIntent)
            .setOngoing(ongoing)
            .setAutoCancel(autoCancel)
            .setPriority(priority)
            .setOnlyAlertOnce(onlyAlertOnce)
            .apply {
                if (category != null) setCategory(category)
                if (whenEpochMs != null) {
                    setWhen(whenEpochMs)
                }
                if (usesChronometer) {
                    setUsesChronometer(true)
                    setChronometerCountDown(chronometerCountDown)
                }
            }
        if (stopService != null) {
            val deleteIntent = PendingIntent.getBroadcast(
                app,
                pendingIntentReqId.incrementAndGet(),
                StopServiceReceiver.getIntent(stopService),
                PendingIntent.FLAG_IMMUTABLE
            )
            notification
                .setDeleteIntent(deleteIntent)
                .addAction(0, localizedCoreText(R.string.i18n_core_stop), deleteIntent)
        }
        return notification.build()
    }

    fun notifySelf() {
        if (!notificationState.updateAndGet()) return
        @SuppressLint("MissingPermission")
        NotificationManagerCompat.from(app).notify(id, toNotification())
    }

    context(service: Service)
    fun notifyService() {
        if (!notificationState.updateAndGet()) return
        if (!foregroundServiceSpecialUseState.updateAndGet()) return
        ServiceCompat.startForeground(
            service,
            id,
            toNotification(),
            if (AndroidTarget.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST else -1
        )
    }
}

val abNotif: Notif get() = Notif(
        id = 100,
        title = META.appName,
        text = localizedCoreText(R.string.i18n_core_accessibility_service_is_running),
)

val screenshotNotif: Notif get() = Notif(
    id = 101,
    title = localizedCoreText(R.string.i18n_core_screen_capture_service_is_running),
    text = localizedCoreText(R.string.i18n_core_capture_the_screen_when_saving_a_snapshot),
    uri = "swipegap://page/1",
    stopService = ScreenshotService::class,
)

val buttonNotif: Notif get() = Notif(
    id = 102,
    title = localizedCoreText(R.string.i18n_core_snapshot_button_is_running),
    text = localizedCoreText(R.string.i18n_core_tap_the_button_to_capture_a_snapshot),
    uri = "swipegap://page/1",
    stopService = ButtonService::class,
)

val httpNotif: Notif get() = Notif(
    id = 103,
    title = localizedCoreText(R.string.i18n_core_http_service_is_running),
    uri = "swipegap://page/1",
    stopService = HttpService::class,
)

val exposeNotif: Notif get() = Notif(
    id = 104,
    title = localizedCoreText(R.string.i18n_core_running_an_external_task),
    text = localizedCoreText(R.string.i18n_core_closes_automatically_when_the_task_finishes),
)

val snapshotNotif: Notif get() = Notif(
    channel = NotifChannel.Snapshot,
    id = 105,
    title = localizedCoreText(R.string.i18n_core_snapshot_saved),
    ongoing = false,
    autoCancel = true,
    uri = "swipegap://page/2",
)

val recordNotif: Notif get() = Notif(
    id = 106,
    title = localizedCoreText(R.string.i18n_core_logging_service_is_running),
    uri = "swipegap://page/1",
    stopService = ActivityService::class,
)

val eventNotif: Notif get() = Notif(
    id = 107,
    title = localizedCoreText(R.string.i18n_core_event_service_is_running),
    uri = "swipegap://page/1",
    stopService = EventService::class,
)

val trackNotif: Notif get() = Notif(
    id = 108,
    title = localizedCoreText(R.string.i18n_core_activity_tracking_is_running),
    uri = "swipegap://page?tab=3",
    stopService = TrackService::class,
)

val focusEndNotif: Notif get() = Notif(
    channel = NotifChannel.FocusMode,
    id = 109,
    title = localizedCoreText(R.string.i18n_core_focus_session_ended),
    text = localizedCoreText(R.string.i18n_core_your_focus_session_is_complete_well_done),
    ongoing = false,
    autoCancel = true,
)

const val ACCESSIBILITY_GUARD_NOTIF_ID_START = 110
const val ACCESSIBILITY_GUARD_NOTIF_COUNT = 6
const val ACCESSIBILITY_GUARD_STATUS_NOTIF_ID = 116

fun accessibilityGuardNotif(index: Int): Notif {
    require(index in 0 until ACCESSIBILITY_GUARD_NOTIF_COUNT)
    return Notif(
        channel = NotifChannel.AccessibilityGuard,
        id = ACCESSIBILITY_GUARD_NOTIF_ID_START + index,
        title = AccessibilityGuardNotificationPolicy.TITLE,
        text = AccessibilityGuardNotificationPolicy.text(index),
        ongoing = false,
        autoCancel = true,
        uri = "swipegap://page?tab=0",
        priority = NotificationCompat.PRIORITY_HIGH,
        category = NotificationCompat.CATEGORY_ERROR,
    )
}

private fun accessibilityGuardStatusNotif(
    status: AccessibilityGuardNotificationPolicy.GuardStatusNotification,
): Notif {
    val hasCountdown = status.targetEpochMs != null
    return Notif(
        channel = NotifChannel.AccessibilityGuard,
        id = ACCESSIBILITY_GUARD_STATUS_NOTIF_ID,
        title = AccessibilityGuardNotificationPolicy.TITLE,
        text = status.text,
        ongoing = true,
        autoCancel = false,
        priority = NotificationCompat.PRIORITY_HIGH,
        category = NotificationCompat.CATEGORY_ERROR,
        uri = "swipegap://page/4",
        whenEpochMs = status.targetEpochMs,
        usesChronometer = hasCountdown,
        chronometerCountDown = hasCountdown,
        onlyAlertOnce = true,
    )
}

fun cancelAccessibilityGuardReminderNotifications() {
    val manager = NotificationManagerCompat.from(app)
    repeat(ACCESSIBILITY_GUARD_NOTIF_COUNT) { index ->
        manager.cancel(ACCESSIBILITY_GUARD_NOTIF_ID_START + index)
    }
}

fun cancelAccessibilityGuardStatusNotification() {
    NotificationManagerCompat.from(app).cancel(ACCESSIBILITY_GUARD_STATUS_NOTIF_ID)
}

fun cancelAccessibilityGuardNotifications() {
    cancelAccessibilityGuardReminderNotifications()
    cancelAccessibilityGuardStatusNotification()
}

fun postAccessibilityGuardNotification(index: Int) {
    cancelAccessibilityGuardReminderNotifications()
    accessibilityGuardNotif(index).notifySelf()
}

fun postAccessibilityGuardStatusNotification(
    status: AccessibilityGuardNotificationPolicy.GuardStatusNotification,
) {
    accessibilityGuardStatusNotif(status).notifySelf()
}
