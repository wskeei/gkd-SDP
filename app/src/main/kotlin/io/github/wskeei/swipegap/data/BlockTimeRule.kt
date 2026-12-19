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
import java.time.LocalDateTime

@Serializable
@Entity(tableName = "block_time_rule")
data class BlockTimeRule(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0,

    @ColumnInfo(name = "target_type") val targetType: Int,  // 0=单个应用, 1=应用组

    @ColumnInfo(name = "target_id") val targetId: String,  // 应用包名 或 应用组ID

    @ColumnInfo(name = "start_time") val startTime: String,  // "22:00"

    @ColumnInfo(name = "end_time") val endTime: String,  // "08:00"

    @ColumnInfo(name = "days_of_week") val daysOfWeek: String,  // "1,2,3,4,5"

    @ColumnInfo(name = "enabled") val enabled: Boolean = true,

    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,

    @ColumnInfo(name = "lock_end_time") val lockEndTime: Long = 0,

    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "intercept_message") val interceptMessage: String = "这真的重要吗？",

    // 是否为允许模式（反选）：true = 时间段内允许，其他时间拦截
    @ColumnInfo(name = "is_allow_mode", defaultValue = "0") val isAllowMode: Boolean = false,
) {
    companion object {
        const val TARGET_TYPE_APP = 0
        const val TARGET_TYPE_GROUP = 1
    }

    /**
     * 获取星期几列表
     */
    fun getDaysOfWeekList(): List<Int> = parseWeekdays(daysOfWeek)

    /**
     * 检查当前时间是否应该拦截
     * - 禁止模式：时间段内拦截 (返回 true)
     * - 允许模式：时间段外拦截 (时间段内返回 false，时间段外返回 true)
     */
    fun isActiveNow(): Boolean = isActiveAt(LocalDateTime.now())

    /** Safe time evaluation for persisted rules, including legacy bad input. */
    fun isActiveAt(now: LocalDateTime): Boolean =
        enabled && matchesSchedule(now, startTime, endTime, daysOfWeek, isAllowMode)

    /**
     * 获取模式描述
     */
    fun formatModeDescription(): String {
        return if (isAllowMode) localizedCoreText(R.string.i18n_core_allowed_time) else localizedCoreText(R.string.i18n_core_blocked_time)
    }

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
     * 格式化时间段显示
     */
    fun formatTimeRange(): String {
        return "$startTime-$endTime"
    }

    @Dao
    interface BlockTimeRuleDao {
        @Query("SELECT * FROM block_time_rule WHERE target_type = :type AND target_id = :id ORDER BY created_at DESC")
        fun queryByTarget(type: Int, id: String): Flow<List<BlockTimeRule>>

        @Query("SELECT * FROM block_time_rule WHERE enabled = 1")
        fun queryEnabled(): Flow<List<BlockTimeRule>>

        @Query("SELECT * FROM block_time_rule ORDER BY created_at DESC")
        fun queryAll(): Flow<List<BlockTimeRule>>

        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(rule: BlockTimeRule): Long

        @Update
        suspend fun update(rule: BlockTimeRule)

        @Delete
        suspend fun delete(rule: BlockTimeRule)

        @Query("SELECT * FROM block_time_rule WHERE id = :id")
        suspend fun getById(id: Long): BlockTimeRule?

        @Query("DELETE FROM block_time_rule WHERE id = :id")
        suspend fun deleteById(id: Long)

        @Query("DELETE FROM block_time_rule WHERE target_type = :type AND target_id = :id")
        suspend fun deleteByTarget(type: Int, id: String)

        @Query("UPDATE block_time_rule SET enabled = 1 WHERE enabled = 0")
        suspend fun enableAllDisabled(): Int
    }
}
