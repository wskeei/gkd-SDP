package io.github.wskeei.swipegap.notif

import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app

sealed class NotifChannel(
    val id: String,
    val name: String? = null,
    val desc: String? = null,
    val importance: Int = NotificationManager.IMPORTANCE_LOW,
) {
    data object Default : NotifChannel(
        id = "0",
    )

    data object Snapshot : NotifChannel(
        id = "1",
        name = "保存快照通知",
    )

    data object FocusMode : NotifChannel(
        id = "2",
        name = "专注模式通知",
        desc = "专注会话开始和结束通知",
    )

    data object AccessibilityGuard : NotifChannel(
        id = "3",
        name = "无障碍权限守护",
        desc = "无障碍权限关闭后的分阶段提醒",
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
            it.name ?: META.appName,
            it.importance,
        ).apply {
            description = it.desc
        }
        manager.createNotificationChannel(channel)
    }
}
