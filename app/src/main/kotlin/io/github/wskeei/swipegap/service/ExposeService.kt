package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.R
import android.app.Service
import android.content.Intent
import android.os.Binder
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.notif.exposeNotif
import io.github.wskeei.swipegap.syncFixState
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.SnapshotExt
import io.github.wskeei.swipegap.util.componentName
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.runMainPost
import io.github.wskeei.swipegap.util.shFolder
import io.github.wskeei.swipegap.util.toast

class ExposeService : Service() {
    override fun onBind(intent: Intent?): Binder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        appScope.launchTry {
            try {
                handleIntent(intent)
            } finally {
                runMainPost(1000) { stopSelf() }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    suspend fun handleIntent(intent: Intent?) {
        val expose = intent?.getIntExtra("expose", 0) ?: 0
        val data = intent?.getStringExtra("data")
        LogUtils.d("ExposeService::handleIntent", expose, data)
        when (expose) {
            -1 -> StatusService.autoStart()
            0 -> SnapshotExt.captureSnapshot()
            1 -> {
                toast(app.getString(R.string.i18n_overlay_action_completed), forced = true)
                syncFixState()
            }

            else -> {
                toast(app.getString(R.string.i18n_overlay_unknown_call_expose_data, expose.toString(), data), forced = true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        exposeNotif.notifyService()
    }

    companion object {
        fun initCommandFile() {
            val commandText = template
                .replace("{service}", ExposeService::class.componentName.flattenToShortString())
            shFolder.resolve("expose.sh").writeText(commandText)
        }

        fun exposeIntent(expose: Int, data: String? = null): Intent {
            return Intent(app, ExposeService::class.java).apply {
                putExtra("expose", expose)
                if (data != null) {
                    putExtra("data", data)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}

private const val template = $$"""set -euo pipefail
echo '> start expose.sh'
p=''
if [ -n "${1:-}" ]; then
  p+=" --ei expose $1"
fi
if [ -n "${2:-}" ]; then
  p+=" --es data $2"
fi
am start-foreground-service -n {service} $p
echo '> expose.sh end'
"""