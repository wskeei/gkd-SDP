package io.github.wskeei.swipegap.ui.home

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
    val mainVm = LocalMainViewModel.current
    val appContext = LocalContext.current.applicationContext
    val vm = viewModel { SleepEstimateVm(SleepEstimateRepository(appContext)) }
    val state by vm.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, vm) {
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
            title = { Text("睡眠估计") },
            navigationIcon = {
                PerfIconButton(
                    imageVector = PerfIcon.ArrowBack,
                    contentDescription = "返回",
                    enabled = !state.saving,
                    onClick = ::goBack,
                )
            },
            actions = {
                TextButton(onClick = vm::refresh, enabled = !state.loading && !state.saving) {
                    Text("刷新")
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
                            text = "未能读取最新记录，请点「刷新」重试。",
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
                    item("records-heading") { SleepSectionHeading("最近 14 天 · 按醒来日期") }
                    if (data.rows.isEmpty() && !state.loading && !state.loadError) item("empty") {
                        Text(
                            text = "暂时没有记录。",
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
    LiquidGlassGroupedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("手机停用时间不等于睡眠", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "结合晚间长时间停用与清晨持续使用估计。夜里短暂解锁或仅闹钟亮屏，不算起床。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "开启后才开始记录。SwipeGap 夜间退出可能漏记；只有解锁后的使用足够明确才生成估计。漏记可手动补记。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val data = state.data
            if (data != null && !data.supportsAutomatic) {
                Text(
                    "自动估计需要设置安全锁屏。你仍可手动补记。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.trackingError) {
                Text("未能更新自动记录开关，请重试。", color = MaterialTheme.colorScheme.error)
            }
        }
        val data = state.data
        if (data != null) {
            LiquidGlassInsetDivider()
            val enabled = !state.saving && !state.loading && (data.supportsAutomatic || data.trackingEnabled)
            TextSwitch(
                title = "自动估计",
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
    SleepSectionHeading("近 7 天")
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val mean = trend.meanMinutes
            Text(
                text = if (mean == null) "暂无完整记录" else "平均 ${sleepDurationLabel(mean)}",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "完整记录 ${trend.completeCount}/${trend.oldestFirst.size} 天，缺失不计入平均",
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
                            text = minutes?.let(::sleepDurationLabel) ?: "暂无记录",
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
    val manual = row.day.source == SleepEstimateSource.MANUAL
    val source = when (row.day.source) {
        SleepEstimateSource.AUTOMATIC -> "自动估计"
        SleepEstimateSource.MANUAL -> "手动修正"
        SleepEstimateSource.MISSING -> if (row.bedtimeLabel == null && row.wakeTimeLabel == null) {
            "未记录"
        } else {
            "记录不完整"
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
                Text(if (row.minutes == null) "补记" else "修正")
            }
        }
        if (draft == null) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val bed = if (manual) "入睡" else "最后停用"
                val wake = if (manual) "醒来" else "首次解锁"
                Text("$bed：${row.bedtimeLabel ?: "未记录"}", style = MaterialTheme.typography.bodySmall)
                Text("$wake：${row.wakeTimeLabel ?: "未记录"}", style = MaterialTheme.typography.bodySmall)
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
    val context = LocalContext.current
    var confirmReset by remember(draft.wakeDate) { mutableStateOf(false) }
    fun pickTime(time: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(context, { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) }, time.hour, time.minute, true)
            .show()
    }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("入睡日期", style = MaterialTheme.typography.titleSmall)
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
        ) { Text("入睡时间 ${draft.bedtime?.let(::sleepTimeLabel) ?: "请选择"}") }
        LiquidGlassTonalButton(
            onClick = {
                val now = Instant.now().atZone(draft.zone)
                val morning = LocalTime.of(7, 0)
                val suggestion = if (draft.wakeDate == now.toLocalDate()) minOf(morning, now.toLocalTime()) else morning
                pickTime(draft.wakeTime ?: suggestion) { newTime -> onChange { it.copy(wakeTime = newTime) } }
            },
            enabled = !saving,
        ) {
            Text("${sleepDayLabel(draft.wakeDate)}醒来 ${draft.wakeTime?.let(::sleepTimeLabel) ?: "请选择"}")
        }
        if (editError != null) {
            Text(editError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onCancel, enabled = !saving) { Text("取消") }
            LiquidGlassButton(onClick = onSave, enabled = !saving && draft.hasBothTimes) { Text("保存时间") }
        }
        if (canReset) {
            if (confirmReset) {
                Text(
                    text = "清除后将显示该日期仍可用的自动估计；没有估计时显示未记录。",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = onReset, enabled = !saving) { Text("确认清除") }
            } else {
                TextButton(onClick = { confirmReset = true }, enabled = !saving) { Text("清除手动修正") }
            }
        }
    }
}
