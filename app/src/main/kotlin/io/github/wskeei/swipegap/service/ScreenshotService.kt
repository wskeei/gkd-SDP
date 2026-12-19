package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.R
import android.app.Service
import android.content.Intent
import coil3.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.notif.StopServiceReceiver
import io.github.wskeei.swipegap.notif.screenshotNotif
import io.github.wskeei.swipegap.util.DefaultSimpleLifeImpl
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.OnSimpleLife
import io.github.wskeei.swipegap.util.ScreenshotUtil
import io.github.wskeei.swipegap.util.componentName
import io.github.wskeei.swipegap.util.stopServiceByClass

class ScreenshotService : Service(), OnSimpleLife by DefaultSimpleLifeImpl() {
    override fun onBind(intent: Intent?) = null
    override fun onCreate() = onCreated()
    override fun onDestroy() = onDestroyed()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            return super.onStartCommand(intent, flags, startId)
        } finally {
            intent?.let {
                screenshotUtil?.destroy()
                screenshotUtil = ScreenshotUtil(this, intent)
                LogUtils.d("screenshot restart")
            }
        }
    }

    private var screenshotUtil: ScreenshotUtil? = null

    init {
        useLogLifecycle()
        useAliveFlow(isRunning)
        useAliveToast(app.getString(R.string.i18n_overlay_screen_capture_service))
        StopServiceReceiver.autoRegister()
        onCreated { screenshotNotif.notifyService() }
        onCreated { instance = this }
        onDestroyed {
            screenshotUtil?.destroy()
            instance = null
        }
    }

    companion object {
        private var instance: ScreenshotService? = null
        val isRunning = MutableStateFlow(false)
        suspend fun screenshot(): Bitmap? {
            if (!isRunning.value) return null
            return withTimeoutOrNull(5_000) {
                instance?.screenshotUtil?.execute()
            }
        }

        fun start(intent: Intent) {
            intent.component = ScreenshotService::class.componentName
            app.startForegroundService(intent)
        }

        fun stop() = stopServiceByClass(ScreenshotService::class)
    }
}