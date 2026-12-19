package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.util.json

@Serializable
@Entity(tableName = "focus_session")
data class FocusSession(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: Long = 1,  // 只有一条记录

    @ColumnInfo(name = "is_active") val isActive: Boolean = false,

    @ColumnInfo(name = "rule_id") val ruleId: Long? = null,  // 关联的规则ID

    @ColumnInfo(name = "start_time") val startTime: Long = 0,

    @ColumnInfo(name = "end_time") val endTime: Long = 0,

    @ColumnInfo(name = "whitelist_apps") val whitelistApps: String = "[]",  // 当前生效的白名单

    // Legacy column kept for DB compatibility after removing WeChat contact whitelist from focus mode.
    @ColumnInfo(name = "wechat_whitelist", defaultValue = "[]") val legacyWechatWhitelistJson: String = "[]",

    @ColumnInfo(name = "intercept_message") val interceptMessage: String = "专注当下",

    @ColumnInfo(name = "is_manual") val isManual: Boolean = false,  // 是否手动开启

    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,

    @ColumnInfo(name = "lock_end_time") val lockEndTime: Long = 0,
) {
    /**
     * 获取白名单应用包名列表
     */
    fun getWhitelistPackages(): List<String> {
        return try {
            json.decodeFromString<List<String>>(whitelistApps)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * 设置白名单应用包名列表
     */
    fun withWhitelistPackages(packages: List<String>): FocusSession {
        return copy(whitelistApps = json.encodeToString(packages))
    }

    /**
     * 检查会话是否有效（在时间范围内）
     */
    fun isValidNow(): Boolean {
        return isValidAt(System.currentTimeMillis())
    }

    fun isValidAt(now: Long): Boolean {
        if (!isActive) return false
        return now >= startTime && now < endTime
    }

    /**
     * 获取剩余时间（毫秒）
     */
    fun getRemainingTime(): Long {
        if (!isActive) return 0
        return (endTime - System.currentTimeMillis()).coerceAtLeast(0)
    }

    /**
     * 检查是否已锁定
     */
    val isCurrentlyLocked: Boolean
        get() = isLocked && lockEndTime > System.currentTimeMillis()

    companion object {
        val EMPTY = FocusSession(
            id = 1,
            isActive = false,
            ruleId = null,
            startTime = 0,
            endTime = 0,
            whitelistApps = "[]",
            legacyWechatWhitelistJson = "[]",
            interceptMessage = localizedCoreText(R.string.i18n_core_stay_focused),
            isManual = false,
            isLocked = false,
            lockEndTime = 0
        )
    }

    @Dao
    interface FocusSessionDao {
        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(session: FocusSession)

        @Query("SELECT * FROM focus_session WHERE id = 1")
        fun getSession(): Flow<FocusSession?>

        @Query("SELECT * FROM focus_session WHERE id = 1")
        suspend fun getSessionNow(): FocusSession?

        @Query("UPDATE focus_session SET is_active = 0 WHERE id = 1")
        suspend fun deactivate()

        @Query(
            "UPDATE focus_session SET is_active = 0 WHERE id = 1 AND is_active = 1 " +
                "AND start_time = :start AND end_time = :end AND end_time <= :now"
        )
        suspend fun deactivateExpired(start: Long, end: Long, now: Long): Int

        @Query("UPDATE focus_session SET whitelist_apps = :whitelistApps WHERE id = 1")
        suspend fun updateWhitelist(whitelistApps: String)

        @Query("DELETE FROM focus_session WHERE id = 1")
        suspend fun clear()
    }
}
