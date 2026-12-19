package io.github.wskeei.swipegap.ui.home

import androidx.compose.ui.platform.LocalResources
import io.github.wskeei.swipegap.R
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalTime

@Serializable
data object SleepEstimateRoute : NavKey

@Composable
fun SleepEstimatePage() {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val appContext = LocalContext.current.applicationContext
    val vm = viewModel { SleepEstimateVm(SleepEstimateRepository(appContext)) }
    val state by vm.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val languageTags = homeResources.configuration.locales.toLanguageTags()
    LaunchedEffect(lifecycleOwner, vm, languageTags) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.refresh() }
    }

    fun goBack() {
        if (state.draft != null) vm.closeEditor() else mainVm.popPage()
    }

    BackHandler(enabled = state.draft != null || state.saving, onBack = {
        if (!state.saving) goBack()
    })
    LiquidGlassScaffold(topBar = {
        PerfTopAppBar(
            title = { Text(homeResources.getString(R.string.i18n_home_sleep_estimates)) },
            navigationIcon = {
                PerfIconButton(
                    imageVector = PerfIcon.ArrowBack,
                    contentDescription = homeResources.getString(R.string.i18n_home_back),
                    enabled = !state.saving,
                    onClick = ::goBack,
                )
            },
            actions = {
                TextButton(onClick = vm::refresh, enabled = !state.loading && !state.saving) {
                    Text(homeResources.getString(R.string.i18n_home_refresh))
                }
            },
        )
    }) { padding ->
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.liquidGlassContentWidth(),
                contentPadding = PaddingValues(
                    start = itemHorizontalPadding,
                    end = itemHorizontalPadding,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item("context") {
                    SleepHelpCard(state, onToggle = vm::setTracking)
                }
                if (state.loading) item("loading") {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (state.loadError) item("load-error") {
                    LiquidGlassGroupedCard {
                        Text(
                            text = homeResources.getString(R.string.i18n_home_could_not_read_the_latest_records_tap),
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                val data = state.data
                if (data != null) {
                    item("trend") {
                        SleepTrendCard(data.trend)
                    }
                    item("records-heading") { SleepSectionHeading(homeResources.getString(R.string.i18n_home_last_14_days_grouped_by_wake_date)) }
                    if (data.rows.isEmpty() && !state.loading && !state.loadError) item("empty") {
                        Text(
                            text = homeResources.getString(R.string.i18n_home_no_records_yet),
                            modifier = Modifier.padding(8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(data.rows, key = { it.day.wakeDate.toEpochDay() }) { row ->
                        val draft = state.draft?.takeIf { it.wakeDate == row.day.wakeDate }
                        SleepRecordCard(
                            row = row,
                            draft = draft,
                            saving = state.saving,
                            editError = state.editError,
                            onEdit = { vm.edit(row) },
                            onChange = vm::changeDraft,
                            onCancel = vm::closeEditor,
                            onSave = vm::save,
                            onReset = { vm.reset(row.day.wakeDate) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepHelpCard(state: SleepEstimateUiState, onToggle: (Boolean) -> Unit) {
    val homeResources = LocalResources.current
    LiquidGlassGroupedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(homeResources.getString(R.string.i18n_home_phone_inactivity_is_not_the_same_as), style = MaterialTheme.typography.titleMedium)
            Text(
                text = homeResources.getString(R.string.i18n_home_estimates_use_a_long_overnight_break_and),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = homeResources.getString(R.string.i18n_home_recording_starts_when_enabled_if_swipegap_stops),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val data = state.data
            if (data != null && !data.supportsAutomatic) {
                Text(
                    homeResources.getString(R.string.i18n_home_automatic_estimates_require_a_secure_screen_lock),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.trackingError) {
                Text(homeResources.getString(R.string.i18n_home_could_not_update_automatic_recording_try_again), color = MaterialTheme.colorScheme.error)
            }
        }
        val data = state.data
        if (data != null) {
            LiquidGlassInsetDivider()
            val enabled = !state.saving && !state.loading && (data.supportsAutomatic || data.trackingEnabled)
            TextSwitch(
                title = homeResources.getString(R.string.i18n_home_automatic_estimate),
                checked = data.trackingEnabled,
                onCheckedChange = onToggle,
                enabled = enabled,
                onClick = if (enabled) ({ onToggle(!data.trackingEnabled) }) else null,
            )
        }
    }
}

@Composable
private fun SleepSectionHeading(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SleepTrendCard(trend: SleepTrendPresentation) {
    val homeResources = LocalResources.current
    SleepSectionHeading(homeResources.getString(R.string.i18n_home_last_7_days))
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val mean = trend.meanMinutes
            Text(
                text = if (mean == null) homeResources.getString(R.string.i18n_home_no_complete_records) else homeResources.getString(R.string.i18n_home_average, sleepDurationLabel(mean)),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = homeResources.getString(R.string.i18n_home_complete_days_missing_days_are_excluded_from, trend.completeCount.toString(), trend.oldestFirst.size.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (mean != null) trend.oldestFirst.forEach { row ->
                val minutes = row.minutes
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(row.dateLabel, style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = minutes?.let(::sleepDurationLabel) ?: homeResources.getString(R.string.i18n_home_no_record),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val accent = if (row.day.source == SleepEstimateSource.MANUAL) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        if (minutes != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth((minutes / 1440f).coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepRecordCard(
    row: SleepDayPresentation,
    draft: SleepCorrectionDraft?,
    saving: Boolean,
    editError: String?,
    onEdit: () -> Unit,
    onChange: ((SleepCorrectionDraft) -> SleepCorrectionDraft) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
) {
    val homeResources = LocalResources.current
    val manual = row.day.source == SleepEstimateSource.MANUAL
    val source = when (row.day.source) {
        SleepEstimateSource.AUTOMATIC -> homeResources.getString(R.string.i18n_home_automatic_estimate)
        SleepEstimateSource.MANUAL -> homeResources.getString(R.string.i18n_home_manually_edited)
        SleepEstimateSource.MISSING -> if (row.bedtimeLabel == null && row.wakeTimeLabel == null) {
            homeResources.getString(R.string.i18n_home_not_recorded)
        } else {
            homeResources.getString(R.string.i18n_home_incomplete_record)
        }
    }
    LiquidGlassGroupedCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text("${row.dateLabel} · $source", style = MaterialTheme.typography.titleSmall)
                val duration = row.minutes?.let(::sleepDurationLabel)
                if (duration != null) {
                    Text(duration, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (draft == null) TextButton(onClick = onEdit, enabled = !saving) {
                Text(if (row.minutes == null) homeResources.getString(R.string.i18n_home_add_record) else homeResources.getString(R.string.i18n_home_edit_alt))
            }
        }
        if (draft == null) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val bed = if (manual) homeResources.getString(R.string.i18n_home_bedtime) else homeResources.getString(R.string.i18n_home_last_phone_use)
                val wake = if (manual) homeResources.getString(R.string.i18n_home_wake_time) else homeResources.getString(R.string.i18n_home_first_unlock)
                Text(homeResources.getString(R.string.i18n_home_occurrences_alt_alt, bed, row.bedtimeLabel ?: homeResources.getString(R.string.i18n_home_not_recorded)), style = MaterialTheme.typography.bodySmall)
                Text(homeResources.getString(R.string.i18n_home_occurrences_alt_alt_alt, wake, row.wakeTimeLabel ?: homeResources.getString(R.string.i18n_home_not_recorded)), style = MaterialTheme.typography.bodySmall)
            }
        } else {
            LiquidGlassInsetDivider()
            SleepCorrectionEditor(draft, saving, manual, editError, onChange, onCancel, onSave, onReset)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepCorrectionEditor(
    draft: SleepCorrectionDraft,
    saving: Boolean,
    canReset: Boolean,
    editError: String?,
    onChange: ((SleepCorrectionDraft) -> SleepCorrectionDraft) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    var confirmReset by remember(draft.wakeDate) { mutableStateOf(false) }
    fun pickTime(time: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(context, { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) }, time.hour, time.minute, true)
            .show()
    }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(homeResources.getString(R.string.i18n_home_bedtime_date), style = MaterialTheme.typography.titleSmall)
        val dates = remember(draft.wakeDate) { listOf(draft.wakeDate.minusDays(1), draft.wakeDate) }
        LiquidGlassSegmentedControl(
            items = dates,
            selectedIndex = dates.indexOf(draft.bedtimeDate).coerceAtLeast(0),
            labelProvider = ::sleepDayLabel,
            onSelect = { _, day -> if (!saving) onChange { it.copy(bedtimeDate = day) } },
        )
        LiquidGlassTonalButton(
            onClick = {
                pickTime(draft.bedtime ?: LocalTime.of(23, 0)) { newTime ->
                    onChange { it.copy(bedtime = newTime) }
                }
            },
            enabled = !saving,
        ) { Text(homeResources.getString(R.string.i18n_home_bedtime_alt, draft.bedtime?.let(::sleepTimeLabel) ?: homeResources.getString(R.string.i18n_home_select_a_time))) }
        LiquidGlassTonalButton(
            onClick = {
                val now = Instant.now().atZone(draft.zone)
                val morning = LocalTime.of(7, 0)
                val suggestion = if (draft.wakeDate == now.toLocalDate()) minOf(morning, now.toLocalTime()) else morning
                pickTime(draft.wakeTime ?: suggestion) { newTime -> onChange { it.copy(wakeTime = newTime) } }
            },
            enabled = !saving,
        ) {
            Text(homeResources.getString(R.string.i18n_home_wake_time_on, sleepDayLabel(draft.wakeDate), draft.wakeTime?.let(::sleepTimeLabel) ?: homeResources.getString(R.string.i18n_home_select_a_time)))
        }
        if (editError != null) {
            Text(editError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onCancel, enabled = !saving) { Text(homeResources.getString(R.string.i18n_home_cancel)) }
            LiquidGlassButton(onClick = onSave, enabled = !saving && draft.hasBothTimes) { Text(homeResources.getString(R.string.i18n_home_save_times)) }
        }
        if (canReset) {
            if (confirmReset) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_clearing_your_edit_restores_the_automatic_estimate),
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = onReset, enabled = !saving) { Text(homeResources.getString(R.string.i18n_home_confirm_removal)) }
            } else {
                TextButton(onClick = { confirmReset = true }, enabled = !saving) { Text(homeResources.getString(R.string.i18n_home_clear_manual_edit)) }
            }
        }
    }
}
