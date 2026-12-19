package io.github.wskeei.swipegap.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One mounted overlay. Button, timer and foreground callbacks all run on the main thread. */
internal class AppBlockerExit(
    private val scope: CoroutineScope,
    private val blockedApp: String,
    private val foregroundApps: Flow<String>,
    private val currentApp: () -> String,
    private val launcherApp: () -> String,
    private val performHome: () -> Boolean,
    private val dismiss: () -> Unit,
) {
    private var pendingHome: Job? = null
    private var dismissed = false
    private var homeAccepted = false

    fun prepare(currentApp: String): Boolean {
        if (currentApp != blockedApp || dismissed) return false
        if (!homeAccepted) homeAccepted = performHome()
        if (!homeAccepted) observeManualHome()
        return homeAccepted
    }

    fun request(): Boolean {
        if (dismissed) return true
        if ((homeAccepted && currentApp() != blockedApp) || performHome()) {
            pendingHome?.cancel()
            finish()
            return true
        }
        observeManualHome()
        return false
    }

    private fun observeManualHome() {
        // The user can still press system Home. Ignore the replayed foreground
        // snapshot: only a new launcher event after rejection may close the overlay.
        if (pendingHome == null) {
            pendingHome = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                foregroundApps.drop(1).first { appId ->
                    appId.isNotBlank() && appId != blockedApp && appId == launcherApp()
                }
                finish()
            }
        }
    }

    private fun finish() {
        if (dismissed) return
        dismissed = true
        dismiss()
    }
}
