package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue

internal object HomeOverviewPolicy {
    enum class Configuration { Unknown, Empty, Configured }
    enum class Status {
        Checking, Switching, Restricted, Paused, AuthorizeAccessibility, RepairAccessibility,
        StartAccessibility, AuthorizeAutomation, StartAutomation, Disconnected,
        OverlayMissing, Focusing, FirstRule, Ready,
    }

    enum class Action { Details, Wait, AppOps, EnableService, OverlaySettings, Focus, PauseTab }
    enum class Problem { AppOps, Notification, NotificationPermission, Subscription, Overlay }

    data class Facts(
        val issue: Issue?,
        val useA11yBranch: Boolean,
        val serviceRunning: Boolean,
        val a11yEnabled: Boolean,
        val writeSecureSettings: Boolean,
        val shizukuGranted: Boolean,
        val paused: Boolean,
        val focusActive: Boolean,
        val overlayAllowed: Boolean,
        val appOpsRestricted: Boolean,
        val a11yAccessBlocked: Boolean,
        val notificationFailed: Boolean,
        val subscriptionFailed: Boolean,
        val configuration: Configuration = Configuration.Unknown,
        val notificationPermissionDenied: Boolean = false,
    )

    data class Decision(
        val status: Status,
        val action: Action,
        val showCurrentFocus: Boolean,
        val otherProblems: List<Problem>,
    )

    fun evaluate(facts: Facts): Decision = with(facts) {
        val status = when (issue) {
            null -> Status.Checking
            Issue.Switching -> Status.Switching
            Issue.RuntimeUnavailable -> when {
                serviceRunning -> Status.Disconnected
                paused -> Status.Paused
                useA11yBranch && a11yAccessBlocked -> Status.Restricted
                useA11yBranch && a11yEnabled -> Status.RepairAccessibility
                useA11yBranch && !writeSecureSettings -> Status.AuthorizeAccessibility
                useA11yBranch -> Status.StartAccessibility
                !shizukuGranted -> Status.AuthorizeAutomation
                else -> Status.StartAutomation
            }
            Issue.OverlayPermissionMissing -> Status.OverlayMissing
            Issue.None -> when {
                focusActive -> Status.Focusing
                configuration == Configuration.Empty -> Status.FirstRule
                else -> Status.Ready
            }
        }
        val action = when (status) {
            Status.Switching -> Action.Wait
            Status.Checking, Status.Paused, Status.Disconnected -> Action.Details
            Status.Restricted -> Action.AppOps
            Status.AuthorizeAccessibility, Status.RepairAccessibility, Status.StartAccessibility,
            Status.AuthorizeAutomation, Status.StartAutomation -> Action.EnableService
            Status.OverlayMissing -> Action.OverlaySettings
            Status.FirstRule -> Action.PauseTab
            Status.Ready, Status.Focusing -> Action.Focus
        }
        Decision(status, action, focusActive && action != Action.Focus, buildList {
            if ((appOpsRestricted || a11yAccessBlocked) && status != Status.Restricted) add(Problem.AppOps)
            if (issue != null && !overlayAllowed && status != Status.OverlayMissing) add(Problem.Overlay)
            if (notificationFailed) add(if (notificationPermissionDenied) Problem.NotificationPermission else Problem.Notification)
            if (subscriptionFailed) add(Problem.Subscription)
        })
    }
}
