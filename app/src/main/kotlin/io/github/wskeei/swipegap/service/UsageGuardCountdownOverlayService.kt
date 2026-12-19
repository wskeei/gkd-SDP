package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.app
import android.content.Intent
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.UsageGuardEngine
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayAppIdentityHeader
import io.github.wskeei.swipegap.ui.component.OverlayDesignPolicy
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.BarUtils
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.ScreenUtils
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlayCaptureController
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlayCapturePolicy
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlayLayoutPolicy
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlayPolicy
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlaySession
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.px
import kotlin.math.roundToInt

internal val USAGE_GUARD_COUNTDOWN_OVERLAY_FLAGS =
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_SECURE

class UsageGuardCountdownOverlayService : LifecycleService(), SavedStateRegistryOwner {
    companion object {
        const val EXTRA_REASON_TEXT = "reasonText"
        const val EXTRA_OVERLAY_LEASE_ID = "overlayLeaseId"
        const val EXTRA_RUNTIME_GENERATION = "runtimeGeneration"
    }

    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val captureController = UsageGuardCountdownOverlayCaptureController()
    private var restoreOverlayJob: Job? = null
    private var savedPillPosition: UsageGuardCountdownOverlayLayoutPolicy.Position? = null

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    private var appId: String = ""
    private var appIdState by mutableStateOf("")
    private var recordId: Long = 0L
    private var overlayLeaseId: Long = 0L
    private var expiresAt: Long = 0L
    private var expiresAtState by mutableStateOf(0L)
    private var reasonTextState by mutableStateOf(
        UsageGuardCountdownOverlayPolicy.MISSING_REASON_TEXT,
    )
    private var showTerminateConfirm by mutableStateOf(false)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val incomingAppId = intent?.getStringExtra("appId").orEmpty()
        val incomingRecordId = intent?.getLongExtra("recordId", 0L) ?: 0L
        val incomingExpiresAt = intent?.getLongExtra("expiresAt", 0L) ?: 0L
        val incomingOverlayLeaseId = intent?.getLongExtra(EXTRA_OVERLAY_LEASE_ID, 0L) ?: 0L
        val incomingRuntimeGeneration = intent?.getLongExtra(EXTRA_RUNTIME_GENERATION, 0L) ?: 0L
        val incomingReasonText = UsageGuardCountdownOverlayPolicy.displayReasonText(
            intent?.getStringExtra(EXTRA_REASON_TEXT).orEmpty(),
        )
        val now = System.currentTimeMillis()
        val incomingSession = UsageGuardCountdownOverlaySession(
            appId = incomingAppId,
            recordId = incomingRecordId,
            expiresAt = incomingExpiresAt,
            leaseId = incomingOverlayLeaseId,
            runtimeGeneration = incomingRuntimeGeneration,
        )
        if (!incomingSession.isValid(now)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val startAction = captureController.onStart(
            session = incomingSession,
            hasView = view != null,
        )
        if (
            startAction ==
            UsageGuardCountdownOverlayCaptureController.StartAction.IGNORE_TERMINAL
        ) {
            UsageGuardEngine.onOverlayMountFailed(
                kind = "countdown",
                appId = incomingAppId,
                countdownLeaseId = incomingOverlayLeaseId,
            )
            stopSelf()
            return START_NOT_STICKY
        }

        appId = incomingAppId
        appIdState = incomingAppId
        recordId = incomingRecordId
        overlayLeaseId = incomingOverlayLeaseId
        expiresAt = incomingExpiresAt
        expiresAtState = incomingExpiresAt
        reasonTextState = incomingReasonText
        when (startAction) {
            UsageGuardCountdownOverlayCaptureController.StartAction.CREATE_AND_MOUNT ->
                showOverlay()

            UsageGuardCountdownOverlayCaptureController.StartAction.RESET_AND_MOUNT -> {
                restoreOverlayJob?.cancel()
                restoreOverlayJob = null
                showTerminateConfirm = false
                savedPillPosition = null
                resetPosition()
            }

            UsageGuardCountdownOverlayCaptureController.StartAction.KEEP_MOUNTED,
            UsageGuardCountdownOverlayCaptureController.StartAction.KEEP_HIDDEN,
            UsageGuardCountdownOverlayCaptureController.StartAction.IGNORE_TERMINAL -> Unit
        }
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        if (view != null) return

        val overlayView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@UsageGuardCountdownOverlayService)
            setViewTreeSavedStateRegistryOwner(this@UsageGuardCountdownOverlayService)
            setContent {
                AppTheme {
                    val horizontalMarginPx = 12.dp.px.roundToInt()
                    val maxPillWidthPx = UsageGuardCountdownOverlayLayoutPolicy.maxPillWidthPx(
                        screenWidthPx = ScreenUtils.getScreenWidth(),
                        horizontalMarginPx = horizontalMarginPx,
                    )
                    val resolvedAppName = appInfoMapFlow.value[appIdState]?.name
                        ?.takeIf { it.isNotBlank() }
                        ?: appIdState
                    UsageGuardCountdownOverlayContent(
                        expiresAt = expiresAtState,
                        reasonText = reasonTextState,
                        maxPillWidthPx = maxPillWidthPx,
                        showTerminateConfirm = showTerminateConfirm,
                        appId = appIdState,
                        appName = resolvedAppName,
                        onPillTap = { showTerminateConfirmScreen() },
                        onDrag = { dx, dy -> updatePosition(dx, dy) },
                        onExpired = { stopSelf() },
                        onDismissTerminate = { hideTerminateConfirm() },
                        onHideForScreenshot = { hideOverlayForScreenshot() },
                        onConfirmTerminate = {
                            UsageGuardEngine.terminateActiveUsage(appId, recordId)
                            stopSelf()
                        },
                    )
                }
            }
        }

        val initialPosition = getInitialPosition()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            USAGE_GUARD_COUNTDOWN_OVERLAY_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = initialPosition.x
            y = initialPosition.y
        }
        view = overlayView
        layoutParams = params
        mountOverlayView(overlayView, params)
    }

    private fun mountOverlayView(
        overlayView: ComposeView,
        params: WindowManager.LayoutParams,
    ) {
        if (captureController.isMounted || captureController.isTerminal) return
        val mountResult = runCatching {
            windowManager.addView(overlayView, params)
        }
        mountResult.exceptionOrNull()?.let { error ->
            captureController.onMountFailed()
            restoreOverlayJob?.cancel()
            restoreOverlayJob = null
            runCatching { windowManager.removeViewImmediate(overlayView) }
            view = null
            layoutParams = null
            LogUtils.d("usage guard countdown overlay mount rejected", error::class.java.simpleName)
            UsageGuardEngine.onOverlayMountFailed(
                kind = "countdown",
                appId = appId,
                countdownLeaseId = overlayLeaseId,
            )
            stopSelf()
            return
        }
        if (captureController.onMountSucceeded()) return
        runCatching { windowManager.removeViewImmediate(overlayView) }
        captureController.onMountFailed()
        view = null
        layoutParams = null
        UsageGuardEngine.onOverlayMountFailed(
            kind = "countdown",
            appId = appId,
            countdownLeaseId = overlayLeaseId,
        )
        stopSelf()
    }

    private fun hideOverlayForScreenshot() {
        val overlayView = view ?: return
        val params = layoutParams ?: return
        val hidden = captureController.snapshotForHide() ?: return
        val removed = runCatching {
            windowManager.removeView(overlayView)
        }.onFailure { error ->
            LogUtils.d(
                "usage guard countdown overlay temporary hide rejected",
                error::class.java.simpleName,
            )
        }.isSuccess
        val shouldScheduleRestore = captureController.onHideResult(hidden, removed)
        if (!shouldScheduleRestore) return

        showTerminateConfirm = false
        restorePillLayoutParams(params)
        restoreOverlayJob?.cancel()
        restoreOverlayJob = lifecycleScope.launch {
            delay(UsageGuardCountdownOverlayCapturePolicy.HIDE_DURATION_MS)
            restoreOverlayJob = null
            restoreOverlayAfterScreenshot(hidden)
        }
    }

    private fun restoreOverlayAfterScreenshot(
        hidden: UsageGuardCountdownOverlaySession,
    ) {
        val now = System.currentTimeMillis()
        val restoreAction = captureController.restoreAction(
            hidden = hidden,
            now = now,
            leaseActive = UsageGuardEngine.canRestoreCountdownOverlay(hidden),
        )
        when (restoreAction) {
            UsageGuardCountdownOverlayCaptureController.RestoreAction.MOUNT -> {
                val overlayView = view ?: return
                val params = layoutParams ?: return
                mountOverlayView(overlayView, params)
            }

            UsageGuardCountdownOverlayCaptureController.RestoreAction.STOP_EXPIRED,
            UsageGuardCountdownOverlayCaptureController.RestoreAction.STOP_REVOKED -> {
                stopSelf()
            }

            UsageGuardCountdownOverlayCaptureController.RestoreAction.IGNORE -> Unit
        }
    }

    private fun showTerminateConfirmScreen() {
        if (!captureController.isMounted || showTerminateConfirm) return
        val params = layoutParams ?: return
        val overlayView = view ?: return
        savedPillPosition = UsageGuardCountdownOverlayLayoutPolicy.Position(
            x = params.x,
            y = params.y,
        )
        params.width = WindowManager.LayoutParams.MATCH_PARENT
        params.height = WindowManager.LayoutParams.MATCH_PARENT
        params.x = 0
        params.y = 0
        showTerminateConfirm = true
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun hideTerminateConfirm() {
        if (!captureController.isMounted || !showTerminateConfirm) return
        showTerminateConfirm = false
        val params = layoutParams ?: return
        val overlayView = view ?: return
        restorePillLayoutParams(params)
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun updatePosition(dx: Float, dy: Float) {
        if (showTerminateConfirm || !captureController.isMounted) return
        val params = layoutParams ?: return
        val overlayView = view ?: return
        val screenWidth = ScreenUtils.getScreenWidth()
        val screenHeight = ScreenUtils.getScreenHeight()
        val maxX = (screenWidth - overlayView.width).coerceAtLeast(0)
        val maxY = (screenHeight - overlayView.height).coerceAtLeast(0)
        params.x = (params.x + dx).roundToInt().coerceIn(0, maxX)
        params.y = (params.y + dy).roundToInt().coerceIn(0, maxY)
        savedPillPosition = UsageGuardCountdownOverlayLayoutPolicy.Position(
            x = params.x,
            y = params.y,
        )
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun resetPosition() {
        val params = layoutParams ?: return
        val overlayView = view ?: return
        resetPillLayoutParams(params)
        if (!captureController.isMounted) {
            mountOverlayView(overlayView, params)
            return
        }
        runCatching {
            windowManager.updateViewLayout(overlayView, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun restorePillLayoutParams(params: WindowManager.LayoutParams) {
        val target = savedPillPosition ?: getInitialPosition()
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        params.x = target.x
        params.y = target.y
    }

    private fun resetPillLayoutParams(params: WindowManager.LayoutParams) {
        val initialPosition = getInitialPosition()
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        params.x = initialPosition.x
        params.y = initialPosition.y
    }

    private fun getInitialPosition(): UsageGuardCountdownOverlayLayoutPolicy.Position {
        return UsageGuardCountdownOverlayLayoutPolicy.initialPosition(
            marginPx = 12.dp.px.toInt(),
            statusBarHeightPx = BarUtils.getStatusBarHeight(),
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        restoreOverlayJob?.cancel()
        restoreOverlayJob = null
        if (captureController.isMounted) {
            view?.let {
                runCatching {
                    windowManager.removeView(it)
                }
            }
        }
        captureController.onDestroy()
        UsageGuardEngine.onCountdownOverlayStopped(
            appId = appId.ifBlank { null },
            leaseId = overlayLeaseId.takeIf { it > 0L },
        )
        view = null
        layoutParams = null
        savedPillPosition = null
        appId = ""
        appIdState = ""
        recordId = 0L
        overlayLeaseId = 0L
        expiresAt = 0L
        expiresAtState = 0L
        reasonTextState = UsageGuardCountdownOverlayPolicy.MISSING_REASON_TEXT
        showTerminateConfirm = false
    }
}

@Composable
internal fun UsageGuardCountdownOverlayContent(
    expiresAt: Long,
    reasonText: String,
    maxPillWidthPx: Int,
    showTerminateConfirm: Boolean,
    appId: String = "",
    appName: String = "",
    initialNow: Long? = null,
    enableTicker: Boolean = true,
    onPillTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onExpired: () -> Unit,
    onDismissTerminate: () -> Unit,
    onHideForScreenshot: () -> Unit,
    onConfirmTerminate: () -> Unit,
) {
    var now by remember(expiresAt, initialNow) {
        mutableLongStateOf(initialNow ?: System.currentTimeMillis())
    }
    if (enableTicker) {
        LaunchedEffect(expiresAt) {
            while (true) {
                now = System.currentTimeMillis()
                if (now >= expiresAt) {
                    onExpired()
                    break
                }
                delay(1_000L)
            }
        }
    }
    val remainingMs = (expiresAt - now).coerceAtLeast(0L)
    val remainingText = UsageGuardCountdownOverlayPolicy.formatRemainingText(expiresAt, now)

    if (showTerminateConfirm) {
        UsageGuardTerminateConfirmScreen(
            appId = appId,
            appName = appName,
            remainingText = remainingText,
            reasonText = reasonText,
            onDismiss = onDismissTerminate,
            onHideForScreenshot = onHideForScreenshot,
            onConfirm = onConfirmTerminate,
        )
    } else {
        UsageGuardCountdownPill(
            remainingMs = remainingMs,
            remainingText = remainingText,
            reasonText = reasonText,
            maxPillWidthPx = maxPillWidthPx,
            onTap = onPillTap,
            onDrag = onDrag,
        )
    }
}

@Composable
private fun UsageGuardCountdownPill(
    remainingMs: Long,
    remainingText: String,
    reasonText: String,
    maxPillWidthPx: Int,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
) {
    val maxPillWidth = with(LocalDensity.current) {
        maxPillWidthPx.toDp()
    }
    val a11y = LocalLiquidGlassAccessibility.current
    val urgency = OverlayDesignPolicy.countdownUrgency(remainingMs)
    val dotColor by animateColorAsState(
        targetValue = when (urgency) {
            OverlayDesignPolicy.CountdownUrgency.Critical -> LiquidGlassColors.DarkRed
            OverlayDesignPolicy.CountdownUrgency.Warning -> LiquidGlassColors.DarkOrange
            OverlayDesignPolicy.CountdownUrgency.Normal -> LiquidGlassColors.DarkGreen
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 250),
        label = "pill_urgency_dot",
    )
    val timeColor by animateColorAsState(
        targetValue = when (urgency) {
            OverlayDesignPolicy.CountdownUrgency.Critical -> Color(0xFFFF8A80)
            OverlayDesignPolicy.CountdownUrgency.Warning -> Color(0xFFFFCA6B)
            OverlayDesignPolicy.CountdownUrgency.Normal -> Color.White
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 250),
        label = "pill_time_color",
    )
    val pillFill = if (a11y.reduceTransparency) {
        Color(0xF5141418)
    } else {
        Color(0xD6121216)
    }
    val pillRim = remember {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.44f),
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.24f),
            ),
        )
    }

    // Dynamic Island / Liquid Glass compact dark-frosted capsule pill (FLAG_SECURE preserved on window,
    // no TalkBack live region on per-second ticker, no shadowElevation to avoid WRAP_CONTENT clipping).
    Surface(
        color = pillFill,
        shape = CircleShape,
        border = BorderStroke(0.75.dp, pillRim),
        shadowElevation = 0.dp,
        modifier = Modifier
            .clickable(role = Role.Button, onClickLabel = app.getString(R.string.i18n_overlay_review_the_usage_request_and_manage_the_countdown), onClick = onTap)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            },
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = maxPillWidth)
                .padding(horizontal = 13.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = remainingText,
                color = timeColor,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(Color.White.copy(alpha = 0.24f)),
            )
            Text(
                text = reasonText,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Composable
private fun UsageGuardTerminateConfirmScreen(
    appId: String,
    appName: String,
    remainingText: String,
    reasonText: String,
    onDismiss: () -> Unit,
    onHideForScreenshot: () -> Unit,
    onConfirm: () -> Unit,
) {
    val a11y = LocalLiquidGlassAccessibility.current
    val cs = MaterialTheme.colorScheme
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (a11y.reduceTransparency) 0.74f else 0.52f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassOverlayCard(
            modifier = Modifier.clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = {},
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OverlayAppIdentityHeader(
                    title = appName.ifBlank { stringResource(R.string.usage_guard_control_title) },
                    badgeText = remainingText,
                    appId = appId.takeIf { it.isNotBlank() },
                    fallbackIcon = PerfIcon.Schedule,
                    subtitle = stringResource(R.string.usage_guard_control_title),
                    badgeContainerColor = cs.primaryContainer,
                    badgeContentColor = cs.onPrimaryContainer,
                    badgeIcon = PerfIcon.Schedule,
                )

                // Full untruncated reason readout
                OverlayInsetPanel(padding = 14.dp) {
                    Text(
                        text = app.getString(R.string.i18n_overlay_reason_for_this_request),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = reasonText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = cs.onSurface,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.usage_guard_screenshot_explanation),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LiquidGlassTonalButton(
                        onClick = onHideForScreenshot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.usage_guard_hide_for_screenshot))
                    }
                    Text(
                        text = stringResource(R.string.usage_guard_screenshot_restore),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassTonalButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.usage_guard_back))
                    }
                    LiquidGlassDestructiveButton(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.usage_guard_terminate))
                    }
                }
            }
        }
    }
}
