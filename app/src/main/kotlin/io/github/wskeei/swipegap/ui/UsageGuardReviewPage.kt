package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineReviewPresentation
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineTrendChart
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import java.time.LocalDate
import java.time.ZoneId

sealed interface DigitalSelfDisciplineReviewUiState {
    data object Loading : DigitalSelfDisciplineReviewUiState
    data class Ready(val summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary) : DigitalSelfDisciplineReviewUiState
    data class Error(val message: String) : DigitalSelfDisciplineReviewUiState
}

class UsageGuardReviewVm : BaseViewModel() {
    private val repository by lazy { SelfControlIntervalRepository.fromDb() }
    private val rangeFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.Range.Today)
    private val reviewTypeFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest)
    private val interceptFilterFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All)
    private val metricFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO)

    val selectedRangeFlow = rangeFlow
    val selectedReviewTypeFlow = reviewTypeFlow
    val selectedInterceptFilterFlow = interceptFilterFlow
    val selectedMetricFlow = metricFlow

    private val todayFlow = localDayState(viewModelScope)

    val reviewUiStateFlow = combine(
        rangeFlow,
        reviewTypeFlow,
        interceptFilterFlow,
        metricFlow,
        todayFlow,
    ) { range, reviewType, interceptFilter, metric, today ->
        ReviewSelection(range, reviewType, interceptFilter, metric, today.date, today.zoneId)
    }.flatMapLatest { selection ->
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(selection.range, selection.today, selection.zoneId)
        val previousBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            selection.range,
            selection.today.minusDays(selection.range.days),
            selection.zoneId,
        )
        combine(
            repository.observeReviewSource(bounds.startAt, bounds.endAt),
            repository.observeReviewSource(previousBounds.startAt, previousBounds.endAt),
        ) { current, previous ->
            val previousSummary = DigitalSelfDisciplineReviewPolicy.summarize(
                usageRows = previous.usageRows,
                events = previous.interceptEvents,
                bounds = previousBounds,
                reviewType = selection.reviewType,
                interceptFilter = selection.interceptFilter,
                zoneId = selection.zoneId,
            )
            DigitalSelfDisciplineReviewPolicy.summarize(
                usageRows = current.usageRows,
                events = current.interceptEvents,
                bounds = bounds,
                reviewType = selection.reviewType,
                interceptFilter = selection.interceptFilter,
                zoneId = selection.zoneId,
                previousSummary = previousSummary,
            )
        }.map { summary ->
            DigitalSelfDisciplineReviewUiState.Ready(summary) as DigitalSelfDisciplineReviewUiState
        }.catch {
            emit(DigitalSelfDisciplineReviewUiState.Error(pagesText(R.string.i18n_pages_review_data_temporarily_unavailable)))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DigitalSelfDisciplineReviewUiState.Loading)

    fun updateRange(range: DigitalSelfDisciplineReviewPolicy.Range) = rangeFlow.update { range }

    fun updateReviewType(type: DigitalSelfDisciplineReviewPolicy.ReviewType) {
        reviewTypeFlow.update { type }
        metricFlow.update {
            DigitalSelfDisciplineReviewPresentation.defaultMetric(type)
        }
        if (type == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) {
            interceptFilterFlow.update { DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All }
        }
    }

    fun updateMetric(metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric) {
        if (reviewTypeFlow.value == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest &&
            metric != DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL
        ) {
            metricFlow.update { metric }
        }
    }

    fun updateInterceptFilter(filter: DigitalSelfDisciplineReviewPolicy.InterceptKindFilter) =
        interceptFilterFlow.update { filter }

    private data class ReviewSelection(
        val range: DigitalSelfDisciplineReviewPolicy.Range,
        val reviewType: DigitalSelfDisciplineReviewPolicy.ReviewType,
        val interceptFilter: DigitalSelfDisciplineReviewPolicy.InterceptKindFilter,
        val metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric,
        val today: LocalDate,
        val zoneId: ZoneId,
    )
}

@Serializable
data object UsageGuardReviewRoute : NavKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsageGuardReviewPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<UsageGuardReviewVm>()
    val selectedRange by vm.selectedRangeFlow.collectAsState()
    val selectedType by vm.selectedReviewTypeFlow.collectAsState()
    val selectedFilter by vm.selectedInterceptFilterFlow.collectAsState()
    val selectedMetric by vm.selectedMetricFlow.collectAsState()
    val reviewState by vm.reviewUiStateFlow.collectAsState()
    var selectedTab by remember(selectedType) {
        mutableIntStateOf(if (selectedType == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) 0 else 1)
    }

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(PerfIcon.ArrowBack, onClick = { mainVm.popPage() })
                },
                title = { Text(pageResources.getString(R.string.i18n_pages_self_discipline_review)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "filters") {
                Card(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).itemPadding(),
                    shape = LiquidGlassShapes.Card,
                    colors = surfaceCardColors,
                    border = liquidGlassContentBorder(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val reviewTypes = DigitalSelfDisciplineReviewPolicy.ReviewType.entries
                        LiquidGlassSegmentedControl(
                            items = reviewTypes,
                            selectedIndex = selectedTab.coerceIn(0, reviewTypes.lastIndex),
                            labelProvider = { it.label },
                            onSelect = { index, type ->
                                selectedTab = index
                                vm.updateReviewType(type)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                        Text(pageResources.getString(R.string.i18n_pages_review_range), style = MaterialTheme.typography.titleSmall)
                        val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
                        LiquidGlassSegmentedControl(
                            items = ranges,
                            selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                            labelProvider = { it.label },
                            onSelect = { _, range -> vm.updateRange(range) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                        if (DigitalSelfDisciplineReviewPresentation.showInterceptFilters(selectedType)) {
                            Text(pageResources.getString(R.string.i18n_pages_block_type), style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.entries.forEach { filter ->
                                    LiquidGlassChip(
                                        label = filter.label,
                                        selected = selectedFilter == filter,
                                        onClick = { vm.updateInterceptFilter(filter) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .semantics {
                                                stateDescription = if (selectedFilter == filter) pageResources.getString(R.string.i18n_pages_selected, filter.label) else pageResources.getString(R.string.i18n_pages_not_selected, filter.label)
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            when (val state = reviewState) {
                DigitalSelfDisciplineReviewUiState.Loading -> item(key = "loading") {
                    ReviewSectionCard(pageResources.getString(R.string.i18n_pages_loading_review_data), pageResources.getString(R.string.i18n_pages_statistics_are_generated_on_this_device)) {
                        Text(pageResources.getString(R.string.i18n_pages_please_wait), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                is DigitalSelfDisciplineReviewUiState.Error -> item(key = "error") {
                    ReviewSectionCard(pageResources.getString(R.string.i18n_pages_could_not_load_review), pageResources.getString(R.string.i18n_pages_usage_requests_still_work_normally)) {
                        Text(state.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                is DigitalSelfDisciplineReviewUiState.Ready -> {
                    val page = DigitalSelfDisciplineReviewPresentation.page(state.summary, selectedMetric)
                    item(key = "overview") { OverviewCard(page) }
                    item(key = "trend") {
                        ReviewSectionCard(pageResources.getString(R.string.i18n_pages_trend, page.trend.metricLabel), pageResources.getString(R.string.i18n_pages_uses_the_same_measure_for_both)) {
                            if (selectedType == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) {
                                val metrics = listOf(
                                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO to pageResources.getString(R.string.i18n_pages_break_to_use_ratio),
                                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP to pageResources.getString(R.string.i18n_pages_time_between_uses),
                                )
                                LiquidGlassSegmentedControl(
                                    items = metrics,
                                    selectedIndex = if (selectedMetric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO) 0 else 1,
                                    labelProvider = { it.second },
                                    onSelect = { _, (metric, _) -> vm.updateMetric(metric) },
                                )
                            }
                            DigitalSelfDisciplineTrendChart(page.trend)
                        }
                    }
                    page.distributions.forEach { (title, bars) ->
                        item(key = "distribution_$title") {
                            ReviewRankedBarList(title, bars)
                        }
                    }
                    item(key = "recent") { RecentRowsCard(page.recentRows) }
                }
            }
        }
    }
}

@Composable
private fun OverviewCard(page: DigitalSelfDisciplineReviewPresentation.PagePresentation) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ReviewSectionCard(pageResources.getString(R.string.i18n_pages_overview), page.coverage.text) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val compact = maxWidth < 600.dp
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    page.overview.chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            row.forEach { card -> MetricBlock(card.label, card.value, Modifier.weight(1f)) }
                            if (row.size == 1) MetricBlock("", "", Modifier.weight(1f))
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    page.overview.forEach { card -> MetricBlock(card.label, card.value, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ReviewRankedBarList(
    title: String,
    bars: List<DigitalSelfDisciplineReviewPresentation.RankedBar>,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ReviewSectionCard(title, pageResources.getString(R.string.i18n_pages_sorted_by_count_with_both_text)) {
        if (bars.isEmpty()) {
            Text(pageResources.getString(R.string.i18n_pages_no_distribution_data_in_this_range), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            bars.forEach { bar ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(bar.label, modifier = Modifier.weight(1f))
                        Text("${bar.countText} · ${bar.shareText}")
                    }
                    LinearProgressIndicator(
                        progress = { bar.share },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentRowsCard(rows: List<DigitalSelfDisciplineReviewPresentation.RecentRow>) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ReviewSectionCard(pageResources.getString(R.string.i18n_pages_recent_details), pageResources.getString(R.string.i18n_pages_shows_up_to_10_records_reasons)) {
        if (rows.isEmpty()) {
            Text(pageResources.getString(R.string.i18n_pages_no_records_in_this_range), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            rows.forEach { row ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(row.primaryText, fontWeight = FontWeight.SemiBold)
                    Text(row.secondaryText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ReviewSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).itemPadding(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun MetricBlock(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun UsageGuardReviewPagePreviewUsageData() {
    AppTheme { ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest, hasData = true)) }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun UsageGuardReviewPagePreviewUsageEmpty() {
    AppTheme { ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest, hasData = false)) }
}

@Preview(showBackground = true, widthDp = 600)
@Composable
private fun UsageGuardReviewPagePreviewInterceptData() {
    AppTheme { ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt, hasData = true)) }
}

@Preview(showBackground = true, widthDp = 600, fontScale = 2f, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun UsageGuardReviewPagePreviewWideDarkLargeText() {
    AppTheme(invertedTheme = true) {
        ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest, hasData = true))
    }
}

@Composable
private fun ReviewPreviewContent(summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val page = DigitalSelfDisciplineReviewPresentation.page(summary)
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { OverviewCard(page) }
        item {
            ReviewSectionCard(pageResources.getString(R.string.i18n_pages_trend, page.trend.metricLabel), pageResources.getString(R.string.i18n_pages_preview_with_sample_data)) {
                DigitalSelfDisciplineTrendChart(page.trend)
            }
        }
        page.distributions.forEach { (title, bars) ->
            item { ReviewRankedBarList(title, bars) }
        }
        item { RecentRowsCard(page.recentRows) }
    }
}

@Composable
private fun previewSummary(
    type: DigitalSelfDisciplineReviewPolicy.ReviewType,
    hasData: Boolean,
): DigitalSelfDisciplineReviewPolicy.ReviewSummary {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val zone = ZoneId.of("Asia/Shanghai")
    val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
        DigitalSelfDisciplineReviewPolicy.Range.Today,
        LocalDate.of(2026, 8, 4),
        zone,
    )
    val rows = if (type == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest && hasData) {
        listOf(
            UsageReviewRow(1L, "demo.reader", pageResources.getString(R.string.i18n_pages_reading_app), listOf(pageResources.getString(R.string.i18n_pages_study)), 30, bounds.startAt + 1_000L, 5, 90L * 60_000L),
            UsageReviewRow(2L, "demo.reader", pageResources.getString(R.string.i18n_pages_reading_app), listOf(pageResources.getString(R.string.i18n_pages_study), pageResources.getString(R.string.i18n_pages_other)), 45, bounds.startAt + 2_000L, 1, 150L * 60_000L),
        )
    } else {
        emptyList()
    }
    val events = if (type == DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt && hasData) {
        listOf(
            SelfControlAttemptEvent(1L, "demo.rule", SelfControlAttempt.KIND_SELECTOR_INTERCEPT, "demo.rule", pageResources.getString(R.string.i18n_pages_sample_rule), bounds.startAt + 1_000L, 30L * 60_000L),
            SelfControlAttemptEvent(2L, "demo.rule", SelfControlAttempt.KIND_SELECTOR_INTERCEPT, "demo.rule", pageResources.getString(R.string.i18n_pages_sample_rule), bounds.startAt + 2_000L, 45L * 60_000L),
        )
    } else {
        emptyList()
    }
    return DigitalSelfDisciplineReviewPolicy.summarize(
        usageRows = rows,
        events = events,
        bounds = bounds,
        reviewType = type,
        interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
        zoneId = zone,
    )
}
