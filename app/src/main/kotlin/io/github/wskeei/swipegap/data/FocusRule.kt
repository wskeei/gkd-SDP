package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.util.json
import java.time.LocalDateTime

@Serializable
@Entity(tableName = "focus_rule")
data class FocusRule(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0,

    @ColumnInfo(name = "name") val name: String,  // 规则名称，如"复盘时间"

    @ColumnInfo(name = "rule_type", defaultValue = "0") val ruleType: Int = RULE_TYPE_SCHEDULED,  // 规则类型

    @ColumnInfo(name = "start_time") val startTime: String = "00:00",  // 开始时间 "22:30"（定时规则用）

    @ColumnInfo(name = "end_time") val endTime: String = "00:00",  // 结束时间 "23:00"（定时规则用）

    @ColumnInfo(name = "duration_minutes", defaultValue = "30") val durationMinutes: Int = 30,  // 持续时长（快速启动用）

    @ColumnInfo(name = "days_of_week") val daysOfWeek: String = "",  // 星期几 "1,2,3,4,5"（定时规则用）

    @ColumnInfo(name = "enabled") val enabled: Boolean = true,

    @ColumnInfo(name = "whitelist_apps") val whitelistApps: String = "[]",  // JSON: List<String> 包名列表

    // Legacy column kept for DB compatibility after removing WeChat contact whitelist from focus mode.
    @ColumnInfo(name = "wechat_whitelist", defaultValue = "[]") val legacyWechatWhitelistJson: String = "[]",

    @ColumnInfo(name = "intercept_message") val interceptMessage: String = "专注当下",

    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,

    @ColumnInfo(name = "lock_end_time") val lockEndTime: Long = 0,  // 锁定结束时间

    @ColumnInfo(name = "lock_duration_minutes", defaultValue = "0") val lockDurationMinutes: Int = 0,  // 锁定持续时长（快速启动用）

    @ColumnInfo(name = "order_index") val orderIndex: Int = 0,
) {
    companion object {
        const val RULE_TYPE_SCHEDULED = 0  // 定时规则
        const val RULE_TYPE_QUICK_START = 1  // 快速启动模板
    }

    /**
     * 是否为快速启动模板
     */
    val isQuickStart: Boolean
        get() = ruleType == RULE_TYPE_QUICK_START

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
    fun withWhitelistPackages(packages: List<String>): FocusRule {
        return copy(whitelistApps = json.encodeToString(packages))
    }

    /**
     * 获取星期几列表
     */
    fun getDaysOfWeekList(): List<Int> = parseWeekdays(daysOfWeek)

    /**
     * 检查当前时间是否在规则时间段内
     * 注意：快速启动模板始终返回 false，需要手动启动
     */
    fun isActiveNow(): Boolean = isActiveAt(LocalDateTime.now())

    fun isActiveAt(now: LocalDateTime): Boolean =
        enabled && !isQuickStart && matchesSchedule(now, startTime, endTime, daysOfWeek)

    /**
     * 检查是否已锁定
     */
    val isCurrentlyLocked: Boolean
        get() = isLocked && lockEndTime > System.currentTimeMillis()

    /**
     * 格式化星期几显示
     */
    fun formatDaysOfWeek(): String = formatWeekdays(getDaysOfWeekList())

    /**
     * 格式化时长显示
     */
    fun formatDuration(): String {
        val hours = durationMinutes / 60
        val minutes = durationMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> localizedCoreText(R.string.i18n_core_h_min, hours, minutes)
            hours > 0 -> localizedCoreText(R.string.i18n_core_h, hours)
            else -> localizedCoreText(R.string.i18n_core_min, minutes)
        }
    }

    @Dao
    interface FocusRuleDao {
        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(rule: FocusRule): Long

        @Update
        suspend fun update(rule: FocusRule)

        @Delete
        suspend fun delete(rule: FocusRule)

        @Query("SELECT * FROM focus_rule ORDER BY order_index ASC, id ASC")
        fun queryAll(): Flow<List<FocusRule>>

        @Query("SELECT * FROM focus_rule WHERE enabled = 1 ORDER BY order_index ASC, id ASC")
        fun queryEnabled(): Flow<List<FocusRule>>

        @Query("SELECT * FROM focus_rule WHERE enabled = 1")
        suspend fun getEnabledList(): List<FocusRule>

        @Query("SELECT * FROM focus_rule WHERE id = :id")
        suspend fun getById(id: Long): FocusRule?

        @Query("SELECT * FROM focus_rule WHERE id = :id")
        fun getByIdFlow(id: Long): Flow<FocusRule?>

        @Query("DELETE FROM focus_rule WHERE id = :id")
        suspend fun deleteById(id: Long)

        @Query("SELECT COUNT(*) FROM focus_rule WHERE enabled = 1")
        fun countEnabled(): Flow<Int>
    }
}
