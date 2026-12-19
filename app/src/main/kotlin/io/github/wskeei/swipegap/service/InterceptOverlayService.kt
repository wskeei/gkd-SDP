package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.a11y.launcherAppId
import io.github.wskeei.swipegap.a11y.topActivityFlow
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.data.SelectorRuleSnapshot
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.ui.component.SelfControlElapsedCard
import io.github.wskeei.swipegap.ui.component.SelfControlInsightCurrentReference
import io.github.wskeei.swipegap.ui.component.InterceptionSourceCard
import io.github.wskeei.swipegap.ui.component.InterceptionSourcePresentation
import io.github.wskeei.swipegap.ui.component.OverlayAppIdentityHeader
import io.github.wskeei.swipegap.ui.component.OverlayCountdownExitButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.util.InterceptUtils
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy

class InterceptOverlayService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        const val EXTRA_SUBS_ID = "subsId"
        const val EXTRA_GROUP_KEY = "groupKey"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_COOLDOWN = "cooldown"
        const val EXTRA_EVENT_KEY = "eventKey"
        const val EXTRA_EVENT_KIND = "eventKind"
        const val EXTRA_SUBJECT_ID = "subjectId"
        const val EXTRA_SUBJECT_LABEL = "subjectLabel"
        const val EXTRA_RECORD_TOKEN = "recordToken"
        const val EXTRA_MATCHED_AT = "matchedAt"
        const val EXTRA_SELECTOR_SUBS_VERSION = "selectorSubsVersion"
        const val EXTRA_SELECTOR_APP_ID = "selectorAppId"
        const val EXTRA_SELECTOR_ACTIVITY_ID = "selectorActivityId"
        const val EXTRA_SELECTOR_GROUP_TYPE = "selectorGroupType"
        const val EXTRA_SELECTOR_GROUP_KEY = "selectorGroupKey"
        const val EXTRA_SELECTOR_RULE_INDEX = "selectorRuleIndex"
        const val EXTRA_SELECTOR_RULE_KEY_PRESENT = "selectorRuleKeyPresent"
        const val EXTRA_SELECTOR_RULE_KEY = "selectorRuleKey"
        const val EXTRA_SELECTOR_RULE_NAME = "selectorRuleName"
        const val EXTRA_SELECTOR_GROUP_NAME = "selectorGroupName"
        const val EXTRA_SELECTOR_SUBS_NAME = "selectorSubsName"
        const val EXTRA_URL_RULE_ID = "urlRuleId"
        const val EXTRA_URL_RULE_NAME = "urlRuleName"
        private const val URL_SUBS_ID = -2L
        private const val URL_GROUP_KEY = 0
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
    private val mountedInterceptRecorder by lazy { MountedInterceptRecorder.fromDb() }
    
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

        val subsId = intent?.getLongExtra(EXTRA_SUBS_ID, -1) ?: -1
        val groupKey = intent?.getIntExtra(EXTRA_GROUP_KEY, -1) ?: -1
        val message = intent?.getStringExtra(EXTRA_MESSAGE) ?: app.getString(R.string.i18n_overlay_does_this_really_matter_right_now)
        val cooldown = intent?.getIntExtra(EXTRA_COOLDOWN, 5) ?: 5
        val eventKey = intent?.getStringExtra(EXTRA_EVENT_KEY).orEmpty()
        val eventKind = intent?.getIntExtra(EXTRA_EVENT_KIND, 0) ?: 0
        val subjectId = intent?.getStringExtra(EXTRA_SUBJECT_ID).orEmpty()
        val subjectLabel = intent?.getStringExtra(EXTRA_SUBJECT_LABEL).orEmpty().ifBlank { subjectId }
        val matchedAt = intent?.getLongExtra(EXTRA_MATCHED_AT, 0L) ?: 0L
        // Attribution extras are optional for the overlay itself. A decode failure must show a
        // safe unknown source while preserving the countdown/exit path; the recorder still rejects
        // any descriptor that cannot prove an exact stable identity.
        val source = intent?.interceptionSource(eventKind) ?: InterceptionSourcePresentation.unknown()
        val selectorSnapshot = intent?.selectorSnapshot(eventKind)
        val validIntent = when (eventKind) {
            SelfControlAttempt.KIND_SELECTOR_INTERCEPT ->
                (selectorSnapshot?.let {
                    subsId > 0L &&
                        groupKey >= 0 &&
                        it.subsId == subsId &&
                        it.groupKey == groupKey &&
                        eventKey == it.eventKey() &&
                        subjectId == it.appId
                } == true) || isSelectorEventIdentityValid(
                    subsId = subsId,
                    groupKey = groupKey,
                    eventKey = eventKey,
                    subjectId = subjectId,
                )
            SelfControlAttempt.KIND_URL_INTERCEPT -> {
                val ruleId = intent?.getLongExtra(EXTRA_URL_RULE_ID, -1L) ?: -1L
                subsId == URL_SUBS_ID &&
                    groupKey == URL_GROUP_KEY &&
                    ruleId >= 0L &&
                    intent?.hasExtra(EXTRA_URL_RULE_ID) == true &&
                    subjectId == ruleId.toString() &&
                    eventKey == SelfControlElapsedPolicy.urlInterceptEventKey(ruleId)
            }
            else -> false
        }
        if (validIntent) {
            elapsedState = SelfControlElapsedPolicy.ElapsedState.Loading
            insightSamples = emptyList()
            insightAnchorAt = null
            currentEventId = null
            currentGapMs = null
            selectedWindow = SelfControlInsightWindowPolicy.Window.LAST_24_HOURS
            if (showOverlay(
                    subsId = subsId,
                    groupKey = groupKey,
                    message = message,
                    cooldown = cooldown,
                    eventKind = eventKind,
                    subjectId = subjectId,
                    subjectLabel = subjectLabel,
                    blockedAppId = selectorSnapshot?.appId ?: if (eventKind == SelfControlAttempt.KIND_SELECTOR_INTERCEPT) subjectId else "",
                    source = source,
                )
            ) {
                val occurredAt = System.currentTimeMillis()
                recordMountedAttempt(
                    intent = intent,
                    eventKey = eventKey,
                    eventKind = eventKind,
                    subjectId = subjectId,
                    subjectLabel = subjectLabel,
                    matchedAt = matchedAt,
                    occurredAt = occurredAt,
                )
            }
        } else {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun recordMountedAttempt(
        intent: Intent?,
        eventKey: String,
        eventKind: Int,
        subjectId: String,
        subjectLabel: String,
        matchedAt: Long,
        occurredAt: Long,
    ) {
        val selectorSnapshot = intent?.selectorSnapshot(eventKind)
        val pending = MountedInterceptRecorder.Pending(
            recordToken = intent?.getStringExtra(EXTRA_RECORD_TOKEN).orEmpty()
                .ifBlank { "$eventKey:${matchedAt.takeIf { it > 0L } ?: occurredAt}" },
            eventKey = eventKey,
            eventKind = eventKind,
            subjectId = subjectId,
            subjectLabel = subjectLabel,
            selectorSnapshot = selectorSnapshot,
        )
        // Persist independently of the overlay lifecycle so an immediate exit cannot cancel
        // the event that was already accepted by the window manager.
        appScope.launch(Dispatchers.IO) {
            val result = mountedInterceptRecorder.recordMounted(
                pending = pending,
                mounted = true,
                occurredAt = occurredAt,
            )
            withContext(Dispatchers.Main) {
                val insight = result.intervalInsight
                if (result.intervalSucceeded && insight != null) {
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
                } else {
                    insightSamples = emptyList()
                    currentEventId = null
                    currentGapMs = null
                    elapsedState = SelfControlElapsedPolicy.ElapsedState.Unavailable
                }
            }
        }
    }

    private fun showOverlay(
        subsId: Long,
        groupKey: Int,
        message: String,
        cooldown: Int,
        eventKind: Int,
        subjectId: String,
        subjectLabel: String,
        blockedAppId: String,
        source: InterceptionSourcePresentation,
    ): Boolean {
        if (view != null) return false

        val exit = AppBlockerExit(
            scope = lifecycleScope,
            blockedApp = blockedAppId,
            foregroundApps = topActivityFlow.map { it.appId },
            currentApp = { topActivityFlow.value.appId },
            launcherApp = { launcherAppId },
            performHome = { A11yRuleEngine.performActionHome() },
            dismiss = { stopSelf() },
        )
        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@InterceptOverlayService)
            setViewTreeSavedStateRegistryOwner(this@InterceptOverlayService)
            setContent {
                AppTheme {
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    InterceptScreen(
                        message = message,
                        cooldown = cooldown,
                        elapsedState = elapsedState,
                        eventKind = eventKind,
                        subjectAppId = blockedAppId.takeIf { it.isNotBlank() },
                        subjectLabel = subjectLabel.ifBlank { subjectId },
                        samples = insightSamples,
                        insightAnchorAt = insightAnchorAt,
                        currentReference = currentEventId?.let {
                            SelfControlInsightCurrentReference(gapMs = currentGapMs, eventId = it)
                        },
                        nowEpochMs = insightAnchorAt,
                        selectedWindow = selectedWindow,
                        onWindowSelected = { selectedWindow = it },
                        source = source,
                        isWindowBlurActive = isWindowBlurActive,
                        onContinue = {
                            if (eventKind == SelfControlAttempt.KIND_SELECTOR_INTERCEPT) {
                                InterceptUtils.setAllowed(subsId, groupKey, cooldown)
                            }
                            stopSelf()
                        },
                        onExit = { exit.request() },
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
            PixelFormat.TRANSLUCENT
        )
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
            LogUtils.d("selector intercept overlay mount rejected", error::class.java.simpleName)
            when (eventKind) {
                SelfControlAttempt.KIND_URL_INTERCEPT -> UrlBlockerEngine.clearCooldown()
                SelfControlAttempt.KIND_SELECTOR_INTERCEPT ->
                    A11yRuleEngine.onInterceptOverlayMountFailed()
            }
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

    private fun Intent.selectorSnapshot(eventKind: Int): SelectorRuleSnapshot? {
        if (eventKind != SelfControlAttempt.KIND_SELECTOR_INTERCEPT) return null
        val ruleKey = if (getBooleanExtra(EXTRA_SELECTOR_RULE_KEY_PRESENT, false)) {
            getIntExtra(EXTRA_SELECTOR_RULE_KEY, 0)
        } else {
            null
        }
        return SelectorRuleSnapshot(
            subsId = getLongExtra(EXTRA_SUBS_ID, -1L),
            subsVersion = getIntExtra(EXTRA_SELECTOR_SUBS_VERSION, 0),
            appId = getStringExtra(EXTRA_SELECTOR_APP_ID).orEmpty(),
            activityId = getStringExtra(EXTRA_SELECTOR_ACTIVITY_ID),
            groupType = getIntExtra(EXTRA_SELECTOR_GROUP_TYPE, -1),
            groupKey = getIntExtra(EXTRA_SELECTOR_GROUP_KEY, -1),
            ruleIndex = getIntExtra(EXTRA_SELECTOR_RULE_INDEX, -1),
            ruleKey = ruleKey,
            ruleName = SelectorRuleSnapshot.normalizeLabel(getStringExtra(EXTRA_SELECTOR_RULE_NAME)),
            groupName = SelectorRuleSnapshot.normalizeLabel(getStringExtra(EXTRA_SELECTOR_GROUP_NAME)),
            subscriptionName = SelectorRuleSnapshot.normalizeLabel(getStringExtra(EXTRA_SELECTOR_SUBS_NAME)),
            matchedAt = getLongExtra(EXTRA_MATCHED_AT, 0L),
        ).takeIf {
            it.subsId > 0L &&
                it.appId.isNotBlank() &&
                it.groupType in setOf(SubsConfig.AppGroupType, SubsConfig.GlobalGroupType) &&
                it.groupKey >= 0 &&
                it.ruleIndex >= 0
        }
    }

    private fun Intent.interceptionSource(eventKind: Int): InterceptionSourcePresentation? {
        return when (eventKind) {
            SelfControlAttempt.KIND_SELECTOR_INTERCEPT ->
                selectorSnapshot(eventKind)?.let(InterceptionSourcePresentation::selector)
            SelfControlAttempt.KIND_URL_INTERCEPT -> {
                val ruleId = getLongExtra(EXTRA_URL_RULE_ID, -1L)
                if (hasExtra(EXTRA_URL_RULE_ID) &&
                    getLongExtra(EXTRA_SUBS_ID, -1L) == URL_SUBS_ID &&
                    getIntExtra(EXTRA_GROUP_KEY, -1) == URL_GROUP_KEY &&
                    ruleId >= 0L &&
                    getStringExtra(EXTRA_SUBJECT_ID) == ruleId.toString() &&
                    getStringExtra(EXTRA_EVENT_KEY) == SelfControlElapsedPolicy.urlInterceptEventKey(ruleId)
                ) {
                    InterceptionSourcePresentation.url(
                        ruleId = ruleId,
                        ruleName = getStringExtra(EXTRA_URL_RULE_NAME),
                    )
                } else null
            }
            else -> null
        }
    }

    private fun isSelectorEventIdentityValid(
        subsId: Long,
        groupKey: Int,
        eventKey: String,
        subjectId: String,
    ): Boolean {
        if (subsId <= 0L || groupKey < 0 || subjectId.isBlank()) return false
        val prefix = "selector_intercept:v2:$subsId:$subjectId:"
        if (!eventKey.startsWith(prefix)) return false
        val parts = eventKey.removePrefix(prefix).split(':', limit = 3)
        return parts.size == 3 &&
            parts[0].toIntOrNull() in setOf(SubsConfig.AppGroupType, SubsConfig.GlobalGroupType) &&
            parts[1].toIntOrNull() == groupKey &&
            parts[2].isNotBlank()
    }

}

@Composable
fun InterceptScreen(
    message: String,
    cooldown: Int, // Kept for API compatibility but we use 10s for auto-exit
    onContinue: () -> Unit, // Kept for API compatibility but unused
    onExit: () -> Boolean,
    elapsedState: SelfControlElapsedPolicy.ElapsedState =
        SelfControlElapsedPolicy.ElapsedState.Unavailable,
    eventKind: Int = SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
    subjectAppId: String? = null,
    subjectLabel: String = "",
    samples: List<SelfControlInsightWindowPolicy.IntervalSample> = emptyList(),
    insightAnchorAt: Long? = null,
    currentReference: SelfControlInsightCurrentReference? = null,
    nowEpochMs: Long? = null,
    selectedWindow: SelfControlInsightWindowPolicy.Window =
        SelfControlInsightWindowPolicy.Window.LAST_24_HOURS,
    onWindowSelected: (SelfControlInsightWindowPolicy.Window) -> Unit = {},
    source: InterceptionSourcePresentation = InterceptionSourcePresentation.unknown(),
    isWindowBlurActive: Boolean = false,
) {
    val totalCountdownSeconds = 10
    var timeLeft by remember { mutableIntStateOf(totalCountdownSeconds) }
    var autoExitPaused by remember { mutableStateOf(false) }
    var homeRejected by remember { mutableStateOf(false) }
    val requestExit = { homeRejected = !onExit() }

    LaunchedEffect(autoExitPaused) {
        if (autoExitPaused) return@LaunchedEffect
        while (timeLeft > 0) {
            delay(1_000L)
            timeLeft--
        }
        requestExit()
    }

    val isUrlIntercept = eventKind == SelfControlAttempt.KIND_URL_INTERCEPT
    val badgeText = if (isUrlIntercept) app.getString(R.string.i18n_overlay_website_blocked) else app.getString(R.string.i18n_overlay_rule_triggered)
    val subtitle = if (isUrlIntercept) app.getString(R.string.i18n_overlay_access_to_a_restricted_page_was_blocked) else app.getString(R.string.i18n_overlay_a_page_blocking_rule_was_triggered)
    val displayTitle = subjectLabel.ifBlank { source.primarySummary.ifBlank { badgeText } }

    LiquidGlassOverlayBackdrop(
        isWindowBlurActive = isWindowBlurActive,
        accentColor = MaterialTheme.colorScheme.secondary,
    ) {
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
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OverlayAppIdentityHeader(
                        title = displayTitle,
                        badgeText = badgeText,
                        appId = if (isUrlIntercept) null else subjectAppId,
                        fallbackIcon = if (isUrlIntercept) PerfIcon.VerifiedUser else PerfIcon.Layers,
                        subtitle = subtitle,
                        badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        badgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        badgeIcon = if (isUrlIntercept) PerfIcon.VerifiedUser else PerfIcon.Layers,
                    )

                    Text(
                        text = message,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        textAlign = TextAlign.Start,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    SelfControlElapsedCard(
                        context = SelfControlElapsedPolicy.Context.RULE_TRIGGER,
                        state = elapsedState,
                        samples = samples,
                        insightAnchorAt = insightAnchorAt,
                        currentReference = currentReference,
                        nowEpochMs = nowEpochMs,
                        selectedWindow = selectedWindow,
                        onWindowSelected = onWindowSelected,
                        defaultInsightExpanded = samples.isNotEmpty(),
                        onUserInteract = { autoExitPaused = true },
                    )

                    InterceptionSourceCard(
                        presentation = source,
                        onUserInteract = { autoExitPaused = true },
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    OverlayCountdownExitButton(
                        timeLeftSeconds = timeLeft,
                        totalSeconds = totalCountdownSeconds,
                        autoExitPaused = autoExitPaused,
                        homeRejected = homeRejected,
                        onClick = requestExit,
                    )
                }
            }
        }
    }
}
