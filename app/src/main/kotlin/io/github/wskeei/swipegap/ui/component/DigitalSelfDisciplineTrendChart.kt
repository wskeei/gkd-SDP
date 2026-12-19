package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.max

@Composable
fun DigitalSelfDisciplineTrendChart(
    presentation: DigitalSelfDisciplineReviewPresentation.TrendPresentation,
    modifier: Modifier = Modifier,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var detailsExpanded by remember(presentation) { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TrendHeadline(pageResources.getString(R.string.i18n_pages_current_average), presentation.currentAverageText, Modifier.weight(1f))
            TrendHeadline(pageResources.getString(R.string.i18n_pages_previous_period), presentation.previousAverageText, Modifier.weight(1f))
            TrendHeadline(pageResources.getString(R.string.i18n_pages_change), presentation.deltaText, Modifier.weight(1f))
        }
        Text(
            text = presentation.coverageText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (presentation.empty) {
            Text(
                text = DigitalSelfDisciplineReviewPresentation.emptyText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val primary = MaterialTheme.colorScheme.primary
            val minValue = presentation.points.minOf { it.value }
            val maxValue = presentation.points.maxOf { it.value }
            val axisUnit = DigitalSelfDisciplineReviewPresentation.axisUnitLabel(presentation.metric)
            Text(
                text = pageResources.getString(R.string.i18n_pages_axis_summary, presentation.metricLabel, axisUnit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_chart_max, DigitalSelfDisciplineReviewPresentation.formatTrendValue(maxValue, presentation.metric)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_chart_min, DigitalSelfDisciplineReviewPresentation.formatTrendValue(minValue, presentation.metric)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .semantics { contentDescription = presentation.semanticSummary },
            ) {
                val values = presentation.points.map { it.value }
                val minValue = values.minOrNull() ?: 0.0
                val maxValue = values.maxOrNull() ?: 1.0
                val span = max(maxValue - minValue, 1.0)
                val left = 18f
                val right = (size.width - 12f).coerceAtLeast(left + 1f)
                val top = 12f
                val bottom = size.height - 20f
                val xStep = if (presentation.points.size <= 1) 0f else (right - left) / (presentation.points.lastIndex)
                val coords = presentation.points.mapIndexed { index, point ->
                    Offset(
                        x = left + xStep * index,
                        y = bottom - ((point.value - minValue) / span).toFloat() * (bottom - top),
                    )
                }
                if (coords.size > 1) {
                    val path = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(path, color = primary, style = Stroke(width = 3f))
                }
                coords.forEach { drawCircle(color = primary, radius = 5f, center = it) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DigitalSelfDisciplineReviewPresentation.xAxisLabels(presentation.points).forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            TextButton(
                onClick = { detailsExpanded = !detailsExpanded },
                modifier = Modifier.semantics {
                    contentDescription = if (detailsExpanded) pageResources.getString(R.string.i18n_pages_hide_trend_details) else pageResources.getString(R.string.i18n_pages_show_trend_details_as_text)
                },
            ) {
                Text(if (detailsExpanded) pageResources.getString(R.string.i18n_pages_hide_trend_details) else pageResources.getString(R.string.i18n_pages_show_trend_details_as_text))
            }
            if (detailsExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    presentation.textRows.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun TrendHeadline(label: String, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
