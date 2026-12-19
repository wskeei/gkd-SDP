package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.launcherAppId
import io.github.wskeei.swipegap.a11y.topActivityFlow
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.ui.component.InterceptionSourceCard
import io.github.wskeei.swipegap.ui.component.InterceptionSourcePresentation
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.SelfControlElapsedCard
import io.github.wskeei.swipegap.ui.component.SelfControlInsightCurrentReference
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy

class AppBlockerOverlayService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_BLOCKED_APP = "blockedApp"
        const val EXTRA_EVENT_KEY = "eventKey"
        const val EXTRA_EVENT_KIND = "eventKind"
        const val EXTRA_SUBJECT_ID = "subjectId"
        const val EXTRA_SUBJECT_LABEL = "subjectLabel"
        const val EXTRA_RULE_ID = "ruleId"
        const val EXTRA_RULE_TARGET_TYPE = "ruleTargetType"
        const val EXTRA_RULE_TARGET_ID = "ruleTargetId"
        const val EXTRA_RULE_START_TIME = "ruleStartTime"
        const val EXTRA_RULE_END_TIME = "ruleEndTime"
        const val EXTRA_RULE_DAYS = "ruleDays"
        const val EXTRA_RULE_ALLOW_MODE = "ruleAllowMode"
    }

    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val blurController = LiquidGlassOverlayBlurController()
    private var elapsedState by mutableStateOf<SelfControlElapsedPolicy.ElapsedState>(
        SelfControlElapsedPolicy.ElapsedState.Loading,
    )
    private var insightSamples by mutableStateOf(emptyList<SelfControlInsightWindowPolicy.IntervalSample>())
    private var insightAnchorAt by mutableStateOf<Long?>(null)
    private var currentEventId by mutableStateOf<Long?>(null)
    private var currentGapMs by mutableStateOf<Long?>(null)
    private var selectedWindow by mutableStateOf(SelfControlInsightWindowPolicy.Window.LAST_24_HOURS)

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (view != null) return START_NOT_STICKY

        val message = intent?.getStringExtra(EXTRA_MESSAGE) ?: "这真的重要吗？"
        val blockedApp = intent?.getStringExtra(EXTRA_BLOCKED_APP).orEmpty()
        val eventKey = intent?.getStringExtra(EXTRA_EVENT_KEY).orEmpty()
        val eventKind = intent?.getIntExtra(
            EXTRA_EVENT_KIND,
            SelfControlAttempt.KIND_APP_BLOCKER,
        ) ?: SelfControlAttempt.KIND_APP_BLOCKER
        val subjectId = intent?.getStringExtra(EXTRA_SUBJECT_ID).orEmpty().ifBlank { blockedApp }
        val subjectLabel = intent?.getStringExtra(EXTRA_SUBJECT_LABEL).orEmpty().ifBlank { blockedApp }
        val source = intent?.blockerSource() ?: InterceptionSourcePresentation.unknown()
        if (eventKind != SelfControlAttempt.KIND_APP_BLOCKER ||
            blockedApp.isBlank() ||
            eventKey.isBlank() ||
            eventKey != SelfControlElapsedPolicy.appBlockerEventKey(blockedApp) ||
            subjectId.isBlank() ||
            subjectId != blockedApp
        ) {
            stopSelf()
            return START_NOT_STICKY
        }
        elapsedState = SelfControlElapsedPolicy.ElapsedState.Loading
        insightSamples = emptyList()
        insightAnchorAt = null
        currentEventId = null
        currentGapMs = null
        selectedWindow = SelfControlInsightWindowPolicy.Window.LAST_24_HOURS
        if (showOverlay(message, blockedApp, source)) {
            recordElapsedAttempt(
                eventKey = eventKey,
                eventKind = eventKind,
                subjectId = subjectId,
                subjectLabel = subjectLabel,
                occurredAt = System.currentTimeMillis(),
            )
        }
        return START_NOT_STICKY
    }

    private fun recordElapsedAttempt(
        eventKey: String,
        eventKind: Int,
        subjectId: String,
        subjectLabel: String,
        occurredAt: Long,
    ) {
        if (eventKey.isBlank() || eventKind != SelfControlAttempt.KIND_APP_BLOCKER) {
            elapsedState = SelfControlElapsedPolicy.ElapsedState.Unavailable
            return
        }
        // Persist independently of the overlay lifecycle: pressing an exit action immediately
        // after the window mounts must not cancel the successful-attempt write.
        appScope.launch {
            val result = runCatching {
                val insight = withContext(Dispatchers.IO) {
                    SelfControlIntervalRepository.fromDb().recordIntercept(
                        descriptor = SelfControlIntervalRepository.AttemptDescriptor(
                            eventKey = eventKey,
                            eventKind = eventKind,
                            subjectId = subjectId,
                            subjectLabel = subjectLabel,
                        ),
                        occurredAt = occurredAt,
                    )
                }
                insight
            }
            result.onSuccess { insight ->
                insightSamples = insight.samples
                insightAnchorAt = occurredAt
                currentEventId = insight.currentEventId
                currentGapMs = insight.previousOccurredAt?.let { previous ->
                    (occurredAt - previous).takeIf { it >= 0L }
                }
                elapsedState = SelfControlElapsedPolicy.stateForAttempt(
                    insight.previousOccurredAt,
                    occurredAt,
                )
            }.onFailure {
                insightSamples = emptyList()
                currentEventId = null
                currentGapMs = null
                elapsedState = SelfControlElapsedPolicy.ElapsedState.Unavailable
            }
        }
    }

    private fun showOverlay(
        message: String,
        blockedApp: String,
        source: InterceptionSourcePresentation,
    ): Boolean {
        if (view != null) return false

        val exit = AppBlockerExit(
            scope = lifecycleScope,
            blockedApp = blockedApp,
            foregroundApps = topActivityFlow.map { it.appId },
            currentApp = { topActivityFlow.value.appId },
            launcherApp = { launcherAppId },
            performHome = { A11yRuleEngine.performActionHome() },
            dismiss = {
                AppBlockerEngine.onBlockerDismissed(blockedApp)
                stopSelf()
            },
        )
        val currentApp = topActivityFlow.value.appId
        if (currentApp != blockedApp) {
            AppBlockerEngine.clearCooldown()
            stopSelf()
            return false
        }
        val homeAccepted = exit.prepare(currentApp)
        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AppBlockerOverlayService)
            setViewTreeSavedStateRegistryOwner(this@AppBlockerOverlayService)
            setContent {
                AppTheme {
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    AppBlockerInterceptScreen(
                        message = message,
                        elapsedState = elapsedState,
                        samples = insightSamples,
                        insightAnchorAt = insightAnchorAt,
                        currentReference = currentEventId?.let {
                            SelfControlInsightCurrentReference(gapMs = currentGapMs, eventId = it)
                        },
                        nowEpochMs = insightAnchorAt,
                        selectedWindow = selectedWindow,
                        onWindowSelected = { selectedWindow = it },
                        source = source,
                        homeAccepted = homeAccepted,
                        isWindowBlurActive = isWindowBlurActive,
                        onExit = exit::request,
                    )
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                // Keep touches on the blocker without hiding launcher focus after manual Home.
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.OPAQUE,
        ).apply { coverDisplayEdges() }
        blurController.applyToParams(this, windowManager, params)
        layoutParams = params

        var mounted = false
        runCatching {
            windowManager.addView(view, params)
            mounted = true
            blurController.attachListener(this, windowManager, { view }, { layoutParams })
        }.onFailure { error ->
            blurController.detach(windowManager)
            view?.let { runCatching { windowManager.removeViewImmediate(it) } }
            view = null
            layoutParams = null
            LogUtils.d("app blocker overlay mount rejected", error::class.java.simpleName)
            AppBlockerEngine.clearCooldown()
            stopSelf()
        }
        return mounted
    }

    override fun onDestroy() {
        super.onDestroy()
        blurController.detach(windowManager)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        layoutParams = null
    }

    private fun Intent.blockerSource(): InterceptionSourcePresentation? {
        if (!hasExtra(EXTRA_RULE_ID)) return null
        val ruleId = getLongExtra(EXTRA_RULE_ID, -1L)
        val targetType = getIntExtra(EXTRA_RULE_TARGET_TYPE, -1)
        val targetId = getStringExtra(EXTRA_RULE_TARGET_ID).orEmpty()
        val startTime = getStringExtra(EXTRA_RULE_START_TIME).orEmpty()
        val endTime = getStringExtra(EXTRA_RULE_END_TIME).orEmpty()
        val daysOfWeek = getStringExtra(EXTRA_RULE_DAYS).orEmpty()
        if (ruleId < 0L ||
            targetType !in setOf(BlockTimeRule.TARGET_TYPE_APP, BlockTimeRule.TARGET_TYPE_GROUP) ||
            targetId.isBlank() ||
            startTime.isBlank() ||
            endTime.isBlank() ||
            daysOfWeek.isBlank() ||
            !AppBlockerDecisionPolicy.isValidTime(startTime) ||
            !AppBlockerDecisionPolicy.isValidTime(endTime) ||
            !AppBlockerDecisionPolicy.isValidDays(daysOfWeek)
        ) return null
        val rule = BlockTimeRule(
            id = ruleId,
            targetType = targetType,
            targetId = targetId,
            startTime = startTime,
            endTime = endTime,
            daysOfWeek = daysOfWeek,
            isAllowMode = getBooleanExtra(EXTRA_RULE_ALLOW_MODE, false),
        )
        return InterceptionSourcePresentation.appBlocker(rule)
    }
}

@Composable
fun AppBlockerInterceptScreen(
    message: String,
    elapsedState: SelfControlElapsedPolicy.ElapsedState,
    samples: List<SelfControlInsightWindowPolicy.IntervalSample> = emptyList(),
    insightAnchorAt: Long? = null,
    currentReference: SelfControlInsightCurrentReference? = null,
    nowEpochMs: Long? = null,
    selectedWindow: SelfControlInsightWindowPolicy.Window =
        SelfControlInsightWindowPolicy.Window.LAST_24_HOURS,
    onWindowSelected: (SelfControlInsightWindowPolicy.Window) -> Unit = {},
    source: InterceptionSourcePresentation = InterceptionSourcePresentation.unknown(),
    homeAccepted: Boolean,
    isWindowBlurActive: Boolean = false,
    onExit: () -> Boolean,
) {
    var timeLeft by remember { mutableIntStateOf(10) }
    var homeRejected by remember { mutableStateOf(false) }
    val requestExit = { homeRejected = !onExit() }

    LaunchedEffect(Unit) {
        while (timeLeft > 0) {
            delay(1000)
            timeLeft--
        }
        requestExit()
    }

    LiquidGlassOverlayBackdrop(isWindowBlurActive = isWindowBlurActive) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LiquidGlassOverlayCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BlockingOverlayHeader(label = "应用拦截", title = message)

                    InterceptionSourceCard(
                        presentation = source,
                        modifier = Modifier.padding(top = 20.dp),
                    )

                    SelfControlElapsedCard(
                        context = SelfControlElapsedPolicy.Context.APP_OPEN_ATTEMPT,
                        state = elapsedState,
                        samples = samples,
                        insightAnchorAt = insightAnchorAt,
                        currentReference = currentReference,
                        nowEpochMs = nowEpochMs,
                        selectedWindow = selectedWindow,
                        onWindowSelected = onWindowSelected,
                        modifier = Modifier.padding(top = 14.dp),
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    LiquidGlassButton(
                        onClick = requestExit,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = when {
                                homeRejected -> "返回桌面失败，点此重试或手动回桌面"
                                homeAccepted -> "知道了（${timeLeft} 秒）"
                                else -> "回到桌面（${timeLeft} 秒）"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }
    }
}
