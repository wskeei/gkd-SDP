package io.github.wskeei.swipegap.notif

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app

sealed class NotifChannel(
    val id: String,
    val name: (() -> String)? = null,
    val desc: (() -> String)? = null,
    val importance: Int = NotificationManager.IMPORTANCE_LOW,
) {
    data object Default : NotifChannel(
        id = "0",
    )

    data object Snapshot : NotifChannel(
        id = "1",
        name = { localizedCoreText(R.string.i18n_core_saved_snapshots) },
    )

    data object FocusMode : NotifChannel(
        id = "2",
        name = { localizedCoreText(R.string.i18n_core_focus_mode) },
        desc = { localizedCoreText(R.string.i18n_core_focus_session_start_and_end_notifications) },
    )

    data object AccessibilityGuard : NotifChannel(
        id = "3",
        name = { localizedCoreText(R.string.i18n_core_accessibility_guard) },
        desc = { localizedCoreText(R.string.i18n_core_staged_reminders_when_accessibility_is_off) },
        importance = NotificationManager.IMPORTANCE_HIGH,
    )
}

fun initChannel() {
    val channels = arrayOf(
        NotifChannel.Default,
        NotifChannel.Snapshot,
        NotifChannel.FocusMode,
        NotifChannel.AccessibilityGuard,
    )
    val manager = NotificationManagerCompat.from(app)
    // delete old channels
    manager.notificationChannels.filter { channels.none { c -> c.id == it.id } }.forEach {
        manager.deleteNotificationChannel(it.id)
    }
    // create/update new channels
    channels.forEach {
        val channel = NotificationChannel(
            it.id,
            it.name?.invoke() ?: META.appName,
            it.importance,
        ).apply {
            description = it.desc?.invoke()
        }
        manager.createNotificationChannel(channel)
    }
}
