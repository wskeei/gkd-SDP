package li.songe.gkd.sdp.data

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
@Entity(tableName = "url_time_rule")
data class UrlTimeRule(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0,

    @ColumnInfo(name = "target_type") val targetType: Int,  // 0=单个网址规则, 1=网址组

    @ColumnInfo(name = "target_id") val targetId: Long,  // UrlBlockRule.id 或 UrlRuleGroup.id

    @ColumnInfo(name = "start_time") val startTime: String,  // "22:00"

    @ColumnInfo(name = "end_time") val endTime: String,  // "08:00"

    @ColumnInfo(name = "days_of_week") val daysOfWeek: String,  // "1,2,3,4,5"

    @ColumnInfo(name = "enabled") val enabled: Boolean = true,

    @ColumnInfo(name = "is_locked", defaultValue = "0") val isLocked: Boolean = false,

    @ColumnInfo(name = "lock_end_time", defaultValue = "0") val lockEndTime: Long = 0,

    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "intercept_message") val interceptMessage: String = "这真的重要吗？",

    // 是否为允许模式（反选）：true = 时间段内允许，其他时间拦截
    @ColumnInfo(name = "is_allow_mode", defaultValue = "0") val isAllowMode: Boolean = false,
) {
    companion object {
        const val TARGET_TYPE_RULE = 0
        const val TARGET_TYPE_GROUP = 1
    }

    /**
     * 获取星期几列表
     */
    fun getDaysOfWeekList(): List<Int> = parseWeekdays(daysOfWeek)

    /**
     * 设置星期几列表
     */
    fun withDaysOfWeek(days: List<Int>): UrlTimeRule {
        return copy(daysOfWeek = days.joinToString(","))
    }

    /**
     * 检查当前时间是否应该拦截
     */
    fun isActiveNow(): Boolean = isActiveAt(LocalDateTime.now())

    fun isActiveAt(now: LocalDateTime): Boolean =
        enabled && matchesSchedule(now, startTime, endTime, daysOfWeek, isAllowMode)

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
    interface UrlTimeRuleDao {
        @Query("SELECT * FROM url_time_rule WHERE target_type = :type AND target_id = :id ORDER BY created_at DESC")
        fun queryByTarget(type: Int, id: Long): Flow<List<UrlTimeRule>>

        @Query("SELECT * FROM url_time_rule WHERE enabled = 1")
        fun queryEnabled(): Flow<List<UrlTimeRule>>

        @Query("SELECT * FROM url_time_rule ORDER BY created_at DESC")
        fun queryAll(): Flow<List<UrlTimeRule>>

        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(rule: UrlTimeRule): Long

        @Update
        suspend fun update(rule: UrlTimeRule)

        @Delete
        suspend fun delete(rule: UrlTimeRule)

        @Query("SELECT * FROM url_time_rule WHERE id = :id")
        suspend fun getById(id: Long): UrlTimeRule?

        @Query("DELETE FROM url_time_rule WHERE id = :id")
        suspend fun deleteById(id: Long)

        @Query("DELETE FROM url_time_rule WHERE target_type = :type AND target_id = :id")
        suspend fun deleteByTarget(type: Int, id: Long)

        @Query("UPDATE url_time_rule SET enabled = 1 WHERE enabled = 0")
        suspend fun enableAllDisabled(): Int
    }
}
