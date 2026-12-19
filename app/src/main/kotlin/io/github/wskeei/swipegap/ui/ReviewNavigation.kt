package io.github.wskeei.swipegap.ui

import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository.ReviewSource
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import kotlinx.serialization.Serializable
import java.security.MessageDigest

internal typealias ReviewRange = DigitalSelfDisciplineReviewPolicy.Range
internal typealias ReviewMetric = DigitalSelfDisciplineReviewPolicy.ReviewMetric
internal typealias ReviewType = DigitalSelfDisciplineReviewPolicy.ReviewType
internal typealias ReviewKind = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter

// Keep free-form tags and selector identities out of saved navigation state.
internal fun reviewId(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).toHexString()

@Serializable
data class UsageGuardReviewRoute(
    val range: ReviewRange = ReviewRange.Today,
    val metric: ReviewMetric = ReviewMetric.USAGE_RATIO,
    val kind: ReviewKind = ReviewKind.All,
    val target: String? = null,
    val exclude: List<String> = emptyList(),
    val tags: Boolean = false,
    val periodIndex: Int? = null,
    val cancellations: Boolean = false,
) : NavKey {
    val type: ReviewType get() = if (metric == ReviewMetric.INTERCEPT_INTERVAL) {
        ReviewType.InterceptAttempt
    } else ReviewType.UsageRequest

    val filtered: Boolean get() = target != null || exclude.isNotEmpty() || periodIndex != null || cancellations

    internal fun filter(source: ReviewSource, bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds): ReviewSource {
        if (!filtered) return source
        val period = periodIndex?.let { HomeDashboardPolicy.periods(bounds)[it] }
        fun matchesTime(at: Long) = period == null || at in period.startAt until period.endAt
        fun matches(key: String) = (target == null || key == target) && key !in exclude
        val digests = mutableMapOf<String, String>()
        fun id(key: String) = digests.getOrPut(key) { reviewId(key) }
        fun matchesEvent(event: SelfControlAttemptEvent): Boolean {
            if (target == null && exclude.isEmpty()) return true
            val key = DigitalSelfDisciplineReviewPolicy.targetKey(event)
            return matches(if (event.eventKind == ReviewKind.Selector.eventKind) id(key) else key)
        }
        return if (type == ReviewType.InterceptAttempt || cancellations) {
            ReviewSource(emptyList(), source.interceptEvents.filter { event ->
                matchesTime(event.occurredAt) && matchesEvent(event)
            })
        } else {
            ReviewSource(source.usageRows.filter { row ->
                matchesTime(row.requestedAt) && if (tags) {
                    row.tagNames.any { it.isNotBlank() && matches(id(it.trim())) }
                } else matches(row.appId)
            }, emptyList())
        }
    }
}

internal fun rankingRoute(
    range: ReviewRange,
    tab: HomeDashboardPolicy.BreakdownTab,
    slices: List<HomeDashboardPolicy.RingSlice>,
    selected: HomeDashboardPolicy.RingSlice,
): UsageGuardReviewRoute {
    val blocks = tab == HomeDashboardPolicy.BreakdownTab.InterceptTargets ||
        tab == HomeDashboardPolicy.BreakdownTab.InterceptSources
    val route = UsageGuardReviewRoute(range, if (blocks) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_RATIO)
    if (tab == HomeDashboardPolicy.BreakdownTab.InterceptSources) {
        return route.copy(kind = ReviewKind.entries.first { it.eventKind == selected.key.substringAfter('_').toInt() })
    }
    val tags = tab == HomeDashboardPolicy.BreakdownTab.RequestTags
    fun id(slice: HomeDashboardPolicy.RingSlice) = slice.key.substringAfter('_')
    return if (selected.isRemainder) {
        route.copy(tags = tags, exclude = slices.dropLast(1).map(::id))
    } else route.copy(tags = tags, target = id(selected))
}
