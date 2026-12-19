package io.github.wskeei.swipegap.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBlockerExitTest {
    private val foreground = MutableStateFlow("blocked")
    private var accepted = false
    private var attempts = 0
    private var dismissals = 0

    private fun exit(scope: CoroutineScope) = AppBlockerExit(
        scope = scope,
        blockedApp = "blocked",
        foregroundApps = foreground,
        currentApp = { foreground.value },
        launcherApp = { "launcher" },
        performHome = { attempts++; accepted },
        dismiss = { dismissals++ },
    )

    @Test
    fun manualHomeAfterRejectedPreparationDismissesBeforeTimerWithoutRetry() = runBlocking {
        val exit = exit(this)
        assertFalse(exit.prepare("blocked"))
        for (appId in listOf("ime", "system.ui", "blocked")) {
            foreground.value = appId
            yield()
            assertEquals(0, dismissals)
        }
        foreground.value = "launcher"
        yield()
        assertEquals(1, dismissals)
        assertEquals(0, foreground.subscriptionCount.value)
        assertTrue(exit.request())
        assertEquals(1, attempts)
    }

    @Test
    fun acceptedExitDismissesOnceEvenIfTheTimerAlsoFires() = runBlocking {
        val exit = exit(this)
        accepted = true
        assertTrue(exit.request())
        assertTrue(exit.request())
        assertEquals(1, attempts)
        assertEquals(1, dismissals)
        assertEquals(0, foreground.subscriptionCount.value)
    }

    @Test
    fun rejectedExitKeepsOverlayAndSuccessfulRetryCancelsTheObserver() = runBlocking {
        val exit = exit(this)
        assertFalse(exit.request())
        assertFalse(exit.request())
        assertEquals(1, foreground.subscriptionCount.value)
        assertEquals(0, dismissals)
        accepted = true
        assertTrue(exit.request())
        foreground.value = "launcher"
        yield()
        assertEquals(0, foreground.subscriptionCount.value)
        assertEquals(1, dismissals)
    }

    @Test
    fun destroyingTheServiceCancelsPendingHome() = runBlocking {
        val service = Job()
        val exit = exit(CoroutineScope(coroutineContext + service))
        assertFalse(exit.request())
        service.cancelAndJoin()
        foreground.value = "launcher"
        assertEquals(0, foreground.subscriptionCount.value)
        assertEquals(0, dismissals)
    }

    @Test
    fun onlyANewLauncherEventConfirmsManualHomeAfterRejection() = runBlocking {
        foreground.value = "launcher"
        val exit = exit(this)
        assertFalse(exit.request())
        for (appId in listOf("", "overlay", "ime", "system.ui", "blocked")) {
            foreground.value = appId
            yield()
            assertEquals(0, dismissals)
        }
        foreground.value = "launcher"
        yield()
        assertEquals(1, dismissals)
        assertEquals(0, foreground.subscriptionCount.value)
        assertTrue(exit.request())
        assertEquals(1, attempts)
    }

    @Test
    fun sendsHomeBeforeMountAndAcknowledgesWithoutSendingItTwice() = runBlocking {
        val exit = exit(this)
        accepted = true
        assertTrue(exit.prepare("blocked"))
        assertEquals(1, attempts)
        assertEquals(0, dismissals)
        foreground.value = "launcher"
        assertTrue(exit.request())
        assertEquals(1, attempts)
        assertEquals(1, dismissals)
    }

    @Test
    fun staleLaunchCannotSendHomeAndRejectedPreparationCanRetry() = runBlocking {
        val exit = exit(this)
        assertFalse(exit.prepare("other"))
        assertEquals(0, attempts)
        assertFalse(exit.prepare("blocked"))
        assertEquals(1, attempts)
        assertEquals(0, dismissals)
        accepted = true
        assertTrue(exit.request())
        assertEquals(2, attempts)
    }

    @Test
    fun reopeningBlockedAppBehindMessageRequiresAnotherHome() = runBlocking {
        val exit = exit(this)
        accepted = true
        assertTrue(exit.prepare("blocked"))
        foreground.value = "launcher"
        foreground.value = "blocked"
        accepted = false
        assertFalse(exit.request())
        assertEquals(2, attempts)
        assertEquals(0, dismissals)
        foreground.value = "launcher"
        yield()
        assertEquals(1, dismissals)
    }
}
