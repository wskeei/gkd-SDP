package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// Retained only for compatibility with databases created before contact selection was removed.
@Entity(tableName = "wechat_contact")
data class WechatContact(
    @PrimaryKey
    @ColumnInfo(name = "wechat_id") val wechatId: String,  // 微信号（主键）

    @ColumnInfo(name = "nickname") val nickname: String,  // 昵称

    @ColumnInfo(name = "remark") val remark: String = "",  // 备注名

    @ColumnInfo(name = "avatar_url") val avatarUrl: String = "",  // 头像（可选）

    @ColumnInfo(name = "last_updated") val lastUpdated: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "shortcut_id", defaultValue = "") val shortcutId: String = ""  // 桌面快捷方式 ID
)
