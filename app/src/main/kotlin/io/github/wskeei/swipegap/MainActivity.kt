package io.github.wskeei.swipegap

import io.github.wskeei.swipegap.util.localizedCoreText

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.dylanc.activityresult.launcher.PickContentLauncher
import com.dylanc.activityresult.launcher.StartActivityLauncher
import com.dylanc.activityresult.launcher.launchForResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import io.github.wskeei.swipegap.a11y.topActivityFlow
import io.github.wskeei.swipegap.a11y.updateSystemDefaultAppId
import io.github.wskeei.swipegap.a11y.updateTopActivity
import io.github.wskeei.swipegap.permission.AuthDialog
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.updatePermissionState
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.service.AccessibilityGuardRuntime
import io.github.wskeei.swipegap.service.StatusService
import io.github.wskeei.swipegap.service.fixRestartAutomatorService
import io.github.wskeei.swipegap.service.updateTopTaskAppId
import io.github.wskeei.swipegap.shizuku.automationRegisteredExceptionFlow
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.A11YScopeAppListRoute
import io.github.wskeei.swipegap.ui.A11yEventLogPage
import io.github.wskeei.swipegap.ui.A11yEventLogRoute
import io.github.wskeei.swipegap.ui.A11yScopeAppListPage
import io.github.wskeei.swipegap.ui.AboutPage
import io.github.wskeei.swipegap.ui.AboutRoute
import io.github.wskeei.swipegap.ui.ActionLogPage
import io.github.wskeei.swipegap.ui.ActionLogRoute
import io.github.wskeei.swipegap.ui.ActivityLogPage
import io.github.wskeei.swipegap.ui.ActivityLogRoute
import io.github.wskeei.swipegap.ui.AdvancedPage
import io.github.wskeei.swipegap.ui.AdvancedPageRoute
import io.github.wskeei.swipegap.ui.AppConfigPage
import io.github.wskeei.swipegap.ui.AppConfigRoute
import io.github.wskeei.swipegap.ui.AppBlockerPage
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.AppInstallMonitorPage
import io.github.wskeei.swipegap.ui.AppInstallMonitorRoute
import io.github.wskeei.swipegap.ui.AppOpsAllowPage
import io.github.wskeei.swipegap.ui.AppOpsAllowRoute
import io.github.wskeei.swipegap.ui.AuthA11yPage
import io.github.wskeei.swipegap.ui.AuthA11yRoute
import io.github.wskeei.swipegap.ui.BlockA11yAppListPage
import io.github.wskeei.swipegap.ui.BlockA11yAppListRoute
import io.github.wskeei.swipegap.ui.CrashReportPage
import io.github.wskeei.swipegap.ui.CrashReportRoute
import io.github.wskeei.swipegap.ui.EditBlockAppListPage
import io.github.wskeei.swipegap.ui.EditBlockAppListRoute
import io.github.wskeei.swipegap.ui.FocusLockPage
import io.github.wskeei.swipegap.ui.FocusLockRoute
import io.github.wskeei.swipegap.ui.FocusModePage
import io.github.wskeei.swipegap.ui.FocusModeRoute
import io.github.wskeei.swipegap.ui.ImagePreviewPage
import io.github.wskeei.swipegap.ui.ImagePreviewRoute
import io.github.wskeei.swipegap.ui.SlowGroupPage
import io.github.wskeei.swipegap.ui.SlowGroupRoute
import io.github.wskeei.swipegap.ui.SnapshotPage
import io.github.wskeei.swipegap.ui.SnapshotPageRoute
import io.github.wskeei.swipegap.ui.SubsAppGroupListPage
import io.github.wskeei.swipegap.ui.SubsAppGroupListRoute
import io.github.wskeei.swipegap.ui.SubsAppListPage
import io.github.wskeei.swipegap.ui.SubsAppListRoute
import io.github.wskeei.swipegap.ui.SubsCategoryGroupPage
import io.github.wskeei.swipegap.ui.SubsCategoryGroupRoute
import io.github.wskeei.swipegap.ui.SubsCategoryPage
import io.github.wskeei.swipegap.ui.SubsCategoryRoute
import io.github.wskeei.swipegap.ui.SubsGlobalGroupExcludePage
import io.github.wskeei.swipegap.ui.SubsGlobalGroupExcludeRoute
import io.github.wskeei.swipegap.ui.SubsGlobalGroupListPage
import io.github.wskeei.swipegap.ui.SubsGlobalGroupListRoute
import io.github.wskeei.swipegap.ui.UpsertRuleGroupPage
import io.github.wskeei.swipegap.ui.UpsertRuleGroupRoute
import io.github.wskeei.swipegap.ui.UrlBlockPage
import io.github.wskeei.swipegap.ui.UrlBlockRoute
import io.github.wskeei.swipegap.ui.UsageGuardPage
import io.github.wskeei.swipegap.ui.UsageGuardRoute
import io.github.wskeei.swipegap.ui.UsageGuardReviewPage
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.component.BuildDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.ShareLogDlg
import io.github.wskeei.swipegap.ui.component.SubsSheet
import io.github.wskeei.swipegap.ui.component.TermsAcceptDialog
import io.github.wskeei.swipegap.ui.component.TextDialog
import io.github.wskeei.swipegap.ui.home.AppListPage
import io.github.wskeei.swipegap.ui.home.AppListRoute
import io.github.wskeei.swipegap.ui.home.HomePage
import io.github.wskeei.swipegap.ui.home.HomeRoute
import io.github.wskeei.swipegap.ui.home.SleepEstimatePage
import io.github.wskeei.swipegap.ui.home.SleepEstimateRoute
import io.github.wskeei.swipegap.ui.share.FixedWindowInsets
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.BarUtils
import io.github.wskeei.swipegap.util.KeyboardUtils
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.componentName
import io.github.wskeei.swipegap.util.copyText
import io.github.wskeei.swipegap.util.fixSomeProblems
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.mapState
import io.github.wskeei.swipegap.util.openApp
import io.github.wskeei.swipegap.util.openUri
import io.github.wskeei.swipegap.util.shizukuAppId
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import kotlin.concurrent.Volatile
import kotlin.reflect.jvm.jvmName

class MainActivity : ComponentActivity() {
    val startTime = System.currentTimeMillis()
    val mainVm by viewModels<MainViewModel>()
    val launcher by lazy { StartActivityLauncher(this) }
    val pickContentLauncher by lazy { PickContentLauncher(this) }

    val imeFullHiddenFlow = MutableStateFlow(true)
    val imePlayingFlow = MutableStateFlow(false)

    private val imeVisible: Boolean
        get() = ViewCompat.getRootWindowInsets(window.decorView)
            ?.isVisible(WindowInsetsCompat.Type.ime()) == true  // fix #1315

    var topBarWindowInsets by mutableStateOf(WindowInsets(top = BarUtils.getStatusBarHeight()))

    private fun watchKeyboardVisible() {
        if (AndroidTarget.R) {
            ViewCompat.setWindowInsetsAnimationCallback(
                window.decorView,
                object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                    override fun onStart(
                        animation: WindowInsetsAnimationCompat,
                        bounds: WindowInsetsAnimationCompat.BoundsCompat
                    ): WindowInsetsAnimationCompat.BoundsCompat {
                        imePlayingFlow.update { imeVisible }
                        return super.onStart(animation, bounds)
                    }

                    override fun onProgress(
                        insets: WindowInsetsCompat,
                        runningAnimations: List<WindowInsetsAnimationCompat>
                    ): WindowInsetsCompat {
                        return insets
                    }

                    override fun onEnd(animation: WindowInsetsAnimationCompat) {
                        imeFullHiddenFlow.update { !imeVisible }
                        imePlayingFlow.update { false }
                        super.onEnd(animation)
                    }
                })
        } else {
            KeyboardUtils.registerSoftInputChangedListener(window) { height ->
                // onEnd
                imeFullHiddenFlow.update { height == 0 }
            }
        }
    }

    suspend fun hideSoftInput(): Boolean {
        if (!imeFullHiddenFlow.updateAndGet { !imeVisible }) {
            KeyboardUtils.hideSoftInput(this@MainActivity)
            imeFullHiddenFlow.drop(1).first()
            return true
        }
        return false
    }

    fun justHideSoftInput(): Boolean {
        if (!imeFullHiddenFlow.updateAndGet { !imeVisible }) {
            KeyboardUtils.hideSoftInput(this@MainActivity)
            return true
        }
        return false
    }

    suspend fun pickFile(contentType: String): Uri? {
        val u = launcher.launchForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = contentType
        }).data?.data
        if (u == null) {
            toast(localizedCoreText(R.string.i18n_core_no_file_selected))
        }
        return u
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        fixSomeProblems()
        super.onCreate(savedInstanceState)
        LogUtils.d()
        mainVm
        launcher
        pickContentLauncher
        lifecycleScope.launch {
            storeFlow.mapState(lifecycleScope) { s -> s.excludeFromRecents }.collect {
                app.activityManager.appTasks.forEach { task ->
                    task.setExcludeFromRecents(it)
                }
            }
        }
        addOnNewIntentListener {
            mainVm.handleIntent(it)
            intent = null
        }
        watchKeyboardVisible()
        StatusService.autoStart()
        if (storeFlow.value.enableBlockA11yAppList) {
            updateTopTaskAppId(META.appId)
        }
        setContent {
            val latestInsets = TopAppBarDefaults.windowInsets
            val density = LocalDensity.current
            if (latestInsets.getTop(density) > topBarWindowInsets.getTop(density)) {
                topBarWindowInsets = FixedWindowInsets(latestInsets)
            }
            CompositionLocalProvider(
                LocalMainViewModel provides mainVm
            ) {
                AppTheme {
                    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
                    val pageOffsetSpec = LiquidGlassMotion.pageTransitionOffsetSpec(reduceMotion)
                    val pageFadeSpec = LiquidGlassMotion.pageFadeSpec(reduceMotion)
                    NavDisplay(
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        backStack = mainVm.backStack,
                        onBack = mainVm::popPage,
                        entryProvider = entryProvider {
                            entry<HomeRoute> { HomePage() }
                            entry<AppListRoute> { AppListPage() }
                            entry<AuthA11yRoute> { AuthA11yPage() }
                            entry<AboutRoute> { AboutPage() }
                            entry<BlockA11yAppListRoute> { BlockA11yAppListPage() }
                            entry<AdvancedPageRoute> { AdvancedPage() }
                            entry<SnapshotPageRoute> { SnapshotPage() }
                            entry<AppOpsAllowRoute> { AppOpsAllowPage() }
                            entry<A11YScopeAppListRoute> { A11yScopeAppListPage() }
                            entry<ActivityLogRoute> { ActivityLogPage() }
                            entry<A11yEventLogRoute> { A11yEventLogPage() }
                            entry<EditBlockAppListRoute> { EditBlockAppListPage() }
                            entry<SlowGroupRoute> { SlowGroupPage() }
                            entry<SubsAppListRoute> { SubsAppListPage(it) }
                            entry<SubsCategoryRoute> { SubsCategoryPage(it) }
                            entry<SubsGlobalGroupListRoute> { SubsGlobalGroupListPage(it) }
                            entry<SubsGlobalGroupExcludeRoute> { SubsGlobalGroupExcludePage(it) }
                            entry<ActionLogRoute> { ActionLogPage(it) }
                            entry<ImagePreviewRoute> { ImagePreviewPage(it) }
                            entry<UpsertRuleGroupRoute> { UpsertRuleGroupPage(it) }
                            entry<SubsAppGroupListRoute> { SubsAppGroupListPage(it) }
                            entry<AppConfigRoute> { AppConfigPage(it) }
                            entry<CrashReportRoute> { CrashReportPage() }
                            entry<SubsCategoryGroupRoute> { SubsCategoryGroupPage(it) }
                            entry<FocusLockRoute> { FocusLockPage() }
                            entry<FocusModeRoute> { FocusModePage() }
                            entry<UrlBlockRoute> { UrlBlockPage() }
                            entry<AppBlockerRoute> { AppBlockerPage() }
                            entry<UsageGuardRoute> { UsageGuardPage() }
                            entry<UsageGuardReviewRoute> { UsageGuardReviewPage() }
                            entry<SleepEstimateRoute> { SleepEstimatePage() }
                            entry<AppInstallMonitorRoute> { AppInstallMonitorPage() }
                        },
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(pageFadeSpec) togetherWith fadeOut(pageFadeSpec)
                            } else {
                                (slideInHorizontally(
                                    animationSpec = pageOffsetSpec,
                                    initialOffsetX = { it },
                                ) + fadeIn(pageFadeSpec, initialAlpha = 0.92f)) togetherWith (
                                    slideOutHorizontally(
                                        animationSpec = pageOffsetSpec,
                                        targetOffsetX = { -(it * 0.28f).toInt() },
                                    ) + fadeOut(pageFadeSpec, targetAlpha = 0.84f)
                                )
                            }
                        },
                        popTransitionSpec = {
                            if (reduceMotion) {
                                fadeIn(pageFadeSpec) togetherWith fadeOut(pageFadeSpec)
                            } else {
                                (slideInHorizontally(
                                    animationSpec = pageOffsetSpec,
                                    initialOffsetX = { -(it * 0.28f).toInt() },
                                ) + fadeIn(pageFadeSpec, initialAlpha = 0.84f)) togetherWith (
                                    slideOutHorizontally(
                                        animationSpec = pageOffsetSpec,
                                        targetOffsetX = { it },
                                    ) + fadeOut(pageFadeSpec, targetAlpha = 0.95f)
                                )
                            }
                        },
                        predictivePopTransitionSpec = {
                            if (reduceMotion) {
                                fadeIn(pageFadeSpec) togetherWith fadeOut(pageFadeSpec)
                            } else {
                                (slideInHorizontally(
                                    animationSpec = pageOffsetSpec,
                                    initialOffsetX = { -(it * 0.28f).toInt() },
                                ) + fadeIn(pageFadeSpec, initialAlpha = 0.86f)) togetherWith (
                                    slideOutHorizontally(
                                        animationSpec = pageOffsetSpec,
                                        targetOffsetX = { it },
                                    )
                                )
                            }
                        },
                    )
                    if (!mainVm.termsAcceptedFlow.collectAsState().value) {
                        TermsAcceptDialog()
                    } else {
                        UiAutomationAlreadyRegisteredDlg()
                        AccessRestrictedSettingsDlg()
                        ShizukuErrorDialog(mainVm.shizukuErrorFlow)
                        AuthDialog(mainVm.authReasonFlow)
                        BuildDialog(mainVm.dialogFlow)
                        mainVm.updateStatus?.UpgradeDialog()
                        SubsSheet(mainVm, mainVm.sheetSubsIdFlow)
                        mainVm.inputSubsLinkOption.ContentDialog()
                        mainVm.ruleGroupState.Render()
                        TextDialog(mainVm.textFlow)
                        ShareLogDlg(mainVm.showShareLogDlgFlow)
                    }
                }
            }
            LaunchedEffect(null) {
                intent?.let {
                    mainVm.handleIntent(it)
                    intent = null
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        LogUtils.d()
        activityVisibleCountFlow.update { it + 1 }
        AccessibilityGuardRuntime.onAppVisible()
        if (META.isGkdChannel && storeFlow.value.accessibilityGuardEnabled &&
            !canDrawOverlaysState.updateAndGet()
        ) {
            toast(localizedCoreText(R.string.i18n_core_accessibility_guard_needs_permission_to_display_over_other_apps))
        }
        if (topActivityFlow.value.appId != META.appId) {
            synchronized(topActivityFlow) {
                updateTopActivity(
                    META.appId,
                    MainActivity::class.jvmName
                )
            }
        }
    }

    var isFirstResume = true
    override fun onResume() {
        super.onResume()
        LogUtils.d()
        if (isFirstResume && startTime - app.startTime < 2000) {
            isFirstResume = false
        } else {
            syncFixState()
        }
    }

    override fun onStop() {
        super.onStop()
        LogUtils.d()
        activityVisibleCountFlow.update { (it - 1).coerceAtLeast(0) }
    }

    override fun onDestroy() {
        super.onDestroy()
        LogUtils.d()
    }
}

val activityVisibleCountFlow = MutableStateFlow(0)
val isActivityVisible get() = activityVisibleCountFlow.value > 0

val activityNavSourceName by lazy { META.appId + ".activity.nav.source" }

fun Activity.navToMainActivity() {
    if (intent != null) {
        val navIntent = Intent(intent)
        navIntent.component = MainActivity::class.componentName
        navIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        navIntent.putExtra(activityNavSourceName, this::class.jvmName)
        startActivity(navIntent)
    }
    finish()
}

private val syncStateMutex = Mutex()
fun syncFixState() {
    appScope.launchTry(Dispatchers.IO) {
        if (syncStateMutex.isLocked) {
            LogUtils.d("syncFixState isLocked")
        }
        syncStateMutex.withLock {
            updateSystemDefaultAppId()
            shizukuContextFlow.value.grantSelf()
            updatePermissionState()
            fixRestartAutomatorService()
        }
    }
}

@Composable
private fun ShizukuErrorDialog(stateFlow: MutableStateFlow<Throwable?>) {
    val state = stateFlow.collectAsState().value
    if (state != null) {
        val errorText = remember { state.stackTraceToString() }
        val appInfoCache = appInfoMapFlow.collectAsState().value
        val installed = appInfoCache.contains(shizukuAppId)
        LiquidGlassAlertDialog(
            onDismissRequest = { stateFlow.value = null },
            title = { Text(text = localizedCoreText(R.string.i18n_core_authorization_error)) },
            text = {
                Column {
                    Text(
                        text = if (installed) {
                            localizedCoreText(R.string.i18n_core_shizuku_authorization_failed_check_that_shizuku_is_running)
                        } else {
                            localizedCoreText(R.string.i18n_core_shizuku_authorization_failed_install_shizuku_first_if_you_use_a)
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                        ) {
                            Text(
                                text = errorText,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(8.dp)
                                    .heightIn(max = 400.dp)
                                    .verticalScroll(rememberScrollState()),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        PerfIcon(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clickable(onClick = throttle {
                                    copyText(errorText)
                                })
                                .padding(4.dp)
                                .size(20.dp),
                            imageVector = PerfIcon.ContentCopy,
                            tint = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f),
                        )
                    }
                }
            },
            confirmButton = {
                if (installed) {
                    TextButton(onClick = {
                        stateFlow.value = null
                        openApp(shizukuAppId)
                    }) {
                        Text(text = localizedCoreText(R.string.i18n_core_open_shizuku))
                    }
                } else {
                    TextButton(onClick = {
                        stateFlow.value = null
                        openUri(ProjectLinks.SHIZUKU)
                    }) {
                        Text(text = localizedCoreText(R.string.i18n_core_view_download_instructions))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { stateFlow.value = null }) {
                    Text(text = localizedCoreText(R.string.i18n_core_got_it))
                }
            }
        )
    }
}


val accessRestrictedSettingsShowFlow = MutableStateFlow(false)

@Composable
fun AccessRestrictedSettingsDlg() {
    val a11yRunning by A11yService.isRunning.collectAsState()
    LaunchedEffect(a11yRunning) {
        if (a11yRunning) {
            accessRestrictedSettingsShowFlow.value = false
        }
    }
    val accessRestrictedSettingsShow by accessRestrictedSettingsShowFlow.collectAsState()
    val mainVm = LocalMainViewModel.current
    val isA11yPage = mainVm.topRoute is AuthA11yRoute
    LaunchedEffect(isA11yPage, accessRestrictedSettingsShow) {
        if (isA11yPage && accessRestrictedSettingsShow && !a11yRunning) {
            toast(localizedCoreText(R.string.i18n_core_grant_access_again_to_remove_the_restriction))
            accessRestrictedSettingsShowFlow.value = false
        }
    }
    if (accessRestrictedSettingsShow && !isA11yPage && !a11yRunning) {
        LiquidGlassAlertDialog(
            title = {
                Text(text = localizedCoreText(R.string.i18n_core_permission_restricted))
            },
            text = {
                Text(text = localizedCoreText(R.string.i18n_core_android_is_blocking_access_to_restricted_settings_allow_restric))
            },
            onDismissRequest = {
                accessRestrictedSettingsShowFlow.value = false
            },
            confirmButton = {
                TextButton({
                    accessRestrictedSettingsShowFlow.value = false
                    mainVm.openUrl(ProjectLinks.ACCESSIBILITY)
                }) {
                    Text(text = localizedCoreText(R.string.i18n_core_view_instructions))
                }
            },
            dismissButton = {
                TextButton({
                    accessRestrictedSettingsShowFlow.value = false
                }) {
                    Text(text = localizedCoreText(R.string.i18n_core_close))
                }
            },
        )
    }
}

@Composable
fun UiAutomationAlreadyRegisteredDlg() {
    if (automationRegisteredExceptionFlow.collectAsState().value != null) {
        LiquidGlassAlertDialog(
            onDismissRequest = {
                automationRegisteredExceptionFlow.value = null
            },
            title = { Text(text = localizedCoreText(R.string.i18n_core_could_not_start)) },
            text = {
                Text(text = localizedCoreText(R.string.i18n_core_another_app_or_test_framework_is_using_the_automation_service_s))
            },
            confirmButton = {
                TextButton(onClick = {
                    automationRegisteredExceptionFlow.value = null
                }) {
                    Text(text = localizedCoreText(R.string.i18n_core_got_it))
                }
            }
        )
    }
}
