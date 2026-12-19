package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

object FocusTimeFormatter {
    fun formatRemainingText(endTime: Long, now: Long = System.currentTimeMillis()): String? {
        if (endTime <= 0L) return null
        val remainingMs = endTime - now
        if (remainingMs <= 0L) return null

        val totalSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            hours > 0L -> localizedCoreText(R.string.i18n_core_h_min_left, hours, minutes)
            minutes > 0L -> localizedCoreText(R.string.i18n_core_min_s_left, minutes, seconds)
            else -> localizedCoreText(R.string.i18n_core_s_left, seconds)
        }
    }
}
