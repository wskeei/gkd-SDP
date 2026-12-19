package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.util.coreText
import io.github.wskeei.swipegap.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy
import java.math.BigDecimal

data class UsageRequestRhythmPresentation(
    val status: Status,
    val selectedWindow: SelfControlInsightWindowPolicy.Window,
    val currentGapMs: Long?,
    val requestedDurationMinutes: Int?,
    val currentRatio: Double?,
    val currentFormula: UsageRequestRhythmPolicy.Formula?,
    val currentRatioText: String,
    val selectedWindowAverageText: String,
    val equationText: String?,
    val gapText: String,
    val durationText: String,
    val averageRatioByWindow: Map<SelfControlInsightWindowPolicy.Window, Double?>,
    val ratioSampleCountByWindow: Map<SelfControlInsightWindowPolicy.Window, Int>,
    val comparisonText: String?,
    val statusText: String,
) {
    enum class Status {
        FIRST,
        AVAILABLE,
        MISSING_ACTUAL_END,
        UNAVAILABLE,
    }

    data class HistoricalStats(
        val averageRatioByWindow: Map<SelfControlInsightWindowPolicy.Window, Double?>,
        val ratioSampleCountByWindow: Map<SelfControlInsightWindowPolicy.Window, Int>,
    )

    companion object {
        fun historicalStats(
            data: SelfControlIntervalRepository.UsageRequestOverlayData?,
            fallbackNowEpochMs: Long,
        ): HistoricalStats {
            val samples = data?.samples.orEmpty()
            val anchor = data?.insightAnchorAt ?: fallbackNowEpochMs
            val series = SelfControlInsightWindowPolicy.Window.entries.associateWith { window ->
                SelfControlInsightWindowPolicy.aggregate(
                    samples = samples,
                    nowEpochMs = anchor,
                    window = window,
                    metric = SelfControlInsightWindowPolicy.Metric.USAGE_RATIO,
                )
            }
            return HistoricalStats(
                averageRatioByWindow = series.mapValues { it.value.stats.averageRatio },
                ratioSampleCountByWindow = series.mapValues { it.value.stats.sampleCount },
            )
        }

        fun from(
            data: SelfControlIntervalRepository.UsageRequestOverlayData?,
            nowEpochMs: Long,
            requestedDurationMinutes: Int,
            selectedWindow: SelfControlInsightWindowPolicy.Window =
                SelfControlInsightWindowPolicy.Window.LAST_24_HOURS,
            cachedHistory: HistoricalStats? = null,
        ): UsageRequestRhythmPresentation {
            val currentGap = data?.previousLastUsageEndedAt?.let {
                UsageRequestRhythmPolicy.gapMs(it, nowEpochMs)
            }
            val status = when {
                data == null -> Status.UNAVAILABLE
                data.anchorStatus == SelfControlIntervalRepository.UsageGapAnchorStatus.NoPreviousRequest -> Status.FIRST
                data.anchorStatus == SelfControlIntervalRepository.UsageGapAnchorStatus.MissingActualEnd -> Status.MISSING_ACTUAL_END
                currentGap == null -> Status.UNAVAILABLE
                else -> Status.AVAILABLE
            }
            val history = cachedHistory ?: historicalStats(data, nowEpochMs)
            val averages = history.averageRatioByWindow
            val counts = history.ratioSampleCountByWindow
            val currentRatio = UsageRequestRhythmPolicy.currentRatio(
                currentGap,
                requestedDurationMinutes,
            )
            val currentFormula = UsageRequestRhythmPolicy.formula(
                currentGap,
                requestedDurationMinutes,
            )
            val currentRatioText = currentRatio?.let {
                "${UsageRequestRhythmPolicy.formatRatio(it) ?: "—"}×"
            } ?: "—"
            val selectedWindowAverageText = averages[selectedWindow]?.let {
                "${UsageRequestRhythmPolicy.formatRatio(it) ?: "—"}×"
            } ?: "—"
            val equationText = currentFormula?.let(::formatEquation)
            val gapText = currentGap?.let(SelfControlIntervalPolicy::formatDurationCompact) ?: "—"
            val durationText = requestedDurationMinutes.takeIf { it > 0 }?.let { coreText(R.string.i18n_overlay_min, "%1\$s 分钟", it) } ?: "—"
            val baseline = averages[selectedWindow]
            val comparison = if (currentRatio != null && baseline != null) {
                val delta = currentRatio - baseline
                when {
                    delta > 0.0 -> coreText(R.string.i18n_overlay_above_the_mean_by, "本次比%1\$s平均高 %2\$s", selectedWindow.label, formatRatioDelta(delta))
                    delta < 0.0 -> coreText(R.string.i18n_overlay_below_the_mean_by, "本次比%1\$s平均低 %2\$s", selectedWindow.label, formatRatioDelta(-delta))
                    else -> coreText(R.string.i18n_overlay_matches_the_mean, "本次与%1\$s平均相同", selectedWindow.label)
                }
            } else {
                null
            }
            val statusText = when (status) {
                Status.FIRST -> coreText(R.string.i18n_overlay_no_previous_successful_usage_requests, "此前没有成功的使用申请")
                Status.AVAILABLE -> if (data?.samples.orEmpty().none { it.gapMs != null }) {
                    coreText(R.string.i18n_overlay_gap_to_use_ratios_are_recorded_starting_with_this_version, "间用比新口径从本版本开始积累")
                } else {
                    coreText(R.string.i18n_overlay_the_gap_starts_at_the_end_of_the_previous_session, "未使用间隔从上次结束使用开始计算")
                }
                Status.MISSING_ACTUAL_END -> coreText(R.string.i18n_overlay_previous_end_time_unknown, "暂无可确认的上次结束时间")
                Status.UNAVAILABLE -> coreText(R.string.i18n_overlay_could_not_load_the_previous_end_time, "暂时无法读取上次结束时间")
            }
            return UsageRequestRhythmPresentation(
                status = status,
                selectedWindow = selectedWindow,
                currentGapMs = currentGap,
                requestedDurationMinutes = requestedDurationMinutes.takeIf { it > 0 },
                currentRatio = currentRatio,
                currentFormula = currentFormula,
                currentRatioText = currentRatioText,
                selectedWindowAverageText = selectedWindowAverageText,
                equationText = equationText,
                gapText = gapText,
                durationText = durationText,
                averageRatioByWindow = averages,
                ratioSampleCountByWindow = counts,
                comparisonText = comparison,
                statusText = statusText,
            )
        }

        private fun formatRatioDelta(value: Double): String =
            "${UsageRequestRhythmPolicy.formatRatio(value) ?: coreText(R.string.i18n_overlay_not_available, "暂无")}×"

        fun formatFormula(formula: UsageRequestRhythmPolicy.Formula?): String {
            return coreText(R.string.i18n_overlay_formula, "公式：%1\$s", formatEquation(formula))
        }

        private fun formatEquation(formula: UsageRequestRhythmPolicy.Formula?): String {
            if (formula == null) return "—"
            return "${formatOperand(formula.gapValue)} ${formula.unit.label} ÷ " +
                "${formatOperand(formula.durationValue)} ${formula.unit.label} = " +
                "${UsageRequestRhythmPolicy.formatRatio(formula.ratio) ?: "—"}×"
        }

        private fun formatOperand(value: BigDecimal): String = value
            .stripTrailingZeros()
            .toPlainString()
    }
}

@Composable
fun UsageDurationRatioFeedback(
    presentation: UsageRequestRhythmPresentation,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val baseline = presentation.averageRatioByWindow[presentation.selectedWindow]
    val ratio = presentation.currentRatio
    val positiveColor = overlaySemanticPositiveColor()
    val warningColor = overlaySemanticWarningColor()

    val ratioAccent = when {
        ratio == null -> cs.onSurfaceVariant
        baseline != null && ratio >= baseline -> positiveColor
        baseline != null && ratio < baseline -> warningColor
        ratio >= 2.0 -> positiveColor
        ratio < 1.0 -> warningColor
        else -> cs.primary
    }

    val gapMs = presentation.currentGapMs?.coerceAtLeast(0L)
    val durationMs = presentation.requestedDurationMinutes?.takeIf { it > 0 }?.toLong()?.times(60_000L)
    val gapFraction = if (gapMs != null && durationMs != null && (gapMs + durationMs) > 0L) {
        (gapMs.toFloat() / (gapMs + durationMs).toFloat()).coerceIn(0.08f, 0.92f)
    } else {
        null
    }

    OverlayInsetPanel(
        modifier = modifier,
        padding = 14.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = app.getString(R.string.i18n_overlay_current_gap_to_use_ratio),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = presentation.currentRatioText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = ratioAccent,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = app.getString(R.string.i18n_overlay_window_mean_value, presentation.selectedWindow.label, presentation.selectedWindowAverageText),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    presentation.comparisonText?.let { comparison ->
                        val baseline = presentation.averageRatioByWindow[presentation.selectedWindow]
                        val direction = presentation.currentRatio?.let { value -> baseline?.let { value.compareTo(it) } } ?: 0
                        val isHigher = direction > 0
                        val isLower = direction < 0
                        val (bg, fg) = when {
                            isHigher -> overlaySemanticPositiveContainer()
                            isLower -> overlaySemanticWarningContainer()
                            else -> cs.primaryContainer to cs.onPrimaryContainer
                        }
                        OverlayStatusPill(
                            text = comparison,
                            containerColor = bg,
                            contentColor = fg,
                        )
                    }
                }
            }

            // Visual proportion bar comparing unused interval vs requested duration
            if (gapFraction != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(gapFraction)
                                .fillMaxHeight()
                                .background(positiveColor),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(cs.primary),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = app.getString(R.string.i18n_overlay_gap, presentation.gapText),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = app.getString(R.string.i18n_overlay_request, presentation.durationText),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = app.getString(R.string.i18n_overlay_time_since_last_use, presentation.gapText),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = app.getString(R.string.i18n_overlay_requested_time_with_value, presentation.durationText),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            // Compact formula + footnote
            presentation.equationText?.let { eq ->
                Text(
                    text = eq,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurface.copy(alpha = 0.85f),
                )
            }
            Text(
                text = presentation.statusText,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
    }
}
