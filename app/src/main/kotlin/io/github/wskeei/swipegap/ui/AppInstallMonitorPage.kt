package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfCheckbox
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.toast
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.*

@Serializable
data object AppInstallMonitorRoute : NavKey

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
fun AppInstallMonitorPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val activity = LocalActivity.current as? MainActivity
    var exporting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val vm: AppInstallMonitorVm = viewModel()
    
    val monitoredApps by vm.monitoredAppsFlow.collectAsState()
    val heatmapData by vm.heatmapDataFlow.collectAsState()
    
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    
    val presentApps by produceState<List<PresenceInfo>>(emptyList(), selectedDate) {
        value = emptyList()
        selectedDate?.let { value = vm.loadLogsForDate(it) }
    }

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                title = { Text(pageResources.getString(R.string.i18n_pages_app_install_monitoring)) },
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                actions = {
                    LiquidGlassActionCluster {
                        IconButton(
                            enabled = activity != null && !exporting,
                            onClick = {
                                scope.launch {
                                    exporting = true
                                    try {
                                        val file = vm.exportToCsv()
                                        if (file == null) toast(pageResources.getString(R.string.i18n_pages_no_data_to_export))
                                        else activity?.shareFile(file, pageResources.getString(R.string.i18n_pages_export_install_history), "text/csv")
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        toast(pageResources.getString(R.string.i18n_pages_could_not_export_install_history))
                                    } finally {
                                        exporting = false
                                    }
                                }
                            },
                        ) {
                            Icon(Icons.Default.Share, contentDescription = pageResources.getString(R.string.i18n_pages_export))
                        }
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = pageResources.getString(R.string.i18n_pages_monitor_app))
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 热力图区域
            item {
                Text(
                    pageResources.getString(R.string.i18n_pages_install_history_heatmap),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                
                HeatmapGrid(
                    data = heatmapData,
                    onDateClick = { date ->
                        selectedDate = date
                    }
                )
            }
            
            // 日详情
            if (selectedDate != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    pageResources.getString(R.string.i18n_pages_present_on_this_date, selectedDate),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { selectedDate = null }) {
                                    Text(pageResources.getString(R.string.i18n_pages_close))
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            if (presentApps.isEmpty()) {
                                Text(pageResources.getString(R.string.i18n_pages_no_monitored_apps_on_this_date))
                            } else {
                                presentApps.forEach { app ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    ) {
                                        // 状态指示器
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xFF4CAF50))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                app.appName,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            val installWaitDays = (System.currentTimeMillis() - app.installTime) / (1000 * 60 * 60 * 24)
                                            Text(
                                                pageResources.getString(R.string.i18n_pages_installed_days_installed, formatTime(app.installTime), installWaitDays.toString()),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                            )
                                            if (app.uninstallTime != null) {
                                                val uninstallDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(app.uninstallTime))
                                                val durationDays = (app.uninstallTime - app.installTime) / (1000 * 60 * 60 * 24)
                                                Text(
                                                    pageResources.getString(R.string.i18n_pages_uninstalled_days_installed, uninstallDate, durationDays.toString()),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                                )
                                            }
                                        }
                                        
                                        // 是否现在仍存在
                                        Text(
                                            if (app.isStillInstalledNow) pageResources.getString(R.string.i18n_pages_present) else pageResources.getString(R.string.i18n_pages_removed),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (app.isStillInstalledNow) Color(0xFF4CAF50) else Color(0xFFF44336)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            // 监控应用列表
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { vm.isListExpanded = !vm.isListExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        pageResources.getString(R.string.i18n_pages_monitored_apps),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        if (vm.isListExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = pageResources.getString(
                            if (vm.isListExpanded) R.string.i18n_pages_collapse_monitored else R.string.i18n_pages_expand_monitored
                        )
                    )
                }
            }
            
            if (vm.isListExpanded) {
                items(monitoredApps, key = { it.packageName }) { app ->
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    app.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                if (app.isCurrentlyInstalled) {
                                    Text(
                                        pageResources.getString(R.string.i18n_pages_currently_installed),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            
                            Switch(
                                checked = app.enabled,
                                onCheckedChange = { vm.toggleAppEnabled(app) }
                            )
                            
                            IconButton(onClick = { vm.deleteMonitoredApp(app) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
    
    // 添加监控应用对话框
    if (showAddDialog) {
        AddMonitoredAppDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { packageName, displayName ->
                vm.addMonitoredApp(packageName, displayName)
                showAddDialog = false
            }
        )
    }
    
    // 初始化默认应用列表
    LaunchedEffect(Unit) {
        vm.initDefaultApps()
    }
}

@Composable
private fun HeatmapGrid(
    data: Map<LocalDate, Int>,
    onDateClick: (LocalDate) -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val dates = data.keys
    val maxCount = data.values.maxOrNull() ?: 1
    
    // 每行显示7天
    val weeks = dates.chunked(7)
    
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(weeks) { week ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                week.forEach { date ->
                    val count = data[date] ?: 0
                    val intensity = if (maxCount > 0) count.toFloat() / maxCount else 0f
                    
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                when {
                                    count == 0 -> MaterialTheme.colorScheme.surfaceVariant
                                    intensity < 0.25f -> Color(0xFFB9F6CA)
                                    intensity < 0.5f -> Color(0xFF69F0AE)
                                    intensity < 0.75f -> Color(0xFF00E676)
                                    else -> Color(0xFF00C853)
                                }
                            )
                            .semantics { contentDescription = pageResources.getString(R.string.i18n_pages_apps_e86ac6, date, count.toString()) }
                            .clickable { onDateClick(date) },
                        contentAlignment = Alignment.Center
                    ) {}
                }
            }
        }
    }
    
    Spacer(modifier = Modifier.height(8.dp))
    
    // 图例
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(pageResources.getString(R.string.i18n_pages_less), style = MaterialTheme.typography.labelSmall)
        listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            Color(0xFFB9F6CA),
            Color(0xFF69F0AE),
            Color(0xFF00E676),
            Color(0xFF00C853)
        ).forEach { color ->
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
        Text(pageResources.getString(R.string.i18n_pages_more), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AddMonitoredAppDialog(
    onDismiss: () -> Unit,
    onAdd: (packageName: String, displayName: String) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val vm: AppInstallMonitorVm = viewModel()
    val installedApps by vm.installedAppsFlow.collectAsState()
    val appIcons by vm.appIconsFlow.collectAsState() // 获取图标 Map
    val searchKeyword by vm.searchKeyword.collectAsState()
    val showSystemApps by vm.showSystemApps.collectAsState()
    val monitoredApps by vm.monitoredAppsFlow.collectAsState()
    
    var selectedTab by remember { mutableIntStateOf(0) }
    
    // 手动输入的状态
    var inputPackageName by remember { mutableStateOf("") }
    var inputDisplayName by remember { mutableStateOf("") }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(pageResources.getString(R.string.i18n_pages_add_monitored_app))
                LiquidGlassSegmentedControl(
                    items = listOf(pageResources.getString(R.string.i18n_pages_choose_from_list), pageResources.getString(R.string.i18n_pages_enter_manually)),
                    selectedIndex = selectedTab,
                    labelProvider = { it },
                    onSelect = { idx, _ -> selectedTab = idx },
                )
            }
        },
        text = {
            if (selectedTab == 0) {
                // 列表选择模式
                Column(modifier = Modifier.height(400.dp)) {
                    LiquidGlassTextField(
                        value = searchKeyword,
                        onValueChange = { vm.searchKeyword.value = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_search_app_name_or_package)) },
                        singleLine = true,
                    )
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PerfCheckbox(
                            checked = showSystemApps,
                            onCheckedChange = { vm.showSystemApps.value = it }
                        )
                        Text(pageResources.getString(R.string.i18n_pages_show_system_apps), style = MaterialTheme.typography.bodySmall)
                    }
                    
                    if (installedApps.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(pageResources.getString(R.string.i18n_pages_no_apps_found), color = Color.Gray)
                        }
                    } else {
                        LazyColumn {
                            items(installedApps, key = { it.id }) { app ->
                                val isAdded = monitoredApps.any { it.packageName == app.id }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isAdded) {
                                            onAdd(app.id, app.name)
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 尝试显示应用图标，如果没有则显示默认图标
                                    val icon = appIcons[app.id]
                                    if (icon != null) {
                                        androidx.compose.foundation.Image(
                                            painter = com.google.accompanist.drawablepainter.rememberDrawablePainter(icon),
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(40.dp).background(Color.LightGray, RoundedCornerShape(8.dp))
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.width(12.dp))
                                    
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(app.id, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                    
                                    if (isAdded) {
                                        Text(pageResources.getString(R.string.i18n_pages_already_added), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // 手动输入模式
                Column {
                    LiquidGlassTextField(
                        value = inputPackageName,
                        onValueChange = { inputPackageName = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_package_name)) },
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_package_example)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LiquidGlassTextField(
                        value = inputDisplayName,
                        onValueChange = { inputDisplayName = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_display_name)) },
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_app_name)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (selectedTab == 1) {
                TextButton(
                    onClick = { onAdd(inputPackageName.trim(), inputDisplayName.trim()) },
                    enabled = inputPackageName.isNotBlank() && inputDisplayName.isNotBlank()
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_add))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(pageResources.getString(R.string.i18n_pages_close))
                }
            }
        },
        dismissButton = null
    )
}

private fun formatTime(timestamp: Long): String {
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
}
