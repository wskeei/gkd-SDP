package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Action
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Configuration
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Facts
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Problem
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Status
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeOverviewPolicyTest {
    private val off = Facts(
        issue = Issue.RuntimeUnavailable,
        useA11yBranch = true,
        serviceRunning = false,
        a11yEnabled = false,
        writeSecureSettings = false,
        shizukuGranted = false,
        paused = false,
        focusActive = false,
        overlayAllowed = true,
        appOpsRestricted = false,
        a11yAccessBlocked = false,
        notificationFailed = false,
        subscriptionFailed = false,
    )

    @Test
    fun ordersRuntimeBeforeFocusAndConfiguration() {
        val automation = off.copy(useA11yBranch = false, a11yAccessBlocked = true)
        val ready = off.copy(issue = Issue.None, serviceRunning = true)
        listOf(
            Triple(off.copy(issue = null), Status.Checking, Action.Details),
            Triple(off.copy(issue = Issue.Switching, paused = true), Status.Switching, Action.Wait),
            Triple(off.copy(paused = true), Status.Paused, Action.Details),
            Triple(off.copy(a11yAccessBlocked = true), Status.Restricted, Action.AppOps),
            Triple(off, Status.AuthorizeAccessibility, Action.EnableService),
            Triple(off.copy(a11yEnabled = true), Status.RepairAccessibility, Action.EnableService),
            Triple(off.copy(writeSecureSettings = true), Status.StartAccessibility, Action.EnableService),
            Triple(automation, Status.AuthorizeAutomation, Action.EnableService),
            Triple(automation.copy(shizukuGranted = true), Status.StartAutomation, Action.EnableService),
            Triple(automation.copy(serviceRunning = true), Status.Disconnected, Action.Details),
            Triple(ready.copy(issue = Issue.OverlayPermissionMissing, overlayAllowed = false,
                focusActive = true), Status.OverlayMissing, Action.OverlaySettings),
            Triple(ready.copy(focusActive = true, configuration = Configuration.Empty), Status.Focusing, Action.Focus),
            Triple(ready.copy(configuration = Configuration.Empty), Status.FirstRule, Action.PauseTab),
            Triple(ready.copy(configuration = Configuration.Configured), Status.Ready, Action.Focus),
            Triple(ready, Status.Ready, Action.Focus),
        ).forEach { (input, status, action) ->
            val result = HomeOverviewPolicy.evaluate(input)
            assertEquals(status, result.status)
            assertEquals(action, result.action)
        }
    }

    @Test
    fun deniedOsNotificationsDoNotLeadToThePersistentServiceSwitch() {
        // Notifications can be disabled in OS settings on every supported Android version.
        val denied = off.copy(notificationPermissionDenied = true)
        assertEquals(emptyList<Problem>(), HomeOverviewPolicy.evaluate(denied).otherProblems)
        assertEquals(
            listOf(Problem.NotificationPermission),
            HomeOverviewPolicy.evaluate(denied.copy(notificationFailed = true)).otherProblems,
        )
        assertEquals(
            listOf(Problem.Notification),
            HomeOverviewPolicy.evaluate(off.copy(notificationFailed = true)).otherProblems,
        )
    }

    @Test
    fun switchingKeepsFocusAndOutstandingIssues() {
        val input = off.copy(
            issue = Issue.Switching, focusActive = true, overlayAllowed = false,
            appOpsRestricted = true, notificationFailed = true, subscriptionFailed = true,
        )
        val result = HomeOverviewPolicy.evaluate(input)
        assertEquals(true, result.showCurrentFocus)
        assertEquals(Action.Wait, result.action)
        assertEquals(Problem.entries.toSet() - Problem.NotificationPermission, result.otherProblems.toSet())
    }
}
