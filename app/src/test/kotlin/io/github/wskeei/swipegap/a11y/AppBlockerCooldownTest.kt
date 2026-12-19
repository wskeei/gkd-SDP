package io.github.wskeei.swipegap.a11y

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppBlockerCooldownTest {
    private var now = 0L
    private val cooldown = AppBlockerCooldown { now }

    @Test
    fun confirmedLeaveAndFastReentryAreTwoVisits() {
        cooldown.onLaunchAccepted(checkNotNull(cooldown.onForeground("blocked")))
        now = 200L
        cooldown.onForeground("launcher")
        now = 400L
        val reentry = checkNotNull(cooldown.onForeground("blocked"))
        cooldown.onLaunchAccepted(reentry)
        assertNull(cooldown.onForeground("blocked"))
    }

    @Test
    fun sameAppRechecksDoNotExtendTheTwoSecondsFromAcceptance() {
        val visit = checkNotNull(cooldown.onForeground("blocked"))
        now = 50L
        cooldown.onLaunchAccepted(visit)
        assertNull(cooldown.onForeground("blocked"))
        now = 2_049L
        assertNull(cooldown.onForeground("blocked"))
        now = 2_050L
        assertNotNull(cooldown.onForeground("blocked"))
    }

    @Test
    fun withoutAnAcceptedLaunchTheSameAppCanBeReevaluatedImmediately() {
        assertNotNull(cooldown.onForeground("blocked"))
        assertNotNull(cooldown.onForeground("blocked"))
    }

    @Test
    fun aLateAcceptanceCannotCoolDownAnotherVisitToTheSameApp() {
        val old = checkNotNull(cooldown.onForeground("blocked"))
        cooldown.onForeground("other")
        cooldown.onForeground("blocked")
        cooldown.onLaunchAccepted(old)
        assertNotNull(cooldown.onForeground("blocked"))
    }

    @Test
    fun mountFailureClearsCooldownEvenWhenAcceptanceArrivesLate() {
        val visit = checkNotNull(cooldown.onForeground("blocked"))
        cooldown.onLaunchAccepted(visit)
        cooldown.clear()
        assertNotNull(cooldown.onForeground("blocked"))
        cooldown.onLaunchAccepted(visit)
        assertNotNull(cooldown.onForeground("blocked"))
    }

    @Test
    fun anUnknownForegroundDoesNotConfirmLeaving() {
        cooldown.onLaunchAccepted(checkNotNull(cooldown.onForeground("blocked")))
        cooldown.onForeground("")
        assertNull(cooldown.onForeground("blocked"))
    }

    @Test
    fun aBackwardsClockCannotExtendTheCooldown() {
        now = 10_000L
        cooldown.onLaunchAccepted(checkNotNull(cooldown.onForeground("blocked")))
        now = 100L
        assertNotNull(cooldown.onForeground("blocked"))
    }

    @Test
    fun dismissalClearsOnlyTheMatchingVisit() {
        val old = checkNotNull(cooldown.onForeground("blocked"))
        cooldown.onForeground("launcher")
        val newest = checkNotNull(cooldown.onForeground("blocked"))
        cooldown.onLaunchAccepted(newest)
        cooldown.clearIfCurrent("blocked", old.id)
        cooldown.clearIfCurrent("other", newest.id)
        assertNull(cooldown.onForeground("blocked"))
        cooldown.clearIfCurrent("blocked", newest.id)
        assertNotNull(cooldown.onForeground("blocked"))
    }
}
