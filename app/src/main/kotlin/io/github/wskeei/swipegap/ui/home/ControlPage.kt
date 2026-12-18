package io.github.wskeei.swipegap.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.a11y.UsageGuardEngine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.permission.appOpsRestrictedFlow
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.writeSecureSettingsState
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.service.ActivityService
import io.github.wskeei.swipegap.service.StatusService
import io.github.wskeei.swipegap.service.a11yPartDisabledFlow
import io.github.wskeei.swipegap.service.requestStartOrRepairAutomatorService
import io.github.wskeei.swipegap.service.switchAutomatorService
import io.github.wskeei.swipegap.service.topAppIdFlow
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.store.actualA11yScopeAppList
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.ActionLogRoute
import io.github.wskeei.swipegap.ui.ActivityLogRoute
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.AppConfigRoute
import io.github.wskeei.swipegap.ui.AppInstallMonitorRoute
import io.github.wskeei.swipegap.ui.AppOpsAllowRoute
import io.github.wskeei.swipegap.ui.AuthA11yRoute
import io.github.wskeei.swipegap.ui.FocusLockRoute
import io.github.wskeei.swipegap.ui.FocusModeRoute
import io.github.wskeei.swipegap.ui.UrlBlockRoute
import io.github.wskeei.swipegap.ui.UsageGuardRoute
import io.github.wskeei.swipegap.ui.component.GroupNameText
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.textSize
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassGeometry
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.itemVerticalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.HomeA11yServiceTogglePolicy
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.latestRecordDescFlow
import io.github.wskeei.swipegap.util.latestRecordFlow
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.openA11ySettings
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers

@Composable
fun useControlPage(): ScaffoldExt {
    val context = LocalActivity.current as MainActivity
    val localContext = LocalContext.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    var showA11yDisableInfoDialog by rememberSaveable { mutableStateOf(false) }
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)
    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Control) {
                scrollKey.intValue++
            }
        }
    }

    val density = LocalDensity.current
    val collapseRangePx = with(density) { 44.dp.toPx() }
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val largeTitleCollapse = LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
        scrollOffsetPx = scrollState.value.toFloat(),
        collapseRangePx = collapseRangePx,
        reduceMotion = reduceMotion,
    )

    return ScaffoldExt(
        navItem = BottomNavItem.Control,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = largeTitleCollapse,
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    PerfIconButton(
                        imageVector = PerfIcon.RocketLaunch,
                        onClickLabel = "前往工作模式页面",
                        contentDescription = "工作模式",
                        onClick = throttle {
                            mainVm.navigatePage(AuthA11yRoute)
                        },
                    )
                },
            )
        },
    ) { contentPadding ->
        val store by storeFlow.collectAsState()
        val a11yRunning by A11yService.isRunning.collectAsState()
        val uiAutomation by uiAutomationFlow.collectAsState()
        val manageRunning by StatusService.isRunning.collectAsState()
        val writeSecureSettings by writeSecureSettingsState.stateFlow.collectAsState()
        val a11yServiceEnabled by mainVm.a11yServiceEnabledFlow.collectAsState()
        val a11yPartDisabled by a11yPartDisabledFlow.collectAsState()
        val shizukuContext by shizukuContextFlow.collectAsState()
        val appOpsRestricted by appOpsRestrictedFlow.collectAsState()
        val runtime by sdpRuntimeFeatureCoordinator.statusFlow.collectAsState()
        val overlayPermission by canDrawOverlaysState.stateFlow.collectAsState()
        val topAppId by topAppIdFlow.collectAsState()

        val focusModeActive by FocusModeEngine.isActiveFlow.collectAsState()
        val focusRules by FocusModeEngine.enabledRulesFlow.collectAsState()
        val appBlockerRules by AppBlockerEngine.enabledRulesFlow.collectAsState()
        val appBlockerGroups by AppBlockerEngine.enabledGroupsFlow.collectAsState()
        val urlBlockerEnabled by UrlBlockerEngine.enabledFlow.collectAsState()
        val usageGuardProfiles by UsageGuardEngine.appProfilesFlow.collectAsState()
        val activeLockCount by vm.activeLockCountFlow.collectAsState()
        val activityServiceRunning by ActivityService.isRunning.collectAsState()

        val todaySnapshot by vm.todayDashboardSnapshotFlow.collectAsState()
        val palette = rememberAnalyticsPalette()

        val useA11yBranch = store.useA11y || actualA11yScopeAppList.contains(topAppId)
        val serviceRunning = if (useA11yBranch) a11yRunning else uiAutomation != null

        val runtimeReadiness = SelfControlRuntimeReadiness.evaluate(
            mode = runtime.mode,
            connected = runtime.connected,
            switching = runtime.switching,
            overlayPermission = overlayPermission,
        )

        val serviceSubtitle = if (useA11yBranch) {
            when {
                a11yRunning -> "无障碍正在运行"
                a11yServiceEnabled -> "无障碍发生故障"
                writeSecureSettings && store.enableAutomator && a11yPartDisabled -> "无障碍局部关闭"
                writeSecureSettings -> "无障碍已关闭"
                else -> "无障碍未授权"
            }
        } else {
            when {
                uiAutomation != null -> "自动化正在运行"
                !shizukuContext.ok -> "自动化未授权"
                store.enableAutomator && a11yPartDisabled -> "自动化局部关闭"
                else -> "自动化已关闭"
            }
        }

        val onServiceCheckedChange: (Boolean) -> Unit = if (useA11yBranch) {
            { newEnabled ->
                when (HomeA11yServiceTogglePolicy.action(newEnabled, writeSecureSettings)) {
                    HomeA11yServiceTogglePolicy.Action.OPEN_AUTHORIZATION -> {
                        mainVm.navigatePage(AuthA11yRoute)
                    }

                    HomeA11yServiceTogglePolicy.Action.START_OR_REPAIR -> {
                        requestStartOrRepairAutomatorService()
                    }

                    HomeA11yServiceTogglePolicy.Action.EXPLAIN_SYSTEM_SETTINGS -> {
                        showA11yDisableInfoDialog = true
                    }
                }
            }
        } else {
            vm.viewModelScope.launchAsFn(Dispatchers.IO) { newEnabled ->
                if (newEnabled) {
                    mainVm.guardShizukuContext()
                }
                switchAutomatorService()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(
                    top = contentPadding.calculateTopPadding() + 4.dp,
                    start = itemHorizontalPadding,
                    end = itemHorizontalPadding,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidGlassLargeTitle(
                    title = stringResource(R.string.app_name),
                    collapseFraction = largeTitleCollapse,
                )
            // 0. Conditional Alerts
            if (appOpsRestricted) {
                HomeAlertCard(
                    title = "检测到权限受限制，请前往解除",
                    isError = true,
                    onClickLabel = "前往解除限制页面",
                    onClick = { mainVm.navigatePage(AppOpsAllowRoute) },
                )
            }
            if (runtimeReadiness.issue == SelfControlRuntimeReadiness.Issue.OverlayPermissionMissing) {
                HomeAlertCard(
                    title = "悬浮窗权限未授权，申请与拦截覆层无法弹出",
                    isError = false,
                    onClickLabel = "前往悬浮窗权限设置",
                    onClick = {
                        localContext.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${localContext.packageName}"),
                            ),
                        )
                    },
                )
            }

            // 1. Core Service Switches (Retained first-class controls)
            HomeSwitchCard(
                imageVector = PerfIcon.Memory,
                title = "服务状态",
                subtitle = serviceSubtitle,
                checked = serviceRunning,
                emphasizeActive = true,
                onCheckedChange = onServiceCheckedChange,
            )

            HomeSwitchCard(
                imageVector = PerfIcon.Notifications,
                title = "常驻通知",
                subtitle = "显示运行状态及统计数据",
                checked = manageRunning && store.enableStatusService,
                emphasizeActive = false,
                onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> { enabled ->
                    if (enabled) {
                        StatusService.requestStart(context)
                    } else if (store.accessibilityGuardEnabled) {
                        toast("请先关闭无障碍权限守护")
                    } else {
                        StatusService.stop()
                        storeFlow.value = store.copy(enableStatusService = false)
                    }
                },
            )

            // 2. Today's Core Data Snapshot (Taps straight into Analytics tab)
            TodaySnapshotSection(
                snapshot = todaySnapshot,
                palette = palette,
                onOpenAnalytics = { mainVm.handleClickTab(BottomNavItem.Analytics) },
            )

            // 3. Core Protection Capabilities (2x2 clean grid)
            CoreCapabilitiesSection(
                usageGuardEnabled = store.usageGuardEnabled,
                usageGuardScopeMode = store.usageGuardScopeMode,
                usageGuardProtectedCount = usageGuardProfiles.count { it.selectedTarget },
                focusModeActive = focusModeActive,
                focusRuleCount = focusRules.size,
                appBlockerRuleCount = appBlockerRules.size,
                appBlockerGroupCount = appBlockerGroups.size,
                urlBlockerEnabled = urlBlockerEnabled,
                palette = palette,
                onOpenUsageGuard = { mainVm.navigatePage(UsageGuardRoute) },
                onOpenFocusMode = { mainVm.navigatePage(FocusModeRoute) },
                onOpenAppBlocker = { mainVm.navigatePage(AppBlockerRoute) },
                onOpenUrlBlocker = { mainVm.navigatePage(UrlBlockRoute) },
            )

            // 4. Protection Management & Logs (Apple HIG inset grouped list)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val a11yGuardOn = META.isGkdChannel && store.accessibilityGuardEnabled
                    val lockSubtitle = when {
                        activeLockCount > 0 && a11yGuardOn -> "已锁定 $activeLockCount 项 · 无障碍守护开启"
                        activeLockCount > 0 -> "已锁定 $activeLockCount 项规则"
                        a11yGuardOn -> "无障碍权限守护已开启"
                        else -> "规则锁定、无障碍守护与自动重开"
                    }
                    GroupedNavRow(
                        icon = PerfIcon.Lock,
                        title = "锁定与守护",
                        subtitle = lockSubtitle,
                        onClickLabel = "打开数字自律总控页面",
                        onClick = { mainVm.navigatePage(FocusLockRoute) },
                    )
                    RowDivider()
                    GroupedNavRow(
                        icon = PerfIcon.History,
                        title = "触发记录",
                        subtitle = "规则误触可定位关闭",
                        onClickLabel = "打开触发记录页面",
                        onClick = { mainVm.navigatePage(ActionLogRoute()) },
                    )
                    RowDivider()
                    val installCount = todaySnapshot.heroMetrics.installEventCount
                    GroupedNavRow(
                        icon = PerfIcon.Android,
                        title = "软件安装监测",
                        subtitle = if (installCount > 0) "今日记录 $installCount 次安装/卸载" else "查看近 90 天安装与卸载记录",
                        onClickLabel = "打开软件安装监测页面",
                        onClick = { mainVm.navigatePage(AppInstallMonitorRoute) },
                    )
                    if (activityServiceRunning) {
                        RowDivider()
                        GroupedNavRow(
                            icon = PerfIcon.Layers,
                            title = "界面日志",
                            subtitle = "记录打开的应用及界面",
                            onClickLabel = "打开界面日志页面",
                            onClick = { mainVm.navigatePage(ActivityLogRoute) },
                        )
                    }
                }
            }

            // 5. Compact Subscriptions & Latest Trigger Card
            SubscriptionStatusCard(vm = vm)

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }

        if (showA11yDisableInfoDialog) {
            LiquidGlassAlertDialog(
                onDismissRequest = { showA11yDisableInfoDialog = false },
                title = { Text("不能在应用内关闭无障碍") },
                text = {
                    Text("为防止误触，应用内不支持在此关闭无障碍。若确需关闭，请前往 Android 系统无障碍设置。")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showA11yDisableInfoDialog = false
                            openA11ySettings()
                        },
                    ) {
                        Text("前往设置")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showA11yDisableInfoDialog = false }) {
                        Text("取消")
                    }
                },
            )
        }
    }
}

@Composable
private fun HomeAlertCard(
    title: String,
    isError: Boolean,
    onClickLabel: String,
    onClick: () -> Unit,
) {
    val container = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val content = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.onClick(label = onClickLabel, action = null)
            },
        shape = LiquidGlassShapes.Tile,
        colors = CardDefaults.cardColors(containerColor = container),
        border = liquidGlassContentBorder(),
        onClick = throttle(fn = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PerfIcon(
                imageVector = PerfIcon.WarningAmber,
                tint = content,
                contentDescription = null,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = content,
                modifier = Modifier.weight(1f),
            )
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = content,
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun HomeSwitchCard(
    imageVector: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    emphasizeActive: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val onClick = throttle { onCheckedChange(!checked) }
    val activeAccentBadge = emphasizeActive && checked
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.onClick(label = "切换$title", action = null)
            },
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(itemVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PerfIcon(
                imageVector = imageVector,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (activeAccentBadge) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    )
                    .padding(8.dp)
                    .size(22.dp),
                tint = if (activeAccentBadge) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(itemHorizontalPadding))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            PerfSwitch(
                checked = checked,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
private fun TodaySnapshotSection(
    snapshot: HomeDashboardPolicy.HomeDashboardSnapshot,
    palette: AnalyticsPalette,
    onOpenAnalytics: () -> Unit,
) {
    val m = snapshot.heroMetrics
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "今日数据",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "进入分析页面", onClick = throttle(fn = onOpenAnalytics))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "详细分析",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnalyticsKpiCard(
                title = "拦截阻断",
                value = "${m.interceptCount}",
                unit = "次",
                supporting = if (m.autoActionCount > 0) "自动执行 ${m.autoActionCount} 次" else "今日累计拦截",
                accent = palette.intercept,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            AnalyticsKpiCard(
                title = "主动劝退",
                value = "${m.resistedCount}",
                unit = "次",
                supporting = if (m.resistRateText != "—") "放弃率 ${m.resistRateText}" else "申请前选择放弃",
                accent = palette.resist,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnalyticsKpiCard(
                title = "使用申请",
                value = "${m.requestCount}",
                unit = "次",
                supporting = "累计申请 ${m.totalRequestedMinutes} 分钟",
                accent = palette.request,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            AnalyticsKpiCard(
                title = "平均间用比",
                value = m.averageRatioText,
                unit = null,
                supporting = if (m.averageGapText != "—") "平均间隔 ${m.averageGapText}" else "未使用间隔 ÷ 时长",
                accent = palette.ratio,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun CoreCapabilitiesSection(
    usageGuardEnabled: Boolean,
    usageGuardScopeMode: Int,
    usageGuardProtectedCount: Int,
    focusModeActive: Boolean,
    focusRuleCount: Int,
    appBlockerRuleCount: Int,
    appBlockerGroupCount: Int,
    urlBlockerEnabled: Boolean,
    palette: AnalyticsPalette,
    onOpenUsageGuard: () -> Unit,
    onOpenFocusMode: () -> Unit,
    onOpenAppBlocker: () -> Unit,
    onOpenUrlBlocker: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "核心功能",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        val usageStatus = when {
            !usageGuardEnabled -> "未开启"
            usageGuardScopeMode == UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST -> "全局生效中"
            else -> "已守护 $usageGuardProtectedCount 个应用"
        }
        val focusStatus = when {
            focusModeActive -> "专注进行中"
            focusRuleCount > 0 -> "$focusRuleCount 条时段规则"
            else -> "未开启"
        }
        val appBlockerActive = appBlockerRuleCount > 0 || appBlockerGroupCount > 0
        val appBlockerStatus = if (appBlockerActive) {
            "$appBlockerRuleCount 规则 · $appBlockerGroupCount 应用组"
        } else {
            "未配置规则"
        }
        val urlBlockerStatus = if (urlBlockerEnabled) "已开启" else "未开启"

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CapabilityCard(
                title = "使用申请",
                status = usageStatus,
                active = usageGuardEnabled,
                accent = palette.request,
                icon = PerfIcon.Schedule,
                onClickLabel = "进入使用申请页面",
                onClick = onOpenUsageGuard,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            CapabilityCard(
                title = "专注模式",
                status = focusStatus,
                active = focusModeActive,
                accent = palette.intercept,
                icon = PerfIcon.Mindful,
                onClickLabel = "进入专注模式页面",
                onClick = onOpenFocusMode,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CapabilityCard(
                title = "应用拦截",
                status = appBlockerStatus,
                active = appBlockerActive,
                accent = palette.resist,
                icon = PerfIcon.Block,
                onClickLabel = "进入应用拦截页面",
                onClick = onOpenAppBlocker,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            CapabilityCard(
                title = "网址拦截",
                status = urlBlockerStatus,
                active = urlBlockerEnabled,
                accent = palette.warning,
                icon = PerfIcon.Layers,
                onClickLabel = "进入网址拦截页面",
                onClick = onOpenUrlBlocker,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun CapabilityCard(
    title: String,
    status: String,
    active: Boolean,
    accent: Color,
    icon: ImageVector,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            this.onClick(label = onClickLabel, action = null)
        },
        shape = LiquidGlassShapes.Tile,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
        onClick = throttle(fn = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (active) accent.copy(alpha = 0.14f) else cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = icon,
                        tint = if (active) accent else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (active) accent else cs.outlineVariant),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GroupedNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClickLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.onClick(label = onClickLabel, action = null)
            }
            .clickable(onClick = throttle(fn = onClick))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PerfIcon(
            imageVector = icon,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(7.dp)
                .size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
            contentDescription = null,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}

@Composable
private fun SubscriptionStatusCard(vm: HomeVm) {
    val mainVm = LocalMainViewModel.current
    val usedSubsItemCount by vm.usedSubsItemCountFlow.collectAsState()
    val subsStatus by vm.subsStatusFlow.collectAsState()
    val latestRecordDesc by latestRecordDescFlow.collectAsState()
    val latestRecord by latestRecordFlow.collectAsState()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.AutoMode,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(7.dp)
                        .size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "规则与订阅",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (usedSubsItemCount > 0) {
                            "已开启 $usedSubsItemCount 条订阅 · $subsStatus"
                        } else {
                            subsStatus
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(visible = latestRecordDesc != null) {
                val innerShape = LiquidGlassGeometry.concentricShape(
                    outerRadius = LiquidGlassShapes.CardRadius,
                    insetPadding = 16.dp,
                )
                Surface(
                    shape = innerShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(innerShape)
                        .clickable(
                            onClickLabel = "前往应用的规则汇总页面",
                            onClick = throttle {
                                latestRecord?.let {
                                    mainVm.navigatePage(
                                        AppConfigRoute(
                                            appId = it.appId,
                                            focusLog = it,
                                        ),
                                    )
                                }
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            GroupNameText(
                                modifier = Modifier.fillMaxWidth(),
                                preText = "最近触发：",
                                isGlobal = latestRecord?.groupType == SubsConfig.GlobalGroupType,
                                text = latestRecordDesc ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            modifier = Modifier.textSize(style = MaterialTheme.typography.bodyMedium),
                            tint = MaterialTheme.colorScheme.primary,
                            contentDescription = null,
                        )
                    }
                }
            }
        }
    }
}
