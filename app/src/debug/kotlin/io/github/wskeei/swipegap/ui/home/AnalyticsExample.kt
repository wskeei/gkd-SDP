package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.ui.component.FullscreenDialog
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.ReviewMetric
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun AnalyticsExampleEntry() {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text("查看示例")
    }
    if (open) {
        FullscreenDialog(onDismissRequest = { open = false }) {
            AnalyticsExampleScreen(onClose = { open = false })
        }
    }
}

/** A separate, clearly labelled sandbox. Never share filters or records with HomeVm. */
@Composable
internal fun AnalyticsExampleScreen(onClose: () -> Unit) {
    var range by remember { mutableStateOf(Range.Today) }
    var metric by remember { mutableStateOf(ReviewMetric.USAGE_GAP) }
    var tab by remember { mutableStateOf(HomeDashboardPolicy.BreakdownTab.TopApps) }
    val example by produceState<HomeDashboardPolicy.HomeDashboardSnapshot?>(null, range) {
        value = withContext(Dispatchers.Default) { analyticsExample(range) }
    }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding().padding(horizontal = itemHorizontalPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "示例数据",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) { Text("返回我的记录") }
            }
            val sample = example
            if (sample == null) {
                Text("正在生成示例…")
                return@Column
            }
            AnalyticsDashboard(
                snapshot = sample,
                range = range,
                trend = metric,
                breakdown = tab,
                onRange = { range = it },
                onTrend = { metric = it },
                onBreakdown = { tab = it },
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        }
    }
}

/** Fixed synthetic days for reproducible previews; no clock, DAO, device names or network. */
internal fun analyticsExample(range: Range): HomeDashboardPolicy.HomeDashboardSnapshot {
    val today = LocalDate.of(2026, 12, 13)
    val zone = ZoneOffset.UTC
    val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val minute = 60_000L
    val day = 1_440L * minute
    val boundary = dayStart - (range.days - 1) * day
    val names = listOf("短视频", "资讯", "短视频", "阅读", "短视频", "社交", "购物")
    val requests = mutableListOf<UsageReviewRow>()
    val events = mutableListOf<SelfControlAttemptEvent>()
    val latest = mutableMapOf<String, Long>()
    val hours = listOf(0, 6, 8, 10, 11, 12, 13, 14, 15, 16, 17, 18, 18, 18, 19, 19, 20, 20, 21, 22, 23)
    for (d in (range.days.toInt() * 2 - 1) downTo 0) {
        val start = dayStart - d * day
        repeat(8 - d % 5) { i ->
            val name = names[(i + d) % names.size]
            requests += UsageReviewRow(
                id = requests.size.toLong(),
                appId = "sample.$name",
                appName = name,
                tagNames = listOf(if (i % 3 == 0) "查资料" else "休息"),
                requestedDurationMinutes = 10,
                requestedAt = start + (8 + 2 * i) * 60L * minute,
                endReason = if (i % 3 == 0) {
                    UsageGuardRecord.END_REASON_USER_TERMINATED
                } else {
                    UsageGuardRecord.END_REASON_EXPIRED
                },
                requestGapMs = (15 + (i * 17 + d * 11) % 61) * minute,
            )
        }
        hours.forEachIndexed { i, hour ->
            if ((i * 5 + d) % hours.size >= hours.size - (d * 5) % 16) return@forEachIndexed
            val name = names[(i + d) % names.size]
            val kind = when (i % 9) {
                3 -> SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED
                4, 5 -> SelfControlAttempt.KIND_SELECTOR_INTERCEPT
                8 -> SelfControlAttempt.KIND_FOCUS_INTERCEPT
                else -> SelfControlAttempt.KIND_APP_BLOCKER
            }
            val key = "sample:$kind:$name"
            val time = start + (hour * 60 + i) * minute
            events += SelfControlAttemptEvent(
                id = events.size.toLong(),
                eventKey = key,
                eventKind = kind,
                subjectId = "sample.$name",
                subjectLabel = name,
                occurredAt = time,
                intervalMs = latest.put(key, time)?.let { time - it },
            )
        }
    }
    val (rows, previousRows) = requests.partition { it.requestedAt >= boundary }
    val (current, previous) = events.partition { it.occurredAt >= boundary }
    val records = rows.map { row ->
        val start = row.requestedAt
        val duration = row.requestedDurationMinutes * minute
        val early = row.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED
        UsageGuardRecord(
            id = row.id,
            appId = row.appId,
            appName = row.appName,
            tagNames = row.tagNames,
            reasonText = "",
            requestedDurationMinutes = row.requestedDurationMinutes,
            requestedAt = start,
            grantedAt = start,
            expiresAt = start + duration,
            endedAt = start + if (early) duration / 2 else duration,
            endReason = row.endReason,
            lastUsageEndedAt = row.requestGapMs?.let { start - it },
            requestGapMs = row.requestGapMs,
        )
    }
    return HomeDashboardPolicy.summarize(
        range = range,
        today = today,
        zoneId = zone,
        currentUsageRows = rows,
        currentInterceptEvents = current,
        previousUsageRows = previousRows,
        previousInterceptEvents = previous,
        currentUsageRecords = records,
        nowEpochMs = dayStart + day - 1,
    )
}
