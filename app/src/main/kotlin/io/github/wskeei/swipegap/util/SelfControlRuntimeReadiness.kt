package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

object SelfControlRuntimeReadiness {
    enum class Issue {
        None,
        Switching,
        RuntimeUnavailable,
        OverlayPermissionMissing,
    }

    data class Status(
        val mode: AutomatorModeOption?,
        val modeLabel: String,
        val connected: Boolean,
        val overlayPermission: Boolean,
        val ready: Boolean,
        val issue: Issue,
    )

    fun evaluate(
        mode: AutomatorModeOption?,
        connected: Boolean,
        switching: Boolean,
        overlayPermission: Boolean,
    ): Status {
        val issue = when {
            switching -> Issue.Switching
            !connected || mode == null -> Issue.RuntimeUnavailable
            !overlayPermission -> Issue.OverlayPermissionMissing
            else -> Issue.None
        }
        return Status(
            mode = mode,
            modeLabel = mode?.label ?: localizedCoreText(R.string.i18n_core_not_selected),
            connected = connected,
            overlayPermission = overlayPermission,
            ready = issue == Issue.None,
            issue = issue,
        )
    }
}
