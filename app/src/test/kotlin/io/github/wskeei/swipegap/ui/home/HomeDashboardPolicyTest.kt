package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.ActionLog
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.time.LocalDate
import java.time.ZoneId

class HomeDashboardPolicyTest {
    private lateinit var previousLocale: Locale

    @Before
    fun selectChineseForExistingFixtures() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
    }

    @After
    fun restoreLocale() { Locale.setDefault(previousLocale) }

    @Test
    fun tabNameReflectsTheNewLocaleWithoutRecreatingTheEnum() {
        val tab = HomeDashboardPolicy.BreakdownTab.TopApps
        assertEquals("高频应用", tab.label)
        Locale.setDefault(Locale.US)
        assertEquals("Frequent apps", tab.label)
        assertEquals("Requests: 2; blocks: 3; abandoned: 4; automatic actions: 5.",
            HomePhrase.REQUESTS_BLOCKS_ABANDONED_AUTOMATIC_ACTIONS.text(2, 3, 4, 5))
    }

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 8, 12)

    @Test
    fun emptyStateProducesSixTodayPeriodsAndUnknownMetrics() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today,
            today,
            zone,
        )
        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = emptyList(),
            currentInterceptEvents = emptyList(),
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = bounds.endAt - 1L,
        )

        assertTrue(snapshot.isEmpty)
        assertEquals(6, snapshot.barColumns.size)
        assertEquals(listOf("凌晨", "上午", "午间", "下午", "晚间", "夜间"), snapshot.barColumns.map { it.label })
        assertEquals(0, snapshot.heroMetrics.interceptCount)
        assertEquals(0, snapshot.heroMetrics.requestCount)
        assertEquals("—", snapshot.heroMetrics.averageRatioText)
        assertEquals("—", snapshot.heroMetrics.averageGapText)
        assertEquals("—", snapshot.heroMetrics.averageInterceptIntervalText)
        assertEquals("平稳", snapshot.heroMetrics.peakPeriodLabel)
        assertTrue(snapshot.interceptSourceSlices.isEmpty())
        assertTrue(snapshot.topAppSlices.isEmpty())
        assertTrue(snapshot.requestTagSlices.isEmpty())
        assertEquals(6, snapshot.barTextRows.size)
    }

    @Test
    fun todayPeriodsAndBreakdownsAggregateAccurately() {
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val hourMs = 3_600_000L
        val minMs = 60_000L

        val usageRows = listOf(
            UsageReviewRow(
                id = 1L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松"),
                requestedDurationMinutes = 10,
                requestedAt = dayStart + 9 * hourMs, // 上午
                endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 60 * minMs, // ratio = 6.0
            ),
            UsageReviewRow(
                id = 2L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松", "查资料"),
                requestedDurationMinutes = 15,
                requestedAt = dayStart + 20 * hourMs, // 晚间
                endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                requestGapMs = 30 * minMs, // ratio = 2.0
            ),
        )
        val usageRecords = usageRows.map { row ->
            UsageGuardRecord(
                id = row.id,
                appId = row.appId,
                appName = row.appName,
                tagNames = row.tagNames,
                reasonText = "SENSITIVE_PRIVATE_REASON",
                requestedDurationMinutes = row.requestedDurationMinutes,
                grantMode = 1,
                requestedAt = row.requestedAt,
                grantedAt = row.requestedAt + 1_000L,
                expiresAt = row.requestedAt + row.requestedDurationMinutes * minMs,
                endedAt = row.requestedAt + 300_000L,
                endReason = row.endReason,
                lastUsageEndedAt = row.requestedAt - (row.requestGapMs ?: 0L),
                requestGapMs = row.requestGapMs,
            )
        }
        val interceptEvents = listOf(
            SelfControlAttemptEvent(
                id = 10L,
                eventKey = "app:video",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.example.video",
                subjectLabel = "短视频",
                occurredAt = dayStart + 19 * hourMs, // 晚间
                intervalMs = 45 * minMs,
            ),
            SelfControlAttemptEvent(
                id = 11L,
                eventKey = "selector:feed",
                eventKind = SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
                subjectId = "com.example.feed",
                subjectLabel = "信息流",
                occurredAt = dayStart + 20 * hourMs + 15 * minMs, // 晚间
                intervalMs = 30 * minMs,
            ),
            SelfControlAttemptEvent(
                id = 12L,
                eventKey = "url:browser",
                eventKind = SelfControlAttempt.KIND_URL_INTERCEPT,
                subjectId = "com.example.browser",
                subjectLabel = "浏览器",
                occurredAt = dayStart + 22 * hourMs, // 夜间
                intervalMs = null,
            ),
        )

        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = usageRows,
            currentInterceptEvents = interceptEvents,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = usageRecords,
            nowEpochMs = dayStart + 23 * hourMs,
        )

        assertFalse(snapshot.isEmpty)
        assertEquals(3, snapshot.heroMetrics.interceptCount)
        assertEquals(2, snapshot.heroMetrics.requestCount)
        assertEquals(25L, snapshot.heroMetrics.totalRequestedMinutes)
        assertEquals("4.0×", snapshot.heroMetrics.averageRatioText)
        assertEquals(2, snapshot.heroMetrics.validInterceptIntervals)

        val morning = snapshot.barColumns.first { it.key == "morning" }
        val evening = snapshot.barColumns.first { it.key == "evening" }
        val night = snapshot.barColumns.first { it.key == "night" }
        assertEquals(1, morning.requestCount)
        assertEquals(0, morning.interceptCount)
        assertEquals(1, evening.requestCount)
        assertEquals(2, evening.interceptCount)
        assertEquals(0, night.requestCount)
        assertEquals(1, night.interceptCount)

        assertEquals(3, snapshot.interceptSourceSlices.size)
        assertEquals("短视频", snapshot.topAppSlices.first().label)
        assertEquals(3, snapshot.topAppSlices.first().count)
        assertEquals("放松", snapshot.requestTagSlices.first().label)
        assertEquals(2, snapshot.requestTagSlices.first().count)

        // Ensure sensitive reason text never leaks into dashboard text or semantics
        val allText = buildString {
            append(snapshot.barSemanticSummary)
            append(snapshot.barTextRows.joinToString(" "))
            append(snapshot.heroMetrics.peakHintText)
            append(snapshot.usageRatioTrend.semanticSummary)
            append(snapshot.usageGapTrend.semanticSummary)
            append(snapshot.interceptIntervalTrend.semanticSummary)
            HomeDashboardPolicy.BreakdownTab.entries.forEach { tab ->
                append(snapshot.breakdownSemanticSummary(tab))
            }
        }
        assertFalse(allText.contains("SENSITIVE_PRIVATE_REASON"))
    }

    @Test
    fun sevenDayAndThirtyDayRangesCreateExpectedChronologicalColumns() {
        val sevenBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
            today,
            zone,
        )
        val sevenEvents = listOf(
            SelfControlAttemptEvent(
                id = 1L,
                eventKey = "app_blocker:a",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "app.a",
                subjectLabel = "应用A",
                occurredAt = sevenBounds.startAt + 3_600_000L,
                intervalMs = 600_000L,
            ),
            SelfControlAttemptEvent(
                id = 2L,
                eventKey = "app_blocker:a",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "app.a",
                subjectLabel = "应用A",
                occurredAt = sevenBounds.endAt - 3_600_000L,
                intervalMs = 1_200_000L,
            ),
        )
        val seven = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
            today = today,
            zoneId = zone,
            currentUsageRows = emptyList(),
            currentInterceptEvents = sevenEvents,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = sevenBounds.endAt - 1L,
        )
        assertFalse(seven.isEmpty)
        assertEquals(7, seven.barColumns.size)
        assertEquals("08-06", seven.barColumns.first().label)
        assertEquals("08-12", seven.barColumns.last().label)
        assertEquals(1, seven.barColumns.first().interceptCount)
        assertEquals(1, seven.barColumns.last().interceptCount)

        val thirtyBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays,
            today,
            zone,
        )
        val thirtyRows = listOf(
            UsageReviewRow(
                id = 10L,
                appId = "app.a",
                appName = "应用A",
                tagNames = listOf("测试"),
                requestedDurationMinutes = 10,
                requestedAt = thirtyBounds.startAt + 3_600_000L,
                endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 1_800_000L,
            ),
        )
        val thirty = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays,
            today = today,
            zoneId = zone,
            currentUsageRows = thirtyRows,
            currentInterceptEvents = sevenEvents,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = thirtyBounds.endAt - 1L,
        )
        assertFalse(thirty.isEmpty)
        assertEquals(6, thirty.barColumns.size)
        assertEquals(2, thirty.heroMetrics.interceptCount)
        assertEquals(1, thirty.heroMetrics.requestCount)
    }

    @Test
    fun topAppsBucketsOverflowBeyondFiveIntoOtherSlice() {
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val events = (1..7).map { idx ->
            SelfControlAttemptEvent(
                id = idx.toLong(),
                eventKey = "k$idx",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "app.$idx",
                subjectLabel = "应用$idx",
                occurredAt = dayStart + idx * 60_000L,
                intervalMs = 60_000L,
            )
        }
        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = emptyList(),
            currentInterceptEvents = events,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = dayStart + 3_600_000L,
        )

        assertEquals(6, snapshot.topAppSlices.size)
        assertEquals("其他", snapshot.topAppSlices.last().label)
        assertEquals(2, snapshot.topAppSlices.last().count)
    }

    @Test
    fun protectionReadinessCountsActivePillarsAccurately() {
        val none = HomeDashboardPolicy.evaluateProtectionReadiness(
            serviceRunning = false,
            usageGuardEnabled = false,
            focusModeActive = false,
            appBlockerActive = false,
            urlBlockerEnabled = false,
        )
        assertEquals(0, none.activePillarCount)
        assertEquals(0f, none.readinessFraction, 0.001f)

        val partial = HomeDashboardPolicy.evaluateProtectionReadiness(
            serviceRunning = true,
            usageGuardEnabled = true,
            focusModeActive = false,
            appBlockerActive = true,
            urlBlockerEnabled = false,
        )
        assertEquals(3, partial.activePillarCount)
        assertEquals(0.6f, partial.readinessFraction, 0.001f)
        assertEquals(listOf(true, true, false, true, false), partial.activePillars)
    }

    @Test
    fun focusInterceptsResistedOpensAutoActionsAndAppNameResolverWorkTogether() {
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val hourMs = 3_600_000L
        val minMs = 60_000L

        val usageRows = listOf(
            UsageReviewRow(
                id = 1L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松"),
                requestedDurationMinutes = 10,
                requestedAt = dayStart + 10 * hourMs,
                endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                requestGapMs = 90 * minMs,
            ),
        )
        val usageRecords = listOf(
            UsageGuardRecord(
                id = 1L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松"),
                reasonText = "",
                requestedDurationMinutes = 10,
                grantMode = 1,
                requestedAt = dayStart + 10 * hourMs,
                grantedAt = dayStart + 10 * hourMs,
                expiresAt = dayStart + 10 * hourMs + 10 * minMs,
                endedAt = dayStart + 10 * hourMs + 4 * minMs,
                endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                lastUsageEndedAt = dayStart + 10 * hourMs - 90 * minMs,
                requestGapMs = 90 * minMs,
            ),
        )
        val events = listOf(
            // Historical AppBlocker event where subjectLabel is raw package name
            SelfControlAttemptEvent(
                id = 10L,
                eventKey = "app_blocker:com.example.video",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.example.video",
                subjectLabel = "com.example.video",
                occurredAt = dayStart + 11 * hourMs,
                intervalMs = 40 * minMs,
            ),
            // New Focus Mode intercept
            SelfControlAttemptEvent(
                id = 11L,
                eventKey = "focus_intercept:com.example.video",
                eventKind = SelfControlAttempt.KIND_FOCUS_INTERCEPT,
                subjectId = "com.example.video",
                subjectLabel = "com.example.video",
                occurredAt = dayStart + 12 * hourMs,
                intervalMs = 60 * minMs,
            ),
            // Cancelled usage guard prompt (resisted open - must NOT inflate interceptCount)
            SelfControlAttemptEvent(
                id = 12L,
                eventKey = "usage_guard_cancelled:com.example.video",
                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                subjectId = "com.example.video",
                subjectLabel = "短视频",
                occurredAt = dayStart + 13 * hourMs,
                intervalMs = null,
            ),
        )
        val actionLogs = listOf(
            ActionLog(
                id = 1,
                ctime = dayStart + 14 * hourMs,
                appId = "com.tencent.mm",
                subsId = -2L,
                subsVersion = 1,
                groupKey = 1,
                groupType = 2,
                ruleIndex = 0,
                outcome = ActionLog.OUTCOME_ACTION_EXECUTED,
            ),
            ActionLog(
                id = 2,
                ctime = dayStart + 15 * hourMs,
                appId = "com.tencent.mm",
                subsId = -2L,
                subsVersion = 1,
                groupKey = 1,
                groupType = 2,
                ruleIndex = 0,
                outcome = ActionLog.OUTCOME_INTERCEPTED,
            ),
        )

        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = usageRows,
            currentInterceptEvents = events,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = usageRecords,
            nowEpochMs = dayStart + 16 * hourMs,
            currentActionLogs = actionLogs,
            installEventCount = 2,
            appNameResolver = { id -> if (id == "com.example.video") "短视频" else null },
        )

        // 2 real intercepts (AppBlocker + Focus), 1 resisted open (excluded from intercepts)
        assertEquals(2, snapshot.heroMetrics.interceptCount)
        assertEquals(1, snapshot.heroMetrics.resistedCount)
        assertEquals("50.0%", snapshot.heroMetrics.resistRateText)
        assertEquals("100.0%", snapshot.heroMetrics.earlyExitRateText)
        assertEquals(1, snapshot.heroMetrics.autoActionCount)
        assertEquals(2, snapshot.heroMetrics.installEventCount)
        assertTrue(snapshot.interceptSourceSlices.any { it.label == "专注拦截" && it.count == 1 })

        // Raw package name rows merged cleanly into "短视频" (1 usage + 2 intercepts = 3)
        assertEquals(1, snapshot.topAppSlices.size)
        assertEquals("短视频", snapshot.topAppSlices.first().label)
        assertEquals(3, snapshot.topAppSlices.first().count)
    }
}
