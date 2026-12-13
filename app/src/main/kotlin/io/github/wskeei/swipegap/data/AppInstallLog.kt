package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * 应用安装/卸载记录
 */
@Entity(tableName = "app_install_log")
data class AppInstallLog(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0,

    @ColumnInfo(name = "package_name") val packageName: String,

    @ColumnInfo(name = "app_name") val appName: String,

    @ColumnInfo(name = "action") val action: String,  // "install" or "uninstall"

    @ColumnInfo(name = "timestamp") val timestamp: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "date") val date: String  // yyyy-MM-dd 格式
) {
    companion object {
        const val ACTION_INSTALL = "install"
        const val ACTION_UNINSTALL = "uninstall"
    }

    @Dao
    interface AppInstallLogDao {
        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(log: AppInstallLog)

        @Query("SELECT * FROM app_install_log ORDER BY timestamp DESC")
        fun queryAll(): Flow<List<AppInstallLog>>

        @Query(
            """
            SELECT COUNT(*) FROM app_install_log
            WHERE timestamp >= :startAt AND timestamp < :endAt
            """
        )
        fun countByTimestampRange(startAt: Long, endAt: Long): Flow<Int>

        @Query("SELECT * FROM app_install_log ORDER BY timestamp DESC")
        suspend fun getAll(): List<AppInstallLog>

        @Query("SELECT EXISTS(SELECT 1 FROM app_install_log WHERE package_name = :packageName AND action = 'install')")
        suspend fun hasInstallLog(packageName: String): Boolean
    }
}
