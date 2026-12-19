package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.notif.StopServiceReceiver
import io.github.wskeei.swipegap.notif.buttonNotif
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.util.SnapshotExt
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.startForegroundServiceByClass
import io.github.wskeei.swipegap.util.stopServiceByClass

class ButtonService : OverlayWindowService(
    positionKey = "button"
) {
    override fun onClickView() = appScope.launchTry {
        SnapshotExt.captureSnapshot()
    }.let { }

    override fun onLongClickView() = stopSelf()

    @Composable
    override fun ComposeContent() {
        val alpha = 0.75f
        PerfIcon(
            imageVector = PerfIcon.CenterFocusWeak,
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = alpha))
                .size(40.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = alpha),
        )
    }

    init {
        useAliveFlow(isRunning)
        useAliveToast(app.getString(R.string.i18n_overlay_snapshot_button_service))
        onCreated { buttonNotif.notifyService() }
        StopServiceReceiver.autoRegister()
    }

    companion object {
        val isRunning = MutableStateFlow(false)
        fun start() {
            if (!canDrawOverlaysState.checkOrToast()) return
            startForegroundServiceByClass(ButtonService::class)
        }

        fun stop() = stopServiceByClass(ButtonService::class)
    }
}