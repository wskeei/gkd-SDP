package io.github.wskeei.swipegap.a11y

/** Suppress duplicate starts within one observed foreground visit, not across visits. */
internal class AppBlockerCooldown(private val elapsedMs: () -> Long) {
    // Reference identity distinguishes A → B → A, even when both A visits use the same rule.
    class Visit(val packageName: String)

    private var current: Visit? = null
    private var acceptedAtMs: Long? = null

    /** Observe even unblocked apps. A same-app rules refresh is not a new visit. */
    @Synchronized
    fun onForeground(packageName: String): Visit? {
        if (packageName.isBlank()) return null
        if (current?.packageName != packageName) {
            current = Visit(packageName)
            acceptedAtMs = null
        }
        val acceptedAt = acceptedAtMs
        if (acceptedAt != null && elapsedMs() - acceptedAt in 0L until COOLDOWN_MS) return null
        return current
    }

    // Never hold the lock during startService. A transition or mount failure can race its return.
    @Synchronized
    fun onLaunchAccepted(visit: Visit) {
        if (current === visit) acceptedAtMs = elapsedMs()
    }

    @Synchronized
    fun clearIfCurrent(packageName: String) {
        if (current?.packageName == packageName) clear()
    }

    @Synchronized
    fun clear() {
        current = null
        acceptedAtMs = null
    }

    private companion object {
        const val COOLDOWN_MS = 2_000L
    }
}
