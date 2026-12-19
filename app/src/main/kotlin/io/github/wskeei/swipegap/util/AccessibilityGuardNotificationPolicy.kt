package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

/**
 * Pure copy and schedule rules for accessibility-permission reminders.
 *
 * Keeping this separate from Android notification construction makes the
 * elapsed-time labels and the final warning copy straightforward to verify
 * from the JVM test source set.
 */
object AccessibilityGuardNotificationPolicy {
    data class GuardStatusNotification(
        val text: String,
        val targetEpochMs: Long?,
        val nextReminderIndex: Int?,
    )

    /** Cumulative elapsed minutes represented by the six reminder notices. */
    val ELAPSED_MINUTES: IntArray = AccessibilityGuardPolicy.REMINDER_OFFSETS_MS
        .map { (it / AccessibilityGuardPolicy.MINUTE_MS).toInt() }
        .toIntArray()

    val TITLE: String get() = localizedCoreText(R.string.i18n_core_accessibility_is_off)

    fun isValidIndex(index: Int): Boolean = index in ELAPSED_MINUTES.indices

    fun elapsedMinutes(index: Int): Int {
        require(isValidIndex(index)) { "Invalid accessibility guard reminder index: $index" }
        return ELAPSED_MINUTES[index]
    }

    fun text(index: Int): String {
        val elapsedMinutes = elapsedMinutes(index)
        return if (index == ELAPSED_MINUTES.lastIndex) {
            localizedCoreText(R.string.i18n_core_off_for_min_a_full_screen_reminder_will_appear_turn_accessibili, elapsedMinutes)
        } else {
            localizedCoreText(R.string.i18n_core_off_for_min_turn_accessibility_back_on, elapsedMinutes)
        }
    }

    /**
     * Builds the stable notification shown between stage reminders.
     *
     * The target is always derived from the canonical cumulative offsets so a
     * process restart or a late reconciliation cannot drift the countdown.
     * A malformed/empty persisted session produces no notification model.
     */
    fun status(
        disabledAtEpochMs: Long,
        lastReminderIndex: Int,
        enforcementStarted: Boolean,
    ): GuardStatusNotification? {
        if (disabledAtEpochMs <= 0L ||
            lastReminderIndex !in -1..ELAPSED_MINUTES.lastIndex
        ) {
            return null
        }
        if (enforcementStarted) {
            if (lastReminderIndex != ELAPSED_MINUTES.lastIndex) return null
            return GuardStatusNotification(
                text = localizedCoreText(R.string.i18n_core_final_reminder_sent_turn_accessibility_back_on),
                targetEpochMs = null,
                nextReminderIndex = null,
            )
        }

        if (lastReminderIndex == ELAPSED_MINUTES.lastIndex) return null
        val nextReminderIndex = lastReminderIndex + 1
        val targetEpochMs = disabledAtEpochMs +
            AccessibilityGuardPolicy.REMINDER_OFFSETS_MS[nextReminderIndex]
        return GuardStatusNotification(
            text = localizedCoreText(R.string.i18n_core_time_until_reminder, nextReminderIndex + 1),
            targetEpochMs = targetEpochMs,
            nextReminderIndex = nextReminderIndex,
        )
    }
}
