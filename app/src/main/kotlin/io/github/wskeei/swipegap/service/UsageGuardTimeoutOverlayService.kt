package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.a11y.UsageGuardEngine
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.util.LogUtils

class UsageGuardTimeoutOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val blurController = LiquidGlassOverlayBlurController()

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
        showOverlay()
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        if (view != null) return

        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@UsageGuardTimeoutOverlayService)
            setViewTreeSavedStateRegistryOwner(this@UsageGuardTimeoutOverlayService)
            setContent {
                AppTheme {
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    UsageGuardTimeoutScreen(
                        reasonText = reasonText,
                        isWindowBlurActive = isWindowBlurActive,
                        onGoHome = {
                            lifecycleScope.launch(Dispatchers.IO) {
                                UsageGuardEngine.markRecordHomeButton(recordId)
                                A11yRuleEngine.performActionHome()
                                stopSelf()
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
            PixelFormat.TRANSLUCENT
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
    reasonText: String,
    isWindowBlurActive: Boolean = false,
    onGoHome: () -> Unit,
) {
    LiquidGlassOverlayBackdrop(isWindowBlurActive = isWindowBlurActive) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LiquidGlassOverlayCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "时间已到",
                        style = MaterialTheme.typography.displaySmall,
                    )
                    Text(
                        text = reasonText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 14.dp, bottom = 28.dp),
                    )
                    LiquidGlassButton(
                        onClick = onGoHome,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("回到桌面")
                    }
                }
            }
        }
    }
}
