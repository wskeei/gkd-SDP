package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

object UsageGuardPolicy {
    const val SCOPE_SELECTED_ONLY = 0
    const val SCOPE_GLOBAL_EXCEPT_WHITELIST = 1

    const val GRANT_MODE_STRICT = 0
    const val GRANT_MODE_RESUMABLE = 1

    data class AppProfileSnapshot(
        val appId: String,
        val selectedTarget: Boolean,
        val globalWhitelist: Boolean,
        val grantMode: Int,
    )

    data class RequestValidationResult(
        val accepted: Boolean,
        val reasonError: String? = null,
        val durationError: String? = null,
        val tagsError: String? = null,
    )

    fun shouldProtectApp(
        enabled: Boolean,
        scopeMode: Int,
        appProfile: AppProfileSnapshot?,
    ): Boolean {
        if (!enabled) return false
        return when (scopeMode) {
            SCOPE_SELECTED_ONLY -> appProfile?.selectedTarget == true
            SCOPE_GLOBAL_EXCEPT_WHITELIST -> appProfile?.globalWhitelist != true
            else -> false
        }
    }

    fun validateRequest(
        selectedTags: List<String>,
        reason: String,
        minReasonLength: Int,
        requestedDurationMinutes: Int,
    ): RequestValidationResult {
        if (selectedTags.isEmpty()) {
            return RequestValidationResult(
                accepted = false,
                tagsError = localizedCoreText(R.string.i18n_core_select_at_least_one_tag),
            )
        }
        if (reason.trim().length < minReasonLength) {
            return RequestValidationResult(
                accepted = false,
                reasonError = localizedCoreText(R.string.i18n_core_reason_is_too_short),
            )
        }
        if (requestedDurationMinutes <= 0) {
            return RequestValidationResult(
                accepted = false,
                durationError = localizedCoreText(R.string.i18n_core_duration_must_be_greater_than_zero),
            )
        }
        return RequestValidationResult(accepted = true)
    }
}
