package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// Legacy table only. Current locks are stored in ConstraintConfig.
@Entity(tableName = "focus_lock")
data class FocusLock(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0,

    @ColumnInfo(name = "start_time") val startTime: Long,
    @ColumnInfo(name = "end_time") val endTime: Long,
    @ColumnInfo(name = "locked_rules") val lockedRules: String,
)
