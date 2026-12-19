package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object SelfControlElapsedPolicy {
    enum class Context {
        USAGE_REQUEST,
        APP_OPEN_ATTEMPT,
        RULE_TRIGGER,
    }

    data class Copy(
        val title: String,
        val previousTimeLabel: String,
        val firstTimeLabel: String,
        val noHistoryText: String,
        val firstSupportingText: String,
        val supportingText: String,
    )

    sealed interface ElapsedState {
        data object Loading : ElapsedState

        data object NoHistory : ElapsedState

        data object Unavailable : ElapsedState

        /** A previous request exists, but no trustworthy real-use end is available. */
        data object MissingActualEnd : ElapsedState

        data class Running(
            val anchorAtEpochMs: Long,
            val firstOccurrence: Boolean,
        ) : ElapsedState
    }

    private val absoluteFormatter = DateTimeFormatter
        .ofPattern("yyyy年MM月dd日 HH:mm:ss", Locale.CHINA)

    private val englishAbsoluteFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm:ss", Locale.ENGLISH)

    fun formatElapsed(anchorAtEpochMs: Long, nowEpochMs: Long): String {
        val totalSeconds = ((nowEpochMs - anchorAtEpochMs).coerceAtLeast(0L)) / 1_000L
        val days = totalSeconds / (24 * 60 * 60)
        val hours = (totalSeconds / (60 * 60)) % 24
        val minutes = (totalSeconds / 60) % 60
        val seconds = totalSeconds % 60
        val clock = "%02d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
        return if (days > 0L) localizedCoreText(R.string.i18n_core_d, days, clock) else clock
    }

    fun formatAbsolute(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val formatter = if (coreTextLocale().language == "zh") absoluteFormatter else englishAbsoluteFormatter
        return formatter.format(Instant.ofEpochMilli(epochMs).atZone(zoneId))
    }

    fun copyFor(context: Context): Copy {
        return when (context) {
            Context.USAGE_REQUEST -> Copy(
                title = localizedCoreText(R.string.i18n_core_since_you_last_finished_using_the_app),
                previousTimeLabel = localizedCoreText(R.string.i18n_core_last_session_ended),
                firstTimeLabel = localizedCoreText(R.string.i18n_core_this_request),
                noHistoryText = localizedCoreText(R.string.i18n_core_no_previous_approved_request),
                firstSupportingText = localizedCoreText(R.string.i18n_core_use_the_app_and_leave_it_once_to_start_tracking_cancelling_a_re),
                supportingText = localizedCoreText(R.string.i18n_core_measured_from_the_last_time_you_left_the_app_cancelling_a_reque),
            )

            Context.APP_OPEN_ATTEMPT -> Copy(
                title = localizedCoreText(R.string.i18n_core_since_your_last_attempt_to_open_the_app),
                previousTimeLabel = localizedCoreText(R.string.i18n_core_previous_attempt),
                firstTimeLabel = localizedCoreText(R.string.i18n_core_this_attempt),
                noHistoryText = localizedCoreText(R.string.i18n_core_first_recorded_block_for_this_app),
                firstSupportingText = localizedCoreText(R.string.i18n_core_the_next_interval_is_measured_from_this_attempt),
                supportingText = localizedCoreText(R.string.i18n_core_after_you_exit_the_next_interval_continues_from_this_attempt),
            )

            Context.RULE_TRIGGER -> Copy(
                title = localizedCoreText(R.string.i18n_core_since_the_rule_last_blocked_access),
                previousTimeLabel = localizedCoreText(R.string.i18n_core_previous_block),
                firstTimeLabel = localizedCoreText(R.string.i18n_core_this_block),
                noHistoryText = localizedCoreText(R.string.i18n_core_first_recorded_block_for_this_rule),
                firstSupportingText = localizedCoreText(R.string.i18n_core_the_next_interval_is_measured_from_this_block),
                supportingText = localizedCoreText(R.string.i18n_core_after_you_exit_the_next_interval_continues_from_this_block),
            )
        }
    }

    fun stateForAttempt(
        previousOccurredAt: Long?,
        currentOccurredAt: Long,
    ): ElapsedState {
        if (previousOccurredAt != null && previousOccurredAt > currentOccurredAt) {
            return ElapsedState.Unavailable
        }
        return ElapsedState.Running(
            anchorAtEpochMs = previousOccurredAt ?: currentOccurredAt,
            firstOccurrence = previousOccurredAt == null,
        )
    }

    fun stateForUsageRequest(previousRequestedAt: Long?): ElapsedState {
        return previousRequestedAt?.let {
            ElapsedState.Running(
                anchorAtEpochMs = it,
                firstOccurrence = false,
            )
        } ?: ElapsedState.NoHistory
    }

    fun appBlockerEventKey(packageName: String): String {
        return "app_blocker:$packageName"
    }

    fun selectorInterceptEventKey(
        subsId: Long,
        appId: String,
        groupType: Int,
        groupKey: Int,
        ruleIdentity: String,
    ): String {
        return "selector_intercept:v2:$subsId:$appId:$groupType:$groupKey:$ruleIdentity"
    }

    fun urlInterceptEventKey(ruleId: Long): String {
        return "url_intercept:$ruleId"
    }

    fun focusInterceptEventKey(packageName: String): String {
        return "focus_intercept:$packageName"
    }

    fun usageGuardCancelledEventKey(packageName: String): String {
        return "usage_guard_cancelled:$packageName"
    }
}
