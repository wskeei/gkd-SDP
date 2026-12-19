package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.R
import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.produceState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.launcherAppId
import io.github.wskeei.swipegap.a11y.topActivityFlow
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayAppIdentityHeader
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassPillButton
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.util.FocusTimeFormatter
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class FocusOverlayService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        const val EXTRA_EVENT_KEY = "eventKey"
        const val EXTRA_EVENT_KIND = "eventKind"
        const val EXTRA_SUBJECT_ID = "subjectId"
        const val EXTRA_SUBJECT_LABEL = "subjectLabel"
    }

    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val blurController = LiquidGlassOverlayBlurController()
    private val launchInProgress = AtomicBoolean(false)

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val message = intent?.getStringExtra("message") ?: app.getString(R.string.i18n_overlay_stay_focused)
        val whitelistJson = intent?.getStringExtra("whitelist") ?: "[]"
        val blockedApp = intent?.getStringExtra("blockedApp") ?: ""
        val isLocked = intent?.getBooleanExtra("isLocked", false) ?: false
        val endTime = intent?.getLongExtra("endTime", 0L) ?: 0L
        val eventKey = intent?.getStringExtra(EXTRA_EVENT_KEY).orEmpty()
        val eventKind = intent?.getIntExtra(EXTRA_EVENT_KIND, 0) ?: 0
        val subjectId = intent?.getStringExtra(EXTRA_SUBJECT_ID)?.takeIf { it.isNotBlank() } ?: blockedApp
        val subjectLabel = intent?.getStringExtra(EXTRA_SUBJECT_LABEL)?.takeIf { it.isNotBlank() } ?: subjectId

        val whitelist = try {
            json.decodeFromString<List<String>>(whitelistJson)
        } catch (e: Exception) {
            emptyList()
        }

        launchInProgress.set(false)
        val mounted = showOverlay(message, whitelist, blockedApp, subjectLabel, isLocked, endTime)
        if (mounted &&
            eventKey.isNotBlank() &&
            eventKind == SelfControlAttempt.KIND_FOCUS_INTERCEPT &&
            blockedApp.isNotBlank()
        ) {
            val occurredAt = System.currentTimeMillis()
            // Persist independently of the overlay lifecycle after mount succeeds.
            appScope.launch(Dispatchers.IO) {
                runCatching {
                    SelfControlIntervalRepository.fromDb().recordIntercept(
                        descriptor = SelfControlIntervalRepository.AttemptDescriptor(
                            eventKey = eventKey,
                            eventKind = eventKind,
                            subjectId = subjectId,
                            subjectLabel = subjectLabel,
                        ),
                        occurredAt = occurredAt,
                    )
                }.onFailure { error ->
                    LogUtils.d("focus intercept record failed", error::class.java.simpleName)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun showOverlay(
        message: String,
        whitelist: List<String>,
        blockedApp: String,
        subjectLabel: String,
        isLocked: Boolean,
        endTime: Long,
    ): Boolean {
        if (view != null) return false

        val exit = AppBlockerExit(
            scope = lifecycleScope,
            blockedApp = blockedApp,
            foregroundApps = topActivityFlow.map { it.appId },
            currentApp = { topActivityFlow.value.appId },
            launcherApp = { launcherAppId },
            performHome = { A11yRuleEngine.performActionHome() },
            dismiss = { stopSelf() },
        )

        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FocusOverlayService)
            setViewTreeSavedStateRegistryOwner(this@FocusOverlayService)
            setContent {
                AppTheme {
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    FocusInterceptScreen(
                        message = message,
                        whitelist = whitelist,
                        blockedApp = blockedApp,
                        subjectLabel = subjectLabel,
                        isLocked = isLocked,
                        endTime = endTime,
                        isWindowBlurActive = isWindowBlurActive,
                        onSessionExpired = { stopSelf() },
                        onGoHome = exit::request,
                        onOpenApp = { packageName ->
                            if (!launchInProgress.compareAndSet(false, true)) return@FocusInterceptScreen
                            try {
                                val launchIntent = app.packageManager.getLaunchIntentForPackage(packageName)
                                if (launchIntent != null) {
                                    launchIntent.addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK or
                                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                                            Intent.FLAG_ACTIVITY_CLEAR_TOP,
                                    )
                                    startActivity(launchIntent)
                                    lifecycleScope.launch {
                                        delay(300L)
                                        stopSelf()
                                    }
                                } else {
                                    launchInProgress.set(false)
                                    Toast.makeText(this@FocusOverlayService, app.getString(R.string.i18n_overlay_unable_to_open_this_app), Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                launchInProgress.set(false)
                                Toast.makeText(this@FocusOverlayService, app.getString(R.string.i18n_overlay_could_not_launch, e.message), Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        blurController.applyToParams(this, windowManager, params)
        layoutParams = params

        return runCatching { windowManager.addView(view, params) }.fold(
            onSuccess = {
                blurController.attachListener(this, windowManager, { view }, { layoutParams })
                true
            },
            onFailure = { error ->
                blurController.detach(windowManager)
                view?.let { runCatching { windowManager.removeViewImmediate(it) } }
                view = null
                layoutParams = null
                LogUtils.d("focus overlay mount rejected", error::class.java.simpleName)
                FocusModeEngine.clearCooldown()
                stopSelf()
                false
            },
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        blurController.detach(windowManager)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        layoutParams = null
    }
}

@Composable
fun FocusInterceptScreen(
    message: String,
    whitelist: List<String>,
    blockedApp: String,
    subjectLabel: String = "",
    isLocked: Boolean,
    endTime: Long,
    isWindowBlurActive: Boolean = false,
    onSessionExpired: () -> Unit,
    onGoHome: () -> Boolean = { true },
    onOpenApp: (String) -> Unit,
) {
    var showWhitelistPicker by remember { mutableStateOf(false) }

    LiquidGlassOverlayBackdrop(
        isWindowBlurActive = isWindowBlurActive,
        accentColor = MaterialTheme.colorScheme.primary,
    ) {
        if (showWhitelistPicker) {
            WhitelistPickerContent(
                whitelist = whitelist,
                onBack = { showWhitelistPicker = false },
                onSelectApp = onOpenApp,
            )
        } else {
            MainInterceptContent(
                message = message,
                whitelist = whitelist,
                blockedApp = blockedApp,
                subjectLabel = subjectLabel,
                isLocked = isLocked,
                endTime = endTime,
                onSessionExpired = onSessionExpired,
                onGoHome = onGoHome,
                onShowWhitelist = { showWhitelistPicker = true },
            )
        }
    }
}

@Composable
private fun MainInterceptContent(
    message: String,
    whitelist: List<String>,
    blockedApp: String,
    subjectLabel: String,
    isLocked: Boolean,
    endTime: Long,
    onSessionExpired: () -> Unit,
    onGoHome: () -> Boolean,
    onShowWhitelist: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var homeRejected by remember { mutableStateOf(false) }

    LaunchedEffect(endTime) {
        if (endTime <= 0L) return@LaunchedEffect
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            if (current >= endTime) {
                onSessionExpired()
                break
            }
            delay(1_000L)
        }
    }

    val remainingText = FocusTimeFormatter.formatRemainingText(endTime = endTime, now = now)
    val displayApp = subjectLabel.ifBlank { blockedApp.ifBlank { app.getString(R.string.i18n_overlay_focus_block) } }
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LiquidGlassOverlayCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                OverlayAppIdentityHeader(
                    title = displayApp,
                    badgeText = app.getString(R.string.i18n_overlay_focus_mode),
                    appId = blockedApp.takeIf { it.isNotBlank() },
                    fallbackIcon = PerfIcon.CenterFocusWeak,
                    subtitle = app.getString(R.string.i18n_overlay_this_app_is_not_on_your_focus_allowlist),
                    badgeContainerColor = cs.primaryContainer,
                    badgeContentColor = cs.onPrimaryContainer,
                    badgeIcon = PerfIcon.CenterFocusWeak,
                )

                Text(
                    text = message,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = cs.onSurface,
                )

                if (remainingText != null || isLocked) {
                    OverlayInsetPanel(padding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = app.getString(R.string.i18n_overlay_focus_progress),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant,
                                )
                                Text(
                                    text = remainingText ?: app.getString(R.string.i18n_overlay_focus_session_in_progress),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = cs.onSurface,
                                )
                            }
                            if (isLocked) {
                                OverlayStatusPill(
                                    text = app.getString(R.string.i18n_overlay_locked),
                                    containerColor = cs.errorContainer,
                                    contentColor = cs.onErrorContainer,
                                    leadingIcon = PerfIcon.Lock,
                                )
                            }
                        }
                        if (isLocked) {
                            Text(
                                text = app.getString(R.string.i18n_overlay_focus_is_locked_this_session_cannot_end_early),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (whitelist.isNotEmpty()) {
                        LiquidGlassButton(
                            onClick = onShowWhitelist,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text(app.getString(R.string.i18n_overlay_open_an_allowed_app, whitelist.size.toString()))
                        }
                        LiquidGlassTonalButton(
                            onClick = { homeRejected = !onGoHome() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            Text(if (homeRejected) app.getString(R.string.i18n_overlay_could_not_go_home_tap_to_retry) else app.getString(R.string.i18n_overlay_go_home))
                        }
                    } else {
                        LiquidGlassButton(
                            onClick = { homeRejected = !onGoHome() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text(if (homeRejected) app.getString(R.string.i18n_overlay_could_not_go_home_tap_to_retry) else app.getString(R.string.i18n_overlay_go_home))
                        }
                        Text(
                            text = app.getString(R.string.i18n_overlay_no_apps_are_allowed_during_this_session),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhitelistPickerContent(
    whitelist: List<String>,
    onBack: () -> Unit,
    onSelectApp: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LiquidGlassOverlayCard(
            maxWidth = 540.dp,
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LiquidGlassPillButton(
                        onClick = onBack,
                        size = 40.dp,
                        onClickLabel = app.getString(R.string.i18n_overlay_back),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.ArrowBack,
                            contentDescription = app.getString(R.string.i18n_overlay_back),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.getString(R.string.i18n_overlay_choose_an_allowed_app),
                            style = MaterialTheme.typography.titleLarge,
                            color = cs.onSurface,
                        )
                        Text(
                            text = app.getString(R.string.i18n_overlay_available_apps, whitelist.size.toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                if (whitelist.isEmpty()) {
                    OverlayInsetPanel(padding = 20.dp) {
                        Text(
                            text = app.getString(R.string.i18n_overlay_no_allowed_apps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(whitelist, key = { it }) { packageName ->
                            WhitelistAppItem(
                                packageName = packageName,
                                onClick = { onSelectApp(packageName) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WhitelistAppItem(
    packageName: String,
    onClick: () -> Unit,
) {
    val appName by produceState(packageName, packageName) {
        value = io.github.wskeei.swipegap.util.appInfoMapFlow.value[packageName]?.name ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val pm = app.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
            }.getOrDefault(packageName)
        }
    }

    OverlayInsetPanel(
        modifier = Modifier
            .clip(LiquidGlassShapes.Tile)
            .clickable(role = Role.Button, onClick = onClick),
        padding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                appId = packageName,
                modifier = Modifier.size(36.dp),
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (appName != packageName) {
                    Text(
                        text = app.getString(R.string.i18n_overlay_tap_to_open_now),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
