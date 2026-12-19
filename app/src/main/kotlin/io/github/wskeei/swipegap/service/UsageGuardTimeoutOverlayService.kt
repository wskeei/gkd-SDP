package io.github.wskeei.swipegap.service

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.a11y.UsageGuardEngine
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.OverlayAppIdentityHeader
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.appInfoMapFlow

class UsageGuardTimeoutOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val blurController = LiquidGlassOverlayBlurController()
    private val goHomeHandled = AtomicBoolean(false)

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    private var appId: String = ""
    private var recordId: Long = 0L
    private var reasonText: String = ""

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (view != null) return START_NOT_STICKY
        appId = intent?.getStringExtra("appId").orEmpty()
        recordId = intent?.getLongExtra("recordId", 0L) ?: 0L
        reasonText = intent?.getStringExtra("reasonText").orEmpty()
        goHomeHandled.set(false)
        showOverlay()
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        if (view != null) return

        val resolvedAppName = appInfoMapFlow.value[appId]?.name?.takeIf { it.isNotBlank() } ?: appId
        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@UsageGuardTimeoutOverlayService)
            setViewTreeSavedStateRegistryOwner(this@UsageGuardTimeoutOverlayService)
            setContent {
                AppTheme {
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    UsageGuardTimeoutScreen(
                        appId = appId,
                        appName = resolvedAppName,
                        reasonText = reasonText,
                        isWindowBlurActive = isWindowBlurActive,
                        onGoHome = {
                            if (!goHomeHandled.compareAndSet(false, true)) return@UsageGuardTimeoutScreen
                            val targetRecordId = recordId
                            // Persist on appScope so stopSelf() cannot cancel the DB write.
                            appScope.launch(Dispatchers.IO) {
                                runCatching { UsageGuardEngine.markRecordHomeButton(targetRecordId) }
                                withContext(Dispatchers.Main) {
                                    A11yRuleEngine.performActionHome()
                                    stopSelf()
                                }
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
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT,
        )
        blurController.applyToParams(this, windowManager, params)
        layoutParams = params
        runCatching {
            windowManager.addView(view, params)
            blurController.attachListener(this, windowManager, { view }, { layoutParams })
        }.onFailure { error ->
            blurController.detach(windowManager)
            view?.let { runCatching { windowManager.removeViewImmediate(it) } }
            view = null
            layoutParams = null
            LogUtils.d("usage guard timeout overlay mount rejected", error::class.java.simpleName)
            UsageGuardEngine.onOverlayMountFailed("timeout", appId)
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        blurController.detach(windowManager)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        layoutParams = null
        UsageGuardEngine.onTimeoutOverlayStopped(appId.ifBlank { null })
    }
}

@Composable
private fun UsageGuardTimeoutScreen(
    appId: String,
    appName: String,
    reasonText: String,
    isWindowBlurActive: Boolean = false,
    onGoHome: () -> Unit,
) {
    val (badgeBg, badgeFg) = overlaySemanticWarningContainer()
    val trimmedReason = reasonText.trim()

    LiquidGlassOverlayBackdrop(
        isWindowBlurActive = isWindowBlurActive,
        accentColor = overlaySemanticWarningColor(),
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
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    OverlayAppIdentityHeader(
                        title = appName.ifBlank { "本次使用" },
                        badgeText = "时间已到",
                        appId = appId.takeIf { it.isNotBlank() },
                        fallbackIcon = PerfIcon.Schedule,
                        subtitle = "申请的使用时段已结束",
                        badgeContainerColor = badgeBg,
                        badgeContentColor = badgeFg,
                        badgeIcon = PerfIcon.Schedule,
                    )

                    Text(
                        text = "时间已到，先告一段落",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    if (trimmedReason.isNotEmpty()) {
                        OverlayInsetPanel(padding = 14.dp) {
                            Text(
                                text = "本次申请理由",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = trimmedReason,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    LiquidGlassButton(
                        onClick = onGoHome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Text("回到桌面")
                    }
                }
            }
        }
    }
}
