package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.SnapshotExt
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.toast

class SnapshotTileService() : BaseTileService() {
    override val activeFlow = MutableStateFlow(false)

    init {
        onTileClicked { execSnapshot() }
    }
}

private fun execSnapshot() {
    LogUtils.d("SnapshotTileService::onClick")
    val service = A11yRuleEngine.instance
    if (service == null) {
        A11yRuleEngine.performActionBack()
        toast(app.getString(R.string.i18n_overlay_service_disconnected), forced = true)
        return
    }
    appScope.launchTry(Dispatchers.IO) {
        val oldAppId = service.safeActiveWindowAppId

        if (oldAppId == null) {
            A11yRuleEngine.performActionBack()
            toast(app.getString(R.string.i18n_overlay_could_not_get_the_root_accessibility_node), forced = true)
            return@launchTry
        }

        val startTime = System.currentTimeMillis()
        fun timeout(): Boolean {
            return System.currentTimeMillis() - startTime > 3000L
        }

        var ok = false
        while (isActive) {
            val latestAppId = service.safeActiveWindowAppId
            if (latestAppId == null) {
                // https://github.com/gkd-kit/gkd/issues/713
                delay(250)
                if (timeout()) {
                    toast(app.getString(R.string.i18n_overlay_this_app_provides_no_accessibility_information_capture_fai), forced = true)
                    break
                }
            } else if (latestAppId != oldAppId) {
                ok = true
                LogUtils.d("SnapshotTileService::eventExecutor.execute")
                appScope.launchTry { SnapshotExt.captureSnapshot(forcedCropStatusBar = true) }
                break
            } else {
                A11yRuleEngine.performActionBack()
                delay(500)
                if (timeout()) {
                    toast(app.getString(R.string.i18n_overlay_no_screen_change_detected_capture_failed), forced = true)
                    break
                }
            }
        }
        if (!ok) {
            A11yRuleEngine.performActionBack()
        }
    }
}
