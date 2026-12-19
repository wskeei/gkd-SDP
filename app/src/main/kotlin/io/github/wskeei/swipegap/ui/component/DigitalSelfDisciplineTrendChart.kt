package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DigitalSelfDisciplineTrendChart(
    presentation: DigitalSelfDisciplineReviewPresentation.TrendPresentation,
    modifier: Modifier = Modifier,
) {
    val pageResources = LocalResources.current
    val view = LocalView.current
    val fontScale = LocalDensity.current.fontScale
    val scopeKey = remember(
        presentation.metric,
        presentation.points.size,
        presentation.points.firstOrNull()?.occurredAt,
        presentation.points.lastOrNull()?.occurredAt,
    ) {
        "${presentation.metric.name}_${presentation.points.size}_${presentation.points.firstOrNull()?.occurredAt}_${presentation.points.lastOrNull()?.occurredAt}"
    }
    var selectedPointIndex by rememberSaveable(scopeKey) { mutableIntStateOf(-1) }
    var detailsExpanded by rememberSaveable(scopeKey) { mutableStateOf(false) }

    val defaultSelectedIndex = remember(presentation.points) {
        presentation.points.indexOfLast { it.value != null }
            .takeIf { it >= 0 } ?: presentation.points.lastIndex
    }
    val effectiveSelectedIndex = if (selectedPointIndex in presentation.points.indices) {
        selectedPointIndex
    } else {
        defaultSelectedIndex
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useThreeColumns = maxWidth >= 340.dp && fontScale <= 1.3f
            if (useThreeColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TrendHeadline(
                        pageResources.getString(R.string.i18n_pages_current_average),
                        presentation.currentAverageText,
                        Modifier.weight(1f),
                    )
                    TrendHeadline(
                        pageResources.getString(R.string.i18n_pages_previous_period),
                        presentation.previousAverageText,
                        Modifier.weight(1f),
                    )
                    TrendHeadline(
                        pageResources.getString(R.string.i18n_pages_change),
                        presentation.deltaText,
                        Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TrendHeadline(
                            pageResources.getString(R.string.i18n_pages_current_average),
                            presentation.currentAverageText,
                            Modifier.weight(1f),
                        )
                        TrendHeadline(
                            pageResources.getString(R.string.i18n_pages_previous_period),
                            presentation.previousAverageText,
                            Modifier.weight(1f),
                        )
                    }
                    TrendHeadline(
                        pageResources.getString(R.string.i18n_pages_change),
                        presentation.deltaText,
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Text(
            text = presentation.coverageText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (presentation.empty) {
            Text(
                text = DigitalSelfDisciplineReviewPresentation.emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = presentation.semanticSummary },
            )
            return@Column
        }

        val primary = MaterialTheme.colorScheme.primary
        val outline = MaterialTheme.colorScheme.outlineVariant
        val dotCenter = MaterialTheme.colorScheme.surfaceContainer
        val validValues = presentation.points.mapNotNull { it.value }
        val minValue = validValues.min()
        val maxValue = validValues.max()
        val missingSlots = presentation.points.count { it.value == null }
        val axisUnit = DigitalSelfDisciplineReviewPresentation.axisUnitLabel(presentation.metric)

        Text(
            text = pageResources.getString(R.string.i18n_pages_axis_summary, presentation.metricLabel, axisUnit),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (missingSlots > 0) {
            Text(
                text = pageResources.getString(
                    R.string.i18n_pages_missing_slots_note,
                    missingSlots.toString(),
                    presentation.points.size.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = pageResources.getString(
                    R.string.i18n_pages_chart_max,
                    DigitalSelfDisciplineReviewPresentation.formatTrendValue(maxValue, presentation.metric),
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = pageResources.getString(
                    R.string.i18n_pages_chart_min,
                    DigitalSelfDisciplineReviewPresentation.formatTrendValue(minValue, presentation.metric),
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val selectedPt = presentation.points.getOrNull(effectiveSelectedIndex)
        if (selectedPt != null) {
            val valText = DigitalSelfDisciplineReviewPresentation.formatTrendValue(
                selectedPt.value,
                presentation.metric,
            )
            val sampleSuffix = if (selectedPt.sampleCount > 1) {
                pageResources.getString(R.string.i18n_pages_average, selectedPt.sampleCount.toString())
            } else {
                ""
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = pageResources.getString(
                        R.string.i18n_pages_selected_trend_point,
                        selectedPt.label,
                        valText,
                    ) + sampleSuffix,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = if (selectedPt.value != null) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .semantics { contentDescription = presentation.semanticSummary }
                .pointerInput(presentation.points) {
                    detectTapGestures { offset ->
                        if (presentation.points.size > 1) {
                            val pad = 14.dp.toPx()
                            val spanX = (size.width - pad * 2).coerceAtLeast(1f)
                            val nextIdx = (((offset.x - pad) / spanX) * presentation.points.lastIndex)
                                .roundToInt()
                                .coerceIn(0, presentation.points.lastIndex)
                            if (nextIdx != effectiveSelectedIndex) {
                                LiquidGlassHaptics.segmentTick(view)
                                selectedPointIndex = nextIdx
                            }
                        }
                    }
                }
                .pointerInput(presentation.points) {
                    detectDragGestures { change, _ ->
                        if (presentation.points.size > 1) {
                            change.consume()
                            val pad = 14.dp.toPx()
                            val spanX = (size.width - pad * 2).coerceAtLeast(1f)
                            val nextIdx = (((change.position.x - pad) / spanX) * presentation.points.lastIndex)
                                .roundToInt()
                                .coerceIn(0, presentation.points.lastIndex)
                            if (nextIdx != effectiveSelectedIndex) {
                                LiquidGlassHaptics.segmentTick(view)
                                selectedPointIndex = nextIdx
                            }
                        }
                    }
                },
        ) {
            val points = presentation.points
            val padX = 14.dp.toPx()
            val topY = 12.dp.toPx()
            val bottomY = size.height - 14.dp.toPx()
            val usableW = (size.width - padX * 2).coerceAtLeast(1f)
            val usableH = (bottomY - topY).coerceAtLeast(1f)
            val hasRange = maxValue > minValue
            val spanVal = max(maxValue - minValue, 1e-6)
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

            for (i in 0..2) {
                val y = topY + usableH * (i / 2f)
                drawLine(
                    color = outline.copy(alpha = if (i == 2) 0.7f else 0.45f),
                    start = Offset(padX, y),
                    end = Offset(size.width - padX, y),
                    strokeWidth = if (i == 2) 1.2f else 1f,
                    pathEffect = if (i == 2) null else dash,
                )
            }

            fun xFor(index: Int): Float = if (points.size <= 1) {
                size.width / 2f
            } else {
                padX + usableW * (index.toFloat() / points.lastIndex)
            }

            val coords = points.mapIndexed { index, point ->
                val value = point.value ?: return@mapIndexed null
                val normY = if (!hasRange) 0.5f else ((value - minValue) / spanVal).toFloat()
                Offset(x = xFor(index), y = bottomY - normY * usableH)
            }

            if (effectiveSelectedIndex in points.indices) {
                val selX = xFor(effectiveSelectedIndex)
                val selHasValue = coords[effectiveSelectedIndex] != null
                drawLine(
                    color = if (selHasValue) primary.copy(alpha = 0.35f) else outline.copy(alpha = 0.75f),
                    start = Offset(selX, topY),
                    end = Offset(selX, bottomY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = dash,
                )
            }

            coords.zipWithNext { a, b ->
                if (a != null && b != null) {
                    drawLine(primary, a, b, 2.4.dp.toPx())
                }
            }

            points.forEachIndexed { index, _ ->
                val pt = coords[index]
                val isSelected = index == effectiveSelectedIndex
                if (pt == null) {
                    drawCircle(
                        color = if (isSelected) outline else outline.copy(alpha = 0.65f),
                        radius = if (isSelected) 3.5.dp.toPx() else 2.dp.toPx(),
                        center = Offset(xFor(index), bottomY),
                    )
                } else if (isSelected) {
                    drawCircle(color = primary, radius = 5.5.dp.toPx(), center = pt)
                    drawCircle(color = dotCenter, radius = 2.4.dp.toPx(), center = pt)
                } else {
                    drawCircle(color = primary, radius = 3.2.dp.toPx(), center = pt)
                }
            }
        }

        val maxAxisLabels = when {
            fontScale >= 1.5f -> 3
            fontScale >= 1.2f -> 4
            else -> 6
        }
        val labels = DigitalSelfDisciplineReviewPresentation.xAxisLabels(
            presentation.points,
            maxLabels = maxAxisLabels,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = if (labels.size == 1) Arrangement.Center else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEach { label ->
                Text(
                    text = label,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TextButton(
            onClick = { detailsExpanded = !detailsExpanded },
            modifier = Modifier.semantics {
                contentDescription = if (detailsExpanded) {
                    pageResources.getString(R.string.i18n_pages_hide_trend_details)
                } else {
                    pageResources.getString(R.string.i18n_pages_show_trend_details_as_text)
                }
            },
        ) {
            Text(
                if (detailsExpanded) {
                    pageResources.getString(R.string.i18n_pages_hide_trend_details)
                } else {
                    pageResources.getString(R.string.i18n_pages_show_trend_details_as_text)
                },
            )
        }
        if (detailsExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                presentation.textRows.forEach { row ->
                    Text(
                        text = row,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendHeadline(label: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
