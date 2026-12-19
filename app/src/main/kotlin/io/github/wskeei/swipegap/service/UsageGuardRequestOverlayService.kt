package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.a11y.UsageGuardEngine
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageGuardRecordRepository
import io.github.wskeei.swipegap.data.UsageGuardTag
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayAppIdentityHeader
import io.github.wskeei.swipegap.ui.component.OverlayDesignPolicy
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.SelfControlElapsedCard
import io.github.wskeei.swipegap.ui.component.UsageDurationRatioFeedback
import io.github.wskeei.swipegap.ui.component.UsageRequestRhythmPresentation
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveContainer
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy
import io.github.wskeei.swipegap.widget.UsageGuardReviewWidget

internal val USAGE_GUARD_REQUEST_OVERLAY_FLAGS =
    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_SECURE

internal val USAGE_GUARD_REQUEST_OVERLAY_SOFT_INPUT_MODE =
    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE

sealed interface UsageRequestDatasetState {
    data object Loading : UsageRequestDatasetState
    data class Ready(val data: SelfControlIntervalRepository.UsageRequestOverlayData) : UsageRequestDatasetState
    data object Unavailable : UsageRequestDatasetState
}

class UsageGuardRequestOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val blurController = LiquidGlassOverlayBlurController()

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    private var appId: String = ""
    private var appName: String = ""
    private var grantMode: Int = UsageGuardPolicy.GRANT_MODE_RESUMABLE
    private var datasetState by mutableStateOf<UsageRequestDatasetState>(UsageRequestDatasetState.Loading)
    private var selectedWindow by mutableStateOf(SelfControlInsightWindowPolicy.Window.LAST_24_HOURS)
    private var selectedMetric by mutableStateOf(SelfControlInsightWindowPolicy.Metric.INTERVAL)
    private var nowEpochMs by mutableLongStateOf(System.currentTimeMillis())
    private var isSubmitting by mutableStateOf(false)
    private var submitError by mutableStateOf<String?>(null)
    private val cancelHandled = AtomicBoolean(false)
    private var tickerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (view != null) return START_NOT_STICKY
        appId = intent?.getStringExtra("appId").orEmpty()
        appName = intent?.getStringExtra("appName").orEmpty().ifBlank { appId }
        grantMode = intent?.getIntExtra("grantMode", UsageGuardPolicy.GRANT_MODE_RESUMABLE)
            ?: UsageGuardPolicy.GRANT_MODE_RESUMABLE
        datasetState = UsageRequestDatasetState.Loading
        selectedWindow = SelfControlInsightWindowPolicy.Window.LAST_24_HOURS
        selectedMetric = SelfControlInsightWindowPolicy.Metric.INTERVAL
        nowEpochMs = System.currentTimeMillis()
        isSubmitting = false
        submitError = null
        cancelHandled.set(false)
        if (showOverlay()) {
            startTicker()
            loadElapsedState()
        }
        return START_NOT_STICKY
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = lifecycleScope.launch {
            while (isActive) {
                nowEpochMs = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    private fun loadElapsedState() {
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    SelfControlIntervalRepository.fromDb().loadUsageRequestOverlayData(
                        appId = appId,
                        insightAnchorAt = System.currentTimeMillis(),
                    )
                }
            }
            result.onSuccess { overlay ->
                datasetState = UsageRequestDatasetState.Ready(overlay)
            }.onFailure {
                datasetState = UsageRequestDatasetState.Unavailable
            }
        }
    }

    private fun elapsedStateFor(
        state: UsageRequestDatasetState,
        nowEpochMs: Long,
    ): SelfControlElapsedPolicy.ElapsedState = when (state) {
        UsageRequestDatasetState.Loading -> SelfControlElapsedPolicy.ElapsedState.Loading
        UsageRequestDatasetState.Unavailable -> SelfControlElapsedPolicy.ElapsedState.Unavailable
        is UsageRequestDatasetState.Ready -> when (state.data.anchorStatus) {
            SelfControlIntervalRepository.UsageGapAnchorStatus.NoPreviousRequest ->
                SelfControlElapsedPolicy.ElapsedState.NoHistory

            SelfControlIntervalRepository.UsageGapAnchorStatus.Available -> {
                val anchorAt = state.data.previousLastUsageEndedAt
                if (anchorAt == null || anchorAt > nowEpochMs) {
                    SelfControlElapsedPolicy.ElapsedState.Unavailable
                } else {
                    SelfControlElapsedPolicy.ElapsedState.Running(
                        anchorAtEpochMs = anchorAt,
                        firstOccurrence = false,
                    )
                }
            }

            SelfControlIntervalRepository.UsageGapAnchorStatus.MissingActualEnd ->
                SelfControlElapsedPolicy.ElapsedState.MissingActualEnd
        }
    }

    private fun showOverlay(): Boolean {
        if (view != null) return false

        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@UsageGuardRequestOverlayService)
            setViewTreeSavedStateRegistryOwner(this@UsageGuardRequestOverlayService)
            setContent {
                AppTheme {
                    val tags by remember { DbSet.usageGuardTagDao.queryAll() }
                        .collectAsState(initial = emptyList())
                    val settings by storeFlow.collectAsState()
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    UsageGuardRequestContent(
                        appId = appId,
                        appName = appName,
                        tags = tags,
                        grantMode = grantMode,
                        minReasonLength = settings.usageGuardMinReasonLength,
                        elapsedState = elapsedStateFor(datasetState, nowEpochMs),
                        rhythmData = (datasetState as? UsageRequestDatasetState.Ready)?.data,
                        samples = (datasetState as? UsageRequestDatasetState.Ready)?.data?.samples.orEmpty(),
                        insightAnchorAt = (datasetState as? UsageRequestDatasetState.Ready)?.data?.insightAnchorAt,
                        selectedWindow = selectedWindow,
                        onWindowSelected = { selectedWindow = it },
                        selectedMetric = selectedMetric,
                        onMetricSelected = { selectedMetric = it },
                        nowEpochMs = nowEpochMs,
                        supportsUsageRatio = true,
                        durationOptions = UsageGuardUiStatePolicy.normalizeDurationOptions(
                            settings.usageGuardDurationOptionsMinutes,
                        ),
                        isWindowBlurActive = isWindowBlurActive,
                        onAddTag = { name, existing ->
                            lifecycleScope.launch(Dispatchers.IO) {
                                addCustomTag(name, existing)
                            }
                        },
                        isSubmitting = isSubmitting,
                        submitError = submitError,
                        onSubmit = { selectedTags, reason, requestedDurationMinutes ->
                            if (!isSubmitting && !cancelHandled.get()) {
                                isSubmitting = true
                                submitError = null
                                appScope.launch {
                                    val result = runCatching {
                                        withContext(Dispatchers.IO) {
                                            val now = System.currentTimeMillis()
                                            UsageGuardRecordRepository.insertRequestWithGap(
                                                record = UsageGuardRecord(
                                                    appId = appId,
                                                    appName = appName,
                                                    tagNames = selectedTags,
                                                    reasonText = reason.trim(),
                                                    grantMode = grantMode,
                                                    requestedDurationMinutes = requestedDurationMinutes,
                                                    requestedAt = now,
                                                    grantedAt = now,
                                                    expiresAt = now + requestedDurationMinutes.toLong() * 60_000L,
                                                ),
                                                replacedAt = now,
                                            )
                                        }
                                    }
                                    withContext(Dispatchers.Main) {
                                        result.onSuccess {
                                            UsageGuardReviewWidget.refreshAll(applicationContext)
                                            UsageGuardEngine.onRequestGranted(appId)
                                            stopSelf()
                                        }.onFailure {
                                            isSubmitting = false
                                            submitError = app.getString(R.string.i18n_overlay_could_not_save_this_request_try_again_later)
                                        }
                                    }
                                }
                            }
                        },
                        onCancel = {
                            if (isSubmitting || !cancelHandled.compareAndSet(false, true)) return@UsageGuardRequestContent
                            val cancelAppId = appId
                            val cancelAppName = appName
                            if (cancelAppId.isNotBlank()) {
                                val cancelledAt = System.currentTimeMillis()
                                // Record resisted open separately without creating UsageGuardRecord
                                // or resetting the previous usage gap anchor.
                                appScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        SelfControlIntervalRepository.fromDb().recordIntercept(
                                            descriptor = SelfControlIntervalRepository.AttemptDescriptor(
                                                eventKey = SelfControlElapsedPolicy.usageGuardCancelledEventKey(cancelAppId),
                                                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                                                subjectId = cancelAppId,
                                                subjectLabel = cancelAppName.ifBlank { cancelAppId },
                                            ),
                                            occurredAt = cancelledAt,
                                        )
                                    }.onFailure { error ->
                                        LogUtils.d("usage guard cancel record failed", error::class.java.simpleName)
                                    }
                                }
                            }
                            A11yRuleEngine.performActionHome()
                            stopSelf()
                        },
                    )
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            USAGE_GUARD_REQUEST_OVERLAY_FLAGS,
            PixelFormat.OPAQUE,
        ).apply {
            coverDisplayEdges()
            softInputMode = USAGE_GUARD_REQUEST_OVERLAY_SOFT_INPUT_MODE
        }
        blurController.applyToParams(this, windowManager, params)
        layoutParams = params
        runCatching { windowManager.addView(view, params) }.onSuccess {
            blurController.attachListener(this, windowManager, { view }, { layoutParams })
        }.onFailure { error ->
            blurController.detach(windowManager)
            view?.let { runCatching { windowManager.removeViewImmediate(it) } }
            view = null
            layoutParams = null
            LogUtils.d("usage guard request overlay mount rejected", error::class.java.simpleName)
            UsageGuardEngine.onOverlayMountFailed("request", appId)
            stopSelf()
        }
        return view != null
    }

    private suspend fun addCustomTag(name: String, existing: List<UsageGuardTag>) {
        val normalized = name.trim()
        if (normalized.isBlank()) return
        val duplicated = existing.any { it.name.equals(normalized, ignoreCase = true) }
        if (duplicated) return
        DbSet.usageGuardTagDao.insert(
            UsageGuardTag(name = normalized, isPreset = false),
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        tickerJob?.cancel()
        blurController.detach(windowManager)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        layoutParams = null
        UsageGuardEngine.onRequestOverlayStopped(appId.ifBlank { null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun rememberImeAwareBringIntoViewModifier(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(isFocused, imeVisible) {
        if (isFocused) requester.bringIntoView()
    }
    return Modifier
        .bringIntoViewRequester(requester)
        .onFocusChanged { isFocused = it.isFocused }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsageGuardRequestContent(
    appId: String,
    appName: String,
    tags: List<UsageGuardTag>,
    grantMode: Int,
    minReasonLength: Int,
    elapsedState: SelfControlElapsedPolicy.ElapsedState,
    rhythmData: SelfControlIntervalRepository.UsageRequestOverlayData?,
    samples: List<SelfControlInsightWindowPolicy.IntervalSample>,
    insightAnchorAt: Long?,
    selectedWindow: SelfControlInsightWindowPolicy.Window,
    onWindowSelected: (SelfControlInsightWindowPolicy.Window) -> Unit,
    selectedMetric: SelfControlInsightWindowPolicy.Metric,
    onMetricSelected: (SelfControlInsightWindowPolicy.Metric) -> Unit,
    nowEpochMs: Long,
    supportsUsageRatio: Boolean,
    durationOptions: List<Int>,
    isWindowBlurActive: Boolean = false,
    onAddTag: (String, List<UsageGuardTag>) -> Unit,
    isSubmitting: Boolean,
    submitError: String?,
    onSubmit: (List<String>, String, Int) -> Unit,
    onCancel: () -> Unit,
) {
    var selectedTags by remember { mutableStateOf(setOf<String>()) }
    var reasonText by remember { mutableStateOf("") }
    var selectedDuration by remember(durationOptions) { mutableStateOf(durationOptions.firstOrNull() ?: 10) }
    var customMinutesText by remember { mutableStateOf("") }
    var newTagText by remember { mutableStateOf("") }
    var showAddTagEditor by remember { mutableStateOf(false) }
    var showCustomDuration by remember { mutableStateOf(false) }

    var reasonError by remember { mutableStateOf<String?>(null) }
    var durationError by remember { mutableStateOf<String?>(null) }
    var tagsError by remember { mutableStateOf<String?>(null) }
    val formScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current
    val a11y = LocalLiquidGlassAccessibility.current
    val cs = MaterialTheme.colorScheme

    val newTagInputModifier = rememberImeAwareBringIntoViewModifier()
    val reasonInputModifier = rememberImeAwareBringIntoViewModifier()
    val customDurationInputModifier = rememberImeAwareBringIntoViewModifier()

    val effectiveRequestedDurationMinutes = if (showCustomDuration) {
        customMinutesText.toIntOrNull()?.takeIf { it > 0 }
    } else {
        selectedDuration
    }
    val rhythmHistory = remember(
        rhythmData?.insightAnchorAt,
        rhythmData?.samples,
    ) {
        UsageRequestRhythmPresentation.historicalStats(
            data = rhythmData,
            fallbackNowEpochMs = nowEpochMs,
        )
    }
    val rhythmPresentation = UsageRequestRhythmPresentation.from(
        data = rhythmData,
        nowEpochMs = nowEpochMs,
        requestedDurationMinutes = effectiveRequestedDurationMinutes ?: 0,
        selectedWindow = selectedWindow,
        cachedHistory = rhythmHistory,
    )
    val reasonProgress = OverlayDesignPolicy.reasonProgress(
        reasonText = reasonText,
        minLength = minReasonLength,
    )
    val animatedReasonFraction by animateFloatAsState(
        targetValue = reasonProgress.fraction,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "reason_progress",
    )

    val isStrictMode = grantMode == UsageGuardPolicy.GRANT_MODE_STRICT
    val (modeBadgeBg, modeBadgeFg) = if (isStrictMode) {
        overlaySemanticWarningContainer()
    } else {
        cs.primaryContainer to cs.onPrimaryContainer
    }
    val inlineValidationHint = tagsError ?: reasonError ?: durationError

    LiquidGlassOverlayBackdrop(
        isWindowBlurActive = isWindowBlurActive,
        accentColor = if (isStrictMode) cs.secondary else cs.primary,
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(formScrollState)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LiquidGlassOverlayCard(maxWidth = 560.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Header: App Identity + Grant Mode Badge
                    OverlayAppIdentityHeader(
                        title = appName.ifBlank { app.getString(R.string.i18n_overlay_protected_app) },
                        badgeText = if (isStrictMode) app.getString(R.string.i18n_overlay_strict_mode) else app.getString(R.string.i18n_overlay_normal_mode),
                        appId = appId.takeIf { it.isNotBlank() },
                        fallbackIcon = PerfIcon.Mindful,
                        subtitle = if (isStrictMode) {
                            app.getString(R.string.i18n_overlay_usage_request_request_again_after_leaving)
                        } else {
                            app.getString(R.string.i18n_overlay_usage_request_you_can_return_before_time_expires)
                        },
                        badgeContainerColor = modeBadgeBg,
                        badgeContentColor = modeBadgeFg,
                        badgeIcon = if (isStrictMode) PerfIcon.Lock else PerfIcon.Schedule,
                    )

                    // Compact Elapsed Hero + Expandable 30-day Trend Card
                    SelfControlElapsedCard(
                        context = SelfControlElapsedPolicy.Context.USAGE_REQUEST,
                        state = elapsedState,
                        samples = samples,
                        insightAnchorAt = insightAnchorAt,
                        selectedWindow = selectedWindow,
                        onWindowSelected = onWindowSelected,
                        selectedMetric = selectedMetric,
                        onMetricSelected = onMetricSelected,
                        supportsUsageRatio = supportsUsageRatio,
                        currentReference = null,
                        nowEpochMs = nowEpochMs,
                        defaultInsightExpanded = false,
                    )

                    // Section 1: Purpose Tags
                    OverlayInsetPanel(
                        padding = 14.dp,
                        accentBorderColor = if (tagsError != null) cs.error.copy(alpha = 0.7f) else null,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(app.getString(R.string.i18n_overlay_choose_tags), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (selectedTags.isEmpty()) app.getString(R.string.i18n_overlay_required) else app.getString(R.string.i18n_overlay_selected, selectedTags.size.toString()),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selectedTags.isEmpty()) cs.onSurfaceVariant else cs.primary,
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                tags.forEach { tag ->
                                    LiquidGlassChip(
                                        label = tag.displayName,
                                        selected = selectedTags.contains(tag.name),
                                        enabled = !isSubmitting,
                                        onClick = {
                                            tagsError = null
                                            selectedTags = if (selectedTags.contains(tag.name)) {
                                                selectedTags - tag.name
                                            } else {
                                                selectedTags + tag.name
                                            }
                                        },
                                    )
                                }
                                LiquidGlassChip(
                                    label = if (showAddTagEditor) app.getString(R.string.i18n_overlay_collapse) else app.getString(R.string.i18n_overlay_new_tag),
                                    selected = showAddTagEditor,
                                    enabled = !isSubmitting,
                                    leadingIcon = {
                                        PerfIcon(
                                            imageVector = if (showAddTagEditor) PerfIcon.Close else PerfIcon.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    onClick = { showAddTagEditor = !showAddTagEditor },
                                )
                            }

                            AnimatedVisibility(visible = showAddTagEditor) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LiquidGlassTextField(
                                        value = newTagText,
                                        onValueChange = { newTagText = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(newTagInputModifier),
                                        label = { Text(app.getString(R.string.i18n_overlay_add_tag)) },
                                        singleLine = true,
                                        enabled = !isSubmitting,
                                    )
                                    LiquidGlassButton(
                                        enabled = !isSubmitting && newTagText.isNotBlank(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                        onClick = {
                                            val canonical = OverlayDesignPolicy.resolveCanonicalTagName(
                                                rawInput = newTagText,
                                                existingTagNames = tags.map { it.name },
                                            ) ?: return@LiquidGlassButton
                                            onAddTag(canonical, tags)
                                            selectedTags = selectedTags + canonical
                                            tagsError = null
                                            newTagText = ""
                                            showAddTagEditor = false
                                        },
                                    ) {
                                        Text(app.getString(R.string.i18n_overlay_add))
                                    }
                                }
                            }

                            tagsError?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                            }
                        }
                    }

                    // Section 2: Reason Input with Live Character Progress
                    OverlayInsetPanel(
                        padding = 14.dp,
                        accentBorderColor = if (reasonError != null) cs.error.copy(alpha = 0.7f) else null,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(app.getString(R.string.i18n_overlay_why_open_this_app), style = MaterialTheme.typography.titleSmall)
                                val (statusBg, statusFg) = if (reasonProgress.satisfied) {
                                    overlaySemanticPositiveContainer()
                                } else {
                                    cs.surfaceContainerHighest to cs.onSurfaceVariant
                                }
                                OverlayStatusPill(
                                    text = if (reasonProgress.satisfied) {
                                        app.getString(R.string.i18n_overlay_characters_requirement_met, reasonProgress.trimmedLength.toString())
                                    } else {
                                        app.getString(R.string.i18n_overlay_characters_still_needed, reasonProgress.remaining.toString())
                                    },
                                    containerColor = statusBg,
                                    contentColor = statusFg,
                                    leadingIcon = if (reasonProgress.satisfied) PerfIcon.Check else null,
                                )
                            }

                            LiquidGlassTextField(
                                value = reasonText,
                                onValueChange = {
                                    reasonError = null
                                    reasonText = it
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(reasonInputModifier),
                                label = { Text(app.getString(R.string.i18n_overlay_request_reason)) },
                                placeholder = { Text(app.getString(R.string.i18n_overlay_describe_what_you_want_to_do)) },
                                isError = reasonError != null,
                                singleLine = false,
                                minLines = 3,
                                enabled = !isSubmitting,
                            )

                            // Subtle live completion progress bar
                            if (minReasonLength > 0) {
                                val completionTint = if (reasonProgress.satisfied) overlaySemanticPositiveColor() else cs.primary
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(cs.surfaceContainerHighest)
                                        .drawBehind {
                                            val width = size.width * animatedReasonFraction.coerceIn(0f, 1f)
                                            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                                            val radius = minOf(width, size.height) / 2f
                                            drawRoundRect(completionTint, Offset(left, 0f), Size(width, size.height), CornerRadius(radius))
                                        },
                                )
                            }

                            reasonError?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                            }
                        }
                    }

                    // Section 3: Duration Picker + Inline Custom Input + Live Rhythm Feedback
                    OverlayInsetPanel(
                        padding = 14.dp,
                        accentBorderColor = if (durationError != null) cs.error.copy(alpha = 0.7f) else null,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(app.getString(R.string.i18n_overlay_requested_time), style = MaterialTheme.typography.titleSmall)
                                effectiveRequestedDurationMinutes?.let { minutes ->
                                    Text(
                                        text = app.getString(R.string.i18n_overlay_min, minutes.toString()),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = cs.primary,
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                durationOptions.forEach { minutes ->
                                    LiquidGlassChip(
                                        label = app.getString(R.string.i18n_overlay_duration_minutes_compact, minutes.toString()),
                                        selected = selectedDuration == minutes && !showCustomDuration,
                                        enabled = !isSubmitting,
                                        onClick = {
                                            durationError = null
                                            selectedDuration = minutes
                                            customMinutesText = ""
                                            showCustomDuration = false
                                        },
                                    )
                                }
                                LiquidGlassChip(
                                    label = app.getString(R.string.i18n_overlay_custom),
                                    selected = showCustomDuration,
                                    enabled = !isSubmitting,
                                    leadingIcon = {
                                        PerfIcon(
                                            imageVector = PerfIcon.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                    onClick = {
                                        durationError = null
                                        showCustomDuration = !showCustomDuration
                                    },
                                )
                            }

                            AnimatedVisibility(visible = showCustomDuration) {
                                LiquidGlassTextField(
                                    value = customMinutesText,
                                    onValueChange = {
                                        durationError = null
                                        customMinutesText = OverlayDesignPolicy.sanitizeCustomMinutesInput(it)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(customDurationInputModifier),
                                    label = { Text(app.getString(R.string.i18n_overlay_custom_duration_minutes)) },
                                    placeholder = { Text(app.getString(R.string.i18n_overlay_for_example_15)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    isError = durationError != null,
                                    enabled = !isSubmitting,
                                )
                            }

                            durationError?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                            }
                        }
                    }

                    // Live Rhythm Ratio Feedback
                    UsageDurationRatioFeedback(
                        presentation = rhythmPresentation,
                    )

                    // Inline validation or submission error banner near the submit button
                    (submitError ?: inlineValidationHint)?.let { errorMessage ->
                        OverlayStatusPill(
                            text = errorMessage,
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer,
                            leadingIcon = PerfIcon.WarningAmber,
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Action Buttons
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LiquidGlassButton(
                            enabled = !isSubmitting,
                            onClick = {
                                val requestedDurationMinutes = if (showCustomDuration) {
                                    customMinutesText.toIntOrNull() ?: 0
                                } else {
                                    selectedDuration
                                }
                                val validation = UsageGuardPolicy.validateRequest(
                                    selectedTags = selectedTags.toList(),
                                    reason = reasonText,
                                    minReasonLength = minReasonLength,
                                    requestedDurationMinutes = requestedDurationMinutes,
                                )
                                tagsError = validation.tagsError
                                reasonError = validation.reasonError
                                durationError = validation.durationError
                                if (validation.accepted) {
                                    onSubmit(selectedTags.toList(), reasonText, requestedDurationMinutes)
                                } else {
                                    LiquidGlassHaptics.reject(view)
                                    if (validation.tagsError != null) {
                                        coroutineScope.launch {
                                            formScrollState.animateScrollTo(0)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            if (isSubmitting) {
                                Text(app.getString(R.string.i18n_overlay_saving))
                            } else {
                                Text(app.getString(R.string.i18n_overlay_start_using_app))
                            }
                        }

                        LiquidGlassTonalButton(
                            enabled = !isSubmitting,
                            onClick = onCancel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            Text(app.getString(R.string.i18n_overlay_cancel))
                        }
                    }
                }
            }
        }
    }
}
