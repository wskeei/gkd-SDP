package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy.BarColumn
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy.HomeDashboardSnapshot
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy.SliceAccent
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.ReviewMetric

/** Presentation only. Keep the dashboard's interval definitions, units and unknowns intact. */
internal data class AnalyticsFocus(
    val label: String,
    val value: String,
    val context: String,
    val metric: ReviewMetric? = null,
)

internal fun HomeDashboardSnapshot.focusOptions(): List<AnalyticsFocus> {
    val previous = when (range) {
        Range.Today -> "昨日"
        Range.SevenDays -> "前 7 天"
        Range.ThirtyDays -> "前 30 天"
    }
    fun comparison(delta: String): String = when (delta) {
        "—" -> "上期无可比样本"
        "持平" -> "与${previous}持平"
        "+0秒", "-0秒" -> "与${previous}相差不足 1 秒"
        else -> "较$previous  $delta"
    }

    val m = heroMetrics
    if (isEmpty) return listOf(AnalyticsFocus("节律观察", "暂无记录", "可切换范围查看往期"))
    val metrics = buildList {
        fun include(label: String, value: String, delta: String, metric: ReviewMetric) {
            if (value != "—") add(AnalyticsFocus(label, value, comparison(delta), metric))
        }
        include("申请前平均未使用间隔", m.averageGapText, m.gapDeltaText, ReviewMetric.USAGE_GAP)
        include(
            "平均拦截间隔",
            m.averageInterceptIntervalText,
            m.interceptDeltaText,
            ReviewMetric.INTERCEPT_INTERVAL,
        )
        include("平均间用比", m.averageRatioText, m.ratioDeltaText, ReviewMetric.USAGE_RATIO)
    }
    if (metrics.isNotEmpty()) return metrics

    val fallback = when {
        m.requestCount > 0 -> AnalyticsFocus(
            "累计申请时长",
            "${m.totalRequestedMinutes}分钟",
            "暂无有效间隔",
        )
        m.interceptCount > 0 -> AnalyticsFocus("拦截记录", "${m.interceptCount}次", "暂无有效间隔")
        m.resistedCount > 0 -> AnalyticsFocus("放弃打开", "${m.resistedCount}次", "申请前选择返回")
        else -> AnalyticsFocus("自动规则执行", "${m.autoActionCount}次", "暂未记录拦截与申请")
    }
    return listOf(fallback)
}

/** Prefer a concrete interception peak; don't imply that differently sized buckets are rates. */
internal fun peakIndex(columns: List<BarColumn>): Int {
    val highest = columns.maxOfOrNull { it.interceptCount } ?: return -1
    if (highest > 0) return columns.indexOfFirst { it.interceptCount == highest }
    val mostRequested = columns.maxOf { it.requestCount }
    return if (mostRequested > 0) columns.indexOfFirst { it.requestCount == mostRequested } else -1
}

internal fun HomeDashboardSnapshot.peakDescription(): String {
    val peak = barColumns.getOrNull(peakIndex(barColumns)) ?: return "拦截与申请分布"
    val intercepts = peak.interceptCount > 0
    fun count(column: BarColumn) = if (intercepts) column.interceptCount else column.requestCount
    val peers = barColumns.filter { count(it) == count(peak) }
    val unit = if (intercepts) "拦截" else "申请"
    val label = if (range == Range.ThirtyDays) peak.fullLabel else peak.label
    return if (peers.size == 1) {
        "$label${unit}最多 · ${count(peak)} 次"
    } else {
        val group = when (range) {
            Range.Today -> "个时段"
            Range.SevenDays -> "天"
            Range.ThirtyDays -> "组"
        }
        val periods = if (peers.size == 2 && range != Range.ThirtyDays) {
            peers.joinToString("、") { it.label }
        } else {
            "${peers.size} $group"
        }
        "$periods${unit}并列最多 · 各 ${count(peak)} 次"
    }
}

/** Aggregate remainder is not an app, and raw identifiers aren't useful as a headline. */
internal fun HomeDashboardSnapshot.topTargetDescription(): String? {
    val ranked = topAppSlices.filterNot { it.accent == SliceAccent.Neutral }
    val first = ranked.maxByOrNull { it.count } ?: return null
    if (first.count < 2 || ranked.count { it.count == first.count } != 1) return null
    if (first.label == "未知应用" || first.label == "未知目标" || first.label.none(Char::isLetter)) return null
    if (first.label.length !in 1..18 || first.label.any { !it.isLetterOrDigit() && it != ' ' }) {
        return null
    }
    return "${first.label} · 拦截和申请共 ${first.count} 次，占 ${first.shareText}"
}
