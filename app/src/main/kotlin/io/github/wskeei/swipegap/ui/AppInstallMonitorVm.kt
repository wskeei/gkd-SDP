package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.AppInstallLog
import io.github.wskeei.swipegap.data.MonitoredApp
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.sharedDir
import io.github.wskeei.swipegap.util.toast
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

internal fun resolveCurrentInstallState(
    packageName: String,
    monitoredInstalledMap: Map<String, Boolean>,
    cachedInstalledPackages: Set<String>
): Boolean {
    return monitoredInstalledMap[packageName] ?: cachedInstalledPackages.contains(packageName)
}

class AppInstallMonitorVm : BaseViewModel() {
    
    val monitoredAppsFlow = DbSet.monitoredAppDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    
    private val today = localDayState(viewModelScope)
    val heatmapDataFlow: StateFlow<Map<LocalDate, Int>> = combine(
        DbSet.appInstallLogDao.queryAll(), today,
    ) { logs, clock ->
        installHeatmap(logs, clock.date, clock.zoneId)
    }.stateIn(
        viewModelScope, SharingStarted.Eagerly,
        installHeatmap(emptyList(), today.value.date, today.value.zoneId),
    )
    
    // 添加应用 - 搜索和过滤状态
    val searchKeyword = MutableStateFlow("")
    val showSystemApps = MutableStateFlow(false)
    
    private val chineseName = Regex("[\u4e00-\u9fa5].*")

    // 本机已安装应用列表 (搜索过滤后)
    val installedAppsFlow = kotlinx.coroutines.flow.combine(
        io.github.wskeei.swipegap.util.appInfoMapFlow,
        searchKeyword,
        showSystemApps
    ) { appMap, keyword, showSystem ->
        appMap.values.asSequence()
            .filter { app -> 
                if (!showSystem && app.isSystem) return@filter false
                if (keyword.isBlank()) return@filter true
                app.name.contains(keyword, true) || app.id.contains(keyword, true)
            }
            .sortedWith(compareBy({ !it.name.matches(chineseName) }, { it.name })) // 简单排序：中文在前
            .toList()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    
    val appIconsFlow = io.github.wskeei.swipegap.util.appIconMapFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    
    var isListExpanded by mutableStateOf(true)
    
    // 缓存当前已安装的监控应用
    @Volatile
    private var installedPackages: Set<String> = emptySet()
    
    fun initDefaultApps() = viewModelScope.launch(Dispatchers.IO) {
        DbSet.monitoredAppDao.insertAll(MonitoredApp.DEFAULT_APPS)
        refreshInstalledStatus()
    }
    
    private suspend fun refreshInstalledStatus() {
        val pm = app.packageManager
        val monitored = DbSet.monitoredAppDao.getEnabledPackageNames()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        
        installedPackages = monitored.filter { packageName ->
            try {
                val packageInfo = pm.getPackageInfo(packageName, PackageManager.GET_META_DATA)
                
                // 关键修复：如果已安装但数据库无记录，补录安装日志
                // 这样热力图就能立即显示历史数据
                val hasLog = DbSet.appInstallLogDao.hasInstallLog(packageName)
                if (!hasLog) {
                    val installTime = packageInfo.firstInstallTime
                    val appName = packageInfo.applicationInfo?.loadLabel(pm)?.toString() ?: packageName
                    val log = AppInstallLog(
                        packageName = packageName,
                        appName = appName,
                        action = AppInstallLog.ACTION_INSTALL,
                        timestamp = installTime,
                        date = dateFormat.format(Date(installTime))
                    )
                    DbSet.appInstallLogDao.insert(log)
                }
                true
            } catch (e: Exception) {
                false
            }
        }.toSet()
        
        // 补录“丢失”的卸载记录 (Ghost Installs)
        // 场景：上次检测时应用还在（或有安装日志），但现在应用已不在，且最后一条日志是 INSTALL
        val allLogs = DbSet.appInstallLogDao.getAll()
        val logsByPackage = allLogs.groupBy { it.packageName }
        
        monitored.forEach { packageName ->
            val isInstalled = installedPackages.contains(packageName)
            // 如果当前未安装
            if (!isInstalled) {
                val packageLogs = logsByPackage[packageName]?.sortedBy { it.timestamp }
                val lastLog = packageLogs?.lastOrNull()
                
                // 如果最后一条记录是 安装，说明我们错过了解载广播（或者在应用没运行时卸载了）
                if (lastLog != null && lastLog.action == AppInstallLog.ACTION_INSTALL) {
                    val now = System.currentTimeMillis()
                    val log = AppInstallLog(
                        packageName = packageName,
                        appName = lastLog.appName, // 沿用之前的名字
                        action = AppInstallLog.ACTION_UNINSTALL,
                        timestamp = now,
                        date = dateFormat.format(Date(now))
                    )
                    DbSet.appInstallLogDao.insert(log)
                }
            }
        }
        
        // 更新数据库中的安装状态
        monitored.forEach { packageName ->
            val isInstalled = installedPackages.contains(packageName)
            DbSet.monitoredAppDao.updateInstalledStatus(packageName, isInstalled)
        }
    }
    
    suspend fun loadLogsForDate(date: LocalDate): List<PresenceInfo> = withContext(Dispatchers.IO) {
        presenceOnDate(DbSet.appInstallLogDao.getAll(), date, ZoneId.systemDefault(), installStateSnapshot())
    }

    private fun installStateSnapshot(): (String) -> Boolean {
        val monitored = monitoredAppsFlow.value.associate { it.packageName to it.isCurrentlyInstalled }
        val cached = installedPackages
        return { pkg -> resolveCurrentInstallState(pkg, monitored, cached) }
    }

    fun toggleAppEnabled(app: MonitoredApp) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.monitoredAppDao.update(app.copy(enabled = !app.enabled))
    }
    
    fun addMonitoredApp(packageName: String, displayName: String) = viewModelScope.launch(Dispatchers.IO) {
        if (packageName.isBlank() || displayName.isBlank()) {
            toast(pagesText(R.string.i18n_pages_complete_all_fields))
            return@launch
        }
        
        val existing = DbSet.monitoredAppDao.getByPackageName(packageName)
        if (existing != null) {
            toast(pagesText(R.string.i18n_pages_already_in_the_monitored_list))
            return@launch
        }
        
        DbSet.monitoredAppDao.insert(MonitoredApp(packageName, displayName))
        toast(pagesText(R.string.i18n_pages_added, displayName))
        refreshInstalledStatus()
    }
    
    fun deleteMonitoredApp(app: MonitoredApp) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.monitoredAppDao.delete(app)
        toast(pagesText(R.string.i18n_pages_removed_76de37, app.displayName))
    }
    
    suspend fun exportToCsv(): File? = withContext(Dispatchers.IO) {
        val logs = DbSet.appInstallLogDao.getAll()
        if (logs.isEmpty()) return@withContext null

        val isInstalled = installStateSnapshot()
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val file = File.createTempFile("app_install_logs_", ".csv", sharedDir)
        try {
            file.bufferedWriter().use { writer ->
                writer.write(pagesText(R.string.i18n_pages_date_time_app_name_package_name))
                for (log in logs) {
                    val install = log.action == AppInstallLog.ACTION_INSTALL
                    val status = when {
                        !install -> "-"
                        isInstalled(log.packageName) -> pagesText(R.string.i18n_pages_yes)
                        else -> pagesText(R.string.i18n_pages_no)
                    }
                    val row = listOf(
                        log.date, time.format(Date(log.timestamp)), log.appName, log.packageName,
                        if (install) pagesText(R.string.i18n_pages_install) else pagesText(R.string.i18n_pages_uninstall), status,
                    )
                    writer.write(row.joinToString(",", transform = ::csvField))
                    writer.newLine()
                }
            }
        } catch (failure: IOException) {
            file.delete()
            throw failure
        }
        file
    }
}
