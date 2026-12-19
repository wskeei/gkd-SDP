package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineReviewPresentation
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Clean, restrained flat 2D palette for SwipeGap analytics charts, tuned for both Light and Dark themes.
 */
internal data class AnalyticsPalette(
    val intercept: Color,
    val request: Color,
    val resist: Color,
    val ratio: Color,
    val warning: Color,
    val gridLine: Color,
    val sliceColors: Map<HomeDashboardPolicy.SliceAccent, Color>,
)

@Composable
internal fun rememberAnalyticsPalette(): AnalyticsPalette {
    val isDark = LocalDarkTheme.current
    val cs = MaterialTheme.colorScheme
    return remember(isDark, cs) {
        val blue = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
        val indigo = if (isDark) Color(0xFF5E5CE6) else Color(0xFF5856D6)
        val green = if (isDark) Color(0xFF30D158) else Color(0xFF34C759)
        val coral = if (isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
        val amber = if (isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)
        val neutral = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)

        AnalyticsPalette(
            intercept = indigo,
            request = blue,
            resist = green,
            ratio = blue,
            warning = amber,
            gridLine = cs.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.55f),
            sliceColors = mapOf(
                HomeDashboardPolicy.SliceAccent.Primary to blue,
                HomeDashboardPolicy.SliceAccent.Violet to indigo,
                HomeDashboardPolicy.SliceAccent.Secondary to green,
                HomeDashboardPolicy.SliceAccent.Tertiary to coral,
                HomeDashboardPolicy.SliceAccent.Amber to amber,
                HomeDashboardPolicy.SliceAccent.Neutral to neutral,
            ),
        )
    }
}

/**
 * Clean 2D grouped rounded-bar chart comparing Intercepts vs Usage Requests across periods or dates.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RhythmGroupedBarChart(
    columns: List<HomeDashboardPolicy.BarColumn>,
    openPeriod: (Int, Boolean) -> Unit,
    semanticSummary: String,
    textRows: List<String>,
    palette: AnalyticsPalette,
    modifier: Modifier = Modifier,
    scopeKey: String = "",
) {
    val homeResources = LocalResources.current
    val saveKey = remember(scopeKey, columns) {
        scopeKey.ifBlank { columns.joinToString(",") { it.key } }
    }
    var selectedColumnKey by rememberSaveable(saveKey) { mutableStateOf<String?>(null) }
    var detailsExpanded by rememberSaveable(saveKey) { mutableStateOf(false) }
    val view = LocalView.current

    val selectedIndex = remember(columns, selectedColumnKey) {
        val savedIdx = selectedColumnKey?.let { key -> columns.indexOfFirst { it.key == key } } ?: -1
        if (savedIdx in columns.indices) {
            savedIdx
        } else {
            columns.indexOfLast { it.totalCount > 0 }.takeIf { it >= 0 } ?: -1
        }
    }

    val progress = remember(columns) { Animatable(0f) }
    LaunchedEffect(columns) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        )
    }

    val hasAnyData = columns.any { it.totalCount > 0 }
    val maxSingle = columns.maxOfOrNull { max(it.interceptCount, it.requestCount) }?.coerceAtLeast(1) ?: 1
    val yTickTop = niceAxisMax(maxSingle)
    val yTickMid = yTickTop / 2

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ChartLegendDot(color = palette.intercept, label = homeResources.getString(R.string.i18n_home_blocks))
            ChartLegendDot(color = palette.request, label = homeResources.getString(R.string.i18n_home_requests))
            val selectedCol = columns.getOrNull(selectedIndex)
            if (selectedCol != null && hasAnyData) {
                LiquidGlassContainer(
                    shape = RoundedCornerShape(14.dp),
                    variant = LiquidGlassPolicy.GlassVariant.Regular,
                    elevation = 4.dp,
                    borderWidth = 0.75.dp,
                ) {
                    Text(
                        text = homeResources.getString(
                            R.string.i18n_home_blocks_requests,
                            selectedCol.label,
                            selectedCol.interceptCount.toString(),
                            selectedCol.requestCount.toString(),
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        if (!hasAnyData) {
            EmptyChartBox(
                text = homeResources.getString(R.string.i18n_home_no_local_records_for_this_range_yet),
                semantic = semanticSummary,
            )
            return@Column
        }

        val highlightTrack = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        val mutedBar = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            // Left Y-axis numeric ticks
            Column(
                modifier = Modifier
                    .width(28.dp)
                    .height(168.dp)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "$yTickTop",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = "$yTickMid",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .semantics { contentDescription = semanticSummary }
                        .pointerInput(columns) {
                            detectTapGestures { offset ->
                                if (columns.isNotEmpty()) {
                                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * columns.size)
                                        .toInt()
                                        .coerceIn(0, columns.lastIndex)
                                    val key = columns[idx].key
                                    if (key != selectedColumnKey) {
                                        LiquidGlassHaptics.segmentTick(view)
                                        selectedColumnKey = key
                                    }
                                }
                            }
                        }
                        .pointerInput(columns) {
                            detectDragGestures { change, _ ->
                                if (columns.isNotEmpty()) {
                                    change.consume()
                                    val idx = ((change.position.x / size.width.coerceAtLeast(1)) * columns.size)
                                        .toInt()
                                        .coerceIn(0, columns.lastIndex)
                                    val key = columns[idx].key
                                    if (key != selectedColumnKey) {
                                        LiquidGlassHaptics.segmentTick(view)
                                        selectedColumnKey = key
                                    }
                                }
                            }
                        },
                ) {
                    val topY = 8.dp.toPx()
                    val bottomY = size.height - 6.dp.toPx()
                    val chartH = (bottomY - topY).coerceAtLeast(20f)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

                    // Horizontal guide lines (top, mid, baseline)
                    drawLine(
                        color = palette.gridLine,
                        start = Offset(0f, topY),
                        end = Offset(size.width, topY),
                        strokeWidth = 1f,
                        pathEffect = dash,
                    )
                    drawLine(
                        color = palette.gridLine,
                        start = Offset(0f, topY + chartH * 0.5f),
                        end = Offset(size.width, topY + chartH * 0.5f),
                        strokeWidth = 1f,
                        pathEffect = dash,
                    )
                    drawLine(
                        color = palette.gridLine,
                        start = Offset(0f, bottomY),
                        end = Offset(size.width, bottomY),
                        strokeWidth = 1.2f,
                    )

                    if (columns.isEmpty()) return@Canvas

                    val slotW = size.width / columns.size
                    val barW = (slotW * 0.28f).coerceIn(7.dp.toPx(), 16.dp.toPx())
                    val gap = (barW * 0.25f).coerceAtLeast(2.dp.toPx())
                    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    val anim = progress.value

                    columns.forEachIndexed { idx, col ->
                        val cx = slotW * (idx + 0.5f)
                        val isSelected = idx == selectedIndex

                        if (isSelected) {
                            drawRoundRect(
                                color = highlightTrack,
                                topLeft = Offset(cx - slotW * 0.42f, topY),
                                size = Size(slotW * 0.84f, chartH),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            )
                        }

                        val leftX = cx - gap * 0.5f - barW
                        val rightX = cx + gap * 0.5f

                        val intH = if (col.interceptCount == 0) {
                            2.dp.toPx()
                        } else {
                            ((col.interceptCount.toFloat() / yTickTop.toFloat()) * chartH * anim)
                                .coerceAtLeast(4.dp.toPx())
                        }
                        drawRoundRect(
                            color = if (col.interceptCount == 0) mutedBar else palette.intercept,
                            topLeft = Offset(leftX, bottomY - intH),
                            size = Size(barW, intH),
                            cornerRadius = corner,
                        )

                        val reqH = if (col.requestCount == 0) {
                            2.dp.toPx()
                        } else {
                            ((col.requestCount.toFloat() / yTickTop.toFloat()) * chartH * anim)
                                .coerceAtLeast(4.dp.toPx())
                        }
                        drawRoundRect(
                            color = if (col.requestCount == 0) mutedBar else palette.request,
                            topLeft = Offset(rightX, bottomY - reqH),
                            size = Size(barW, reqH),
                            cornerRadius = corner,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    columns.forEachIndexed { idx, col ->
                        val isSelected = idx == selectedIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .semantics {
                                    selected = isSelected
                                }
                                .clickable(role = Role.RadioButton) {
                                    if (col.key != selectedColumnKey) {
                                        LiquidGlassHaptics.segmentTick(view)
                                        selectedColumnKey = col.key
                                    }
                                }
                                .padding(horizontal = 1.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = col.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        val selectedCol = columns.getOrNull(selectedIndex)
        if (selectedCol != null) {
            Text(
                text = homeResources.getString(
                    R.string.i18n_home_blocks_usage_requests,
                    selectedCol.fullLabel,
                    selectedCol.interceptCount.toString(),
                    selectedCol.requestCount.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (selectedCol.requestCount > 0 || selectedCol.interceptCount > 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (selectedCol.requestCount > 0) {
                        LiquidGlassTonalButton(
                            onClick = { openPeriod(selectedIndex, false) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = homeResources.getString(
                                    R.string.i18n_home_view_period_requests,
                                    selectedCol.requestCount.toString(),
                                ),
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(16.dp),
                                contentDescription = null,
                            )
                        }
                    }
                    if (selectedCol.interceptCount > 0) {
                        LiquidGlassTonalButton(
                            onClick = { openPeriod(selectedIndex, true) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = homeResources.getString(
                                    R.string.i18n_home_view_period_blocks,
                                    selectedCol.interceptCount.toString(),
                                ),
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(16.dp),
                                contentDescription = null,
                            )
                        }
                    }
                }
            }
        }

        TextButton(
            onClick = { detailsExpanded = !detailsExpanded },
            modifier = Modifier.semantics {
                contentDescription = if (detailsExpanded) {
                    homeResources.getString(R.string.i18n_home_hide_bar_chart_details)
                } else {
                    homeResources.getString(R.string.i18n_home_show_bar_chart_details)
                }
            },
        ) {
            Text(
                if (detailsExpanded) {
                    homeResources.getString(R.string.i18n_home_hide_details)
                } else {
                    homeResources.getString(R.string.i18n_home_show_details)
                },
            )
        }
        AnimatedVisibility(visible = detailsExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                textRows.forEach { row ->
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

/**
 * Clean 2D flat line trend chart with period comparison header,
 * crisp min/max indicators, interactive node selection (including missing-sample slots),
 * and accessible text breakdown.
 */
@Composable
internal fun RhythmLineTrendChart(
    presentation: DigitalSelfDisciplineReviewPresentation.TrendPresentation,
    accentColor: Color,
    palette: AnalyticsPalette,
    modifier: Modifier = Modifier,
    scopeKey: String = "",
) {
    val homeResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    val saveKey = remember(scopeKey, presentation.metric, presentation.points.size) {
        scopeKey.ifBlank { "${presentation.metric.name}_${presentation.points.size}" }
    }
    var selectedPointIndex by rememberSaveable(saveKey) { mutableIntStateOf(-1) }
    var detailsExpanded by rememberSaveable(saveKey) { mutableStateOf(false) }
    val view = LocalView.current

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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useThreeColumns = maxWidth >= 330.dp && fontScale <= 1.3f
            if (useThreeColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrendSummaryCell(
                        label = homeResources.getString(R.string.i18n_home_current_average),
                        value = presentation.currentAverageText,
                        accent = accentColor,
                        modifier = Modifier.weight(1f),
                    )
                    TrendSummaryCell(
                        label = homeResources.getString(R.string.i18n_home_previous_period),
                        value = presentation.previousAverageText,
                        accent = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TrendSummaryCell(
                        label = homeResources.getString(R.string.i18n_home_change),
                        value = presentation.deltaText,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TrendSummaryCell(
                            label = homeResources.getString(R.string.i18n_home_current_average),
                            value = presentation.currentAverageText,
                            accent = accentColor,
                            modifier = Modifier.weight(1f),
                        )
                        TrendSummaryCell(
                            label = homeResources.getString(R.string.i18n_home_previous_period),
                            value = presentation.previousAverageText,
                            accent = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TrendSummaryCell(
                        label = homeResources.getString(R.string.i18n_home_change),
                        value = presentation.deltaText,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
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
            EmptyChartBox(
                text = DigitalSelfDisciplineReviewPresentation.emptyText,
                semantic = presentation.semanticSummary,
            )
            return@Column
        }

        val validValues = presentation.points.mapNotNull { it.value }
        val minValue = validValues.min()
        val maxValue = validValues.max()
        val missingSlots = presentation.points.count { it.value == null }

        if (missingSlots > 0) {
            Text(
                text = homeResources.getString(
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
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = homeResources.getString(
                    R.string.i18n_home_high,
                    DigitalSelfDisciplineReviewPresentation.formatTrendValue(maxValue, presentation.metric),
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = homeResources.getString(
                    R.string.i18n_home_low,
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
            LiquidGlassContainer(
                shape = RoundedCornerShape(14.dp),
                variant = LiquidGlassPolicy.GlassVariant.Regular,
                elevation = 4.dp,
                borderWidth = 0.75.dp,
            ) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_selected, selectedPt.label, valText) +
                        if (selectedPt.sampleCount > 1) {
                            homeResources.getString(
                                R.string.i18n_home_mean_of_samples,
                                selectedPt.sampleCount.toString(),
                            )
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = if (selectedPt.value != null) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        val dotCenterColor = MaterialTheme.colorScheme.surfaceContainer

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .semantics { contentDescription = presentation.semanticSummary }
                .pointerInput(presentation.points) {
                    detectTapGestures { offset ->
                        if (presentation.points.size > 1) {
                            val pad = 12.dp.toPx()
                            val span = (size.width - pad * 2).coerceAtLeast(1f)
                            val nextIdx = (((offset.x - pad) / span) * presentation.points.lastIndex)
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
                            val pad = 12.dp.toPx()
                            val span = (size.width - pad * 2).coerceAtLeast(1f)
                            val nextIdx = (((change.position.x - pad) / span) * presentation.points.lastIndex)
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
            val padX = 12.dp.toPx()
            val topY = 12.dp.toPx()
            val bottomY = size.height - 10.dp.toPx()
            val usableW = (size.width - padX * 2).coerceAtLeast(1f)
            val usableH = (bottomY - topY).coerceAtLeast(1f)
            val hasRange = maxValue > minValue
            val spanVal = max(maxValue - minValue, 1e-6)
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

            for (i in 0..2) {
                val y = topY + usableH * (i / 2f)
                drawLine(
                    color = palette.gridLine,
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

            val coords = points.mapIndexed { idx, pt ->
                val value = pt.value ?: return@mapIndexed null
                val normY = if (!hasRange) 0.5f else ((value - minValue) / spanVal).toFloat()
                Offset(xFor(idx), bottomY - normY * usableH)
            }

            if (effectiveSelectedIndex in points.indices) {
                val selX = xFor(effectiveSelectedIndex)
                val selHasValue = coords[effectiveSelectedIndex] != null
                drawLine(
                    color = if (selHasValue) accentColor.copy(alpha = 0.35f) else palette.gridLine,
                    start = Offset(selX, topY),
                    end = Offset(selX, bottomY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = dash,
                )
            }

            coords.zipWithNext { a, b ->
                if (a != null && b != null) drawLine(accentColor, a, b, 2.6.dp.toPx())
            }

            points.forEachIndexed { idx, _ ->
                val pt = coords[idx]
                val isSelected = idx == effectiveSelectedIndex
                if (pt == null) {
                    drawCircle(
                        color = if (isSelected) palette.gridLine.copy(alpha = 1f) else palette.gridLine,
                        radius = if (isSelected) 3.5.dp.toPx() else 2.dp.toPx(),
                        center = Offset(xFor(idx), bottomY),
                    )
                } else if (isSelected) {
                    drawCircle(color = accentColor, radius = 5.5.dp.toPx(), center = pt)
                    drawCircle(color = dotCenterColor, radius = 2.4.dp.toPx(), center = pt)
                } else {
                    drawCircle(color = accentColor, radius = 3.2.dp.toPx(), center = pt)
                }
            }
        }

        val maxAxisLabels = if (fontScale >= 1.5f) 3 else 4
        val labels = DigitalSelfDisciplineReviewPresentation
            .xAxisLabels(presentation.points, maxLabels = maxAxisLabels)
            .map(::compactTrendAxisLabel)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = if (labels.size == 1) Arrangement.Center else Arrangement.SpaceBetween,
        ) {
            labels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        TextButton(
            onClick = { detailsExpanded = !detailsExpanded },
            modifier = Modifier.semantics {
                contentDescription = if (detailsExpanded) {
                    homeResources.getString(R.string.i18n_home_hide_trend_details)
                } else {
                    homeResources.getString(R.string.i18n_home_show_trend_details)
                }
            },
        ) {
            Text(
                if (detailsExpanded) {
                    homeResources.getString(R.string.i18n_home_hide_trend_details)
                } else {
                    homeResources.getString(R.string.i18n_home_show_trend_details)
                },
            )
        }
        AnimatedVisibility(visible = detailsExpanded) {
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

/**
 * Clean 2D flat donut chart paired with clean ranked progress rows.
 */
@Composable
internal fun BreakdownDonutSection(
    slices: List<HomeDashboardPolicy.RingSlice>,
    openSlice: (HomeDashboardPolicy.RingSlice) -> Unit,
    semanticSummary: String,
    emptyText: String,
    palette: AnalyticsPalette,
    modifier: Modifier = Modifier,
    scopeKey: String = "",
) {
    val homeResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    val view = LocalView.current
    val saveKey = remember(scopeKey) { scopeKey.ifBlank { "breakdown" } }
    var selectedKey by rememberSaveable(saveKey) { mutableStateOf<String?>(null) }
    val selectedSlice = slices.firstOrNull { it.key == selectedKey } ?: slices.firstOrNull()
    val totalCount = slices.sumOf { it.count }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (slices.isEmpty()) {
            EmptyChartBox(text = emptyText, semantic = semanticSummary)
            return@Column
        }

        val donut: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .semantics { contentDescription = semanticSummary },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val strokeW = 14.dp.toPx()
                    val diameter = min(size.width, size.height) - strokeW
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    var startAngle = -90f
                    val gapDeg = if (slices.size > 1) 2.5f else 0f

                    slices.forEach { slice ->
                        val rawSweep = (slice.share * 360f).coerceAtLeast(3f)
                        val sweep = (rawSweep - gapDeg).coerceAtLeast(1.5f)
                        val isSelected = slice.key == selectedSlice?.key
                        val color = palette.sliceColors[slice.accent] ?: palette.request
                        drawArc(
                            color = if (isSelected) color else color.copy(alpha = 0.72f),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(
                                width = if (isSelected) strokeW + 2.dp.toPx() else strokeW,
                                cap = StrokeCap.Butt,
                            ),
                        )
                        startAngle += rawSweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$totalCount",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = homeResources.getString(R.string.i18n_home_total),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val selectedDetails: @Composable (Modifier) -> Unit = { detailsModifier ->
            Column(
                modifier = detailsModifier,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_selected_alt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = selectedSlice?.label ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selectedSlice != null) {
                    val sliceColor = palette.sliceColors[selectedSlice.accent] ?: palette.request
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = selectedSlice.shareText,
                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = sliceColor,
                        )
                        Text(
                            text = homeResources.getString(R.string.i18n_home_count, selectedSlice.count.toString()),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackSummary = maxWidth < 290.dp || fontScale >= 1.65f
            if (stackSummary) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    donut()
                    selectedDetails(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    donut()
                    selectedDetails(Modifier.weight(1f))
                }
            }
        }

        if (selectedSlice != null) {
            LiquidGlassTonalButton(
                onClick = { openSlice(selectedSlice) },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = homeResources.getString(
                        R.string.i18n_home_open_matching_records_for,
                        selectedSlice.label,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
            }
        }

        // Ranked horizontal bars
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slices.forEach { slice ->
                val isSelected = slice.key == selectedSlice?.key
                val sliceColor = palette.sliceColors[slice.accent] ?: palette.request
                val animatedShare by animateFloatAsState(
                    targetValue = slice.share.coerceIn(0.02f, 1f),
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                    label = "bar_${slice.key}",
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        sliceColor.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .semantics {
                            selected = isSelected
                            stateDescription = if (isSelected) {
                                homeResources.getString(R.string.i18n_pages_selected, slice.label)
                            } else {
                                homeResources.getString(R.string.i18n_pages_not_selected, slice.label)
                            }
                        }
                        .clickable(role = Role.RadioButton) {
                            if (slice.key != selectedKey) {
                                LiquidGlassHaptics.segmentTick(view)
                                selectedKey = slice.key
                            }
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(sliceColor),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = homeResources.getString(
                                    R.string.i18n_home_count_alt,
                                    slice.count.toString(),
                                    slice.shareText,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (isSelected) sliceColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedShare)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(sliceColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChartBox(
    text: String,
    semantic: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .semantics { contentDescription = semantic }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TrendSummaryCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun compactTrendAxisLabel(raw: String): String {
    val trimmed = raw.trim()
    val spaceIdx = trimmed.indexOf(' ')
    // In Today view, trend labels have format "MM-dd HH:mm"; show compact "HH:mm" on the axis.
    return if (spaceIdx > 0 && spaceIdx < trimmed.lastIndex) {
        trimmed.substring(spaceIdx + 1)
    } else {
        trimmed
    }
}

private fun niceAxisMax(rawMax: Int): Int {
    if (rawMax <= 2) return 2
    if (rawMax <= 4) return 4
    if (rawMax <= 6) return 6
    if (rawMax <= 10) return 10
    val step = when {
        rawMax <= 20 -> 4
        rawMax <= 50 -> 10
        rawMax <= 100 -> 20
        else -> 50
    }
    return ((rawMax + step - 1) / step) * step
}
