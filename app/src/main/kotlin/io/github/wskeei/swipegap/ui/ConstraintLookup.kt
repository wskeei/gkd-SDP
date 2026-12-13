package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.ConstraintConfig

internal data class ConstraintLookupKey(
    val targetType: Int, val subsId: Long, val appId: String?, val groupKey: Int?,
)

internal fun firstConstraintByKey(
    constraints: List<ConstraintConfig>,
): Map<ConstraintLookupKey, ConstraintConfig> = buildMap(constraints.size) {
    // Match the first row even when an expired row precedes an active duplicate.
    for (c in constraints) {
        val key = ConstraintLookupKey(c.targetType, c.subsId, c.appId, c.groupKey)
        if (!containsKey(key)) put(key, c)
    }
}

internal fun Map<ConstraintLookupKey, ConstraintConfig>.getLockStatus(
    targetType: Int, subsId: Long, appId: String?, groupKey: Int?, now: Long,
): Pair<Boolean, Long> {
    val c = this[ConstraintLookupKey(targetType, subsId, appId, groupKey)]
    return if (c != null && c.lockEndTime > now) true to c.lockEndTime else false to 0L
}
