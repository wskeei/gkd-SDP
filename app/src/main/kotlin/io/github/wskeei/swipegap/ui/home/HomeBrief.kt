package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.SelfControlAttempt

internal sealed interface HomeBrief {
    data object Loading : HomeBrief
    data object Error : HomeBrief
    data class Ready(val requests: Int, val cancellations: Int, val intercepts: Int) : HomeBrief

    companion object {
        fun fromSnapshot(snapshot: HomeDashboardPolicy.HomeDashboardSnapshot) = Ready(
            snapshot.heroMetrics.requestCount, snapshot.heroMetrics.resistedCount, snapshot.heroMetrics.interceptCount,
        )

        fun fromCounts(requests: Int, eventKinds: List<Int>) = Ready(
            requests,
            eventKinds.count { it == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED },
            eventKinds.count(SelfControlAttempt::isInterceptKind),
        )
    }
}
