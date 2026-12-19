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
        assertEquals("申请次数排行", tab.label)
        Locale.setDefault(Locale.US)
        assertEquals("Requests by app", tab.label)
        assertEquals("Requests: 2; blocks: 3; cancelled: 4; automatic actions: 5.",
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
        assertEquals("—", snapshot.heroMetrics.requestPeak)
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
        assertEquals(2, snapshot.topAppSlices.first().count)
        assertEquals("放松", snapshot.requestTagSlices.first().label)
        assertEquals(2, snapshot.requestTagSlices.first().count)

        // Ensure sensitive reason text never leaks into dashboard text or semantics
        val allText = buildString {
            append(snapshot.barSemanticSummary)
            append(snapshot.barTextRows.joinToString(" "))
            append(snapshot.heroMetrics.interceptPeak)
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
        assertEquals("最高日期", seven.heroMetrics.peakTitle)
        assertTrue(seven.heroMetrics.interceptPeak.contains("并列"))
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
        assertEquals("最高五日区间", thirty.heroMetrics.peakTitle)
        assertTrue(thirty.heroMetrics.requestPeak.contains("07-14 ~ 07-18"))
        assertEquals(30, thirty.usageGapTrend.points.size)
        assertEquals(1, thirty.usageGapTrend.points.count { it.value != null })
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
            currentUsageRows = events.map {
                UsageReviewRow(it.id, it.subjectId, it.subjectLabel, emptyList(), 1, it.occurredAt, 1, null)
            },
            currentInterceptEvents = events,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = dayStart + 3_600_000L,
        )

        assertEquals(7, snapshot.interceptTargetSlices.sumOf { it.count })
        assertEquals(2, snapshot.interceptTargetSlices.last().count)
        assertEquals(7, snapshot.topAppSlices.sumOf { it.count })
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
        assertEquals(1, snapshot.heroMetrics.endedCount)
        assertEquals(1, snapshot.heroMetrics.autoActionCount)
        assertEquals(2, snapshot.heroMetrics.installEventCount)
        assertTrue(snapshot.interceptSourceSlices.any { it.label == "专注拦截" && it.count == 1 })

        assertEquals(1, snapshot.topAppSlices.size)
        assertEquals("短视频", snapshot.topAppSlices.first().label)
        assertEquals(1, snapshot.topAppSlices.first().count)
        assertEquals(2, snapshot.interceptTargetSlices.size)
    }

    @Test
    fun stableTargetsSeparateNamesAndConserveTotals() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val rows = listOf("a", "a", "b").mapIndexed { i, id ->
            UsageReviewRow(id = i.toLong(), appId = id, appName = if (i == 0) "Old" else "Same",
                requestedAt = start + i, requestedDurationMinutes = 5, tagNames = emptyList(),
                endReason = 1, requestGapMs = null)
        }
        val events = List(4) {
            SelfControlAttemptEvent(id = it.toLong(), eventKey = "url:1",
                eventKind = SelfControlAttempt.KIND_URL_INTERCEPT, subjectId = "1",
                subjectLabel = "Same", occurredAt = start, intervalMs = null)
        }
        val result = HomeDashboardPolicy.summarize(DigitalSelfDisciplineReviewPolicy.Range.Today,
            today, zone, rows, events, emptyList(), emptyList(), emptyList(), start + 10)
        assertEquals(listOf(2, 1), result.topAppSlices.map { it.count })
        assertEquals(2, result.topAppSlices.distinctBy { it.key }.size)
        assertEquals(4, result.interceptTargetSlices.single().count)
        assertEquals(3, result.barColumns.sumOf { it.requestCount })
        assertEquals(4, result.barColumns.sumOf { it.interceptCount })
    }

    @Test
    fun peaksAndGapsUseOnlyTheirOwnEvents() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val request = UsageReviewRow(1, "a", "A", emptyList(), 5, start + 9 * 3600000, 1, 1200000)
        val blocks = List(12) {
            SelfControlAttemptEvent(it.toLong(), "app:a", SelfControlAttempt.KIND_APP_BLOCKER,
                "a", "A", start + 22 * 3600000, 10800000)
        }
        fun snapshot(rows: List<UsageReviewRow>) = HomeDashboardPolicy.summarize(
            DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone, rows, blocks,
            emptyList(), emptyList(), emptyList(), start + 23 * 3600000,
        ).heroMetrics
        val result = snapshot(listOf(request))
        assertTrue(result.requestPeak.contains("上午"))
        assertTrue(result.interceptPeak.contains("夜间"))
        assertTrue(result.longestGapText.contains("20分"))
        assertEquals("—", snapshot(emptyList()).longestGapText)
        assertTrue(snapshot(listOf(request, request.copy(requestedAt = start))).requestPeak.contains("并列"))
    }

    @Test
    fun optionalFailuresDoNotEraseCoreCountsOrImplyZero() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val requests = List(3) { UsageReviewRow(it.toLong(), "a", "A", emptyList(), 1, start, 1, null) }
        val cancel = SelfControlAttemptEvent(1, "cancel:a", SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            "a", "A", start, null)
        val result = HomeDashboardPolicy.summarize(
            DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone, requests, listOf(cancel),
            emptyList(), emptyList(), null, start, currentActionLogs = null, installEventCount = null,
        )
        assertEquals(3, result.heroMetrics.requestCount)
        assertEquals("25.0%", result.heroMetrics.resistRateText)
        assertEquals(0, result.heroMetrics.interceptCount)
        assertEquals(null, result.heroMetrics.autoActionCount)
        assertEquals(null, result.heroMetrics.installEventCount)
        assertEquals("—", result.heroMetrics.totalUsedDurationText)
    }

    @Test
    fun periodBoundariesCoverLocalDaysIncludingClockChangesExactlyOnce() {
        val zone = ZoneId.of("America/New_York")
        for (day in listOf(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1))) {
            for (range in DigitalSelfDisciplineReviewPolicy.Range.entries) {
                val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, day, zone)
                val columns = HomeDashboardPolicy.periods(bounds)
                assertEquals(bounds.startAt, columns.first().startAt)
                assertEquals(bounds.endAt, columns.last().endAt)
                columns.zipWithNext().forEach { (a, b) -> assertEquals(a.endAt, b.startAt) }
                assertTrue(columns.all { it.startAt < it.endAt })
            }
        }
    }
}
