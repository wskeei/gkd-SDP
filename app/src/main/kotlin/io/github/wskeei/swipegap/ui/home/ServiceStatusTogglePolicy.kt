package io.github.wskeei.swipegap.ui.home

internal fun canToggleServiceStatusFromUi(
    currentEnabled: Boolean,
    requestedEnabled: Boolean
): Boolean {
    return !(currentEnabled && !requestedEnabled)
}
