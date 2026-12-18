package io.github.wskeei.swipegap.service

import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.util.LogUtils

class UsageGuardTimeoutOverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null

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
                    UsageGuardTimeoutScreen(
                        reasonText = reasonText,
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
                WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.OPAQUE,
        ).apply { coverDisplayEdges() }

        runCatching { windowManager.addView(view, params) }.onFailure { error ->
            view?.let { runCatching { windowManager.removeViewImmediate(it) } }
            view = null
            LogUtils.d("usage guard timeout overlay mount rejected", error::class.java.simpleName)
            UsageGuardEngine.onOverlayMountFailed("timeout", appId)
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        UsageGuardEngine.onTimeoutOverlayStopped(appId.ifBlank { null })
    }
}

@Composable
private fun UsageGuardTimeoutScreen(
    reasonText: String,
    onGoHome: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BlockingOverlayHeader(label = "本次申请", title = "时间已到", detail = reasonText)
            Button(
                onClick = onGoHome,
                modifier = Modifier.padding(top = 24.dp).fillMaxWidth(),
            ) {
                Text("回到桌面")
            }
        }
    }
}
