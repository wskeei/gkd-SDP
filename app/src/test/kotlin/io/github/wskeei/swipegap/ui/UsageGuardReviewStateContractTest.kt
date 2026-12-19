package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository.ReviewSource
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardReviewStateContractTest {
    @Test
    fun reviewPageUsesOneStateFlowAndUnifiedSummaryOnly() {
        val source = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/UsageGuardReviewPage.kt").readText()

        assertTrue(source.contains("val reviewUiStateFlow"))
        assertTrue(source.contains("val selectedMetric = selected.metric"))
        assertTrue(source.contains("state.selection == selected"))
        assertFalse(source.contains("usageGuardSummaryFlow"))
        assertFalse(source.contains("UsageRequestSummaryCard"))
        assertFalse(source.contains("legacy_usage_summary"))
        assertFalse(source.contains("UsageGuardReviewPolicy"))
    }

    @Test
    fun reviewPageUsesAccessibleSegmentedFiltersAndAdaptiveWidth() {
        val source = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/UsageGuardReviewPage.kt").readText()
        val segmentedControlSource = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/LiquidGlassSegmentedControl.kt"
        ).readText()

        assertTrue(source.contains("LiquidGlassSegmentedControl"))
        assertTrue(segmentedControlSource.contains("stateDescription"))
        assertTrue(source.contains("minimumInteractiveComponentSize"))
        assertTrue(source.contains("stateDescription"))
        assertTrue(source.contains("widthIn(max = 680.dp)"))
        assertTrue(source.contains("horizontalAlignment = Alignment.CenterHorizontally"))
        assertTrue(source.contains("UsageGuardReviewPagePreviewUsageData"))
        assertTrue(source.contains("UsageGuardReviewPagePreviewUsageEmpty"))
        assertTrue(source.contains("UsageGuardReviewPagePreviewInterceptData"))
        assertTrue(source.contains("invertedTheme = true"))
        assertTrue(source.contains("fontScale = 2f"))
    }

    @Test
    fun trendChartExposesAxisUnitsAndAtMostSixTimeLabels() {
        val source = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/DigitalSelfDisciplineTrendChart.kt").readText()
        val presentation = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/DigitalSelfDisciplineReviewPresentation.kt").readText()

        assertTrue(source.contains("R.string.i18n_pages_axis_summary"))
        assertTrue(source.contains("R.string.i18n_pages_chart_max"))
        assertTrue(source.contains("R.string.i18n_pages_chart_min"))
        assertTrue(presentation.contains("fun xAxisLabels"))
        assertTrue(presentation.contains("maxLabels: Int = 6"))
    }

    private fun sourceFile(relativePath: String): File {
        var directory = File(requireNotNull(System.getProperty("user.dir")))
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }

    @Test
    fun navigationRestoresRangeAndFiltersBeforeRecentLimit() {
        val route = UsageGuardReviewRoute(
            range = ReviewRange.ThirtyDays,
            metric = ReviewMetric.INTERCEPT_INTERVAL,
            target = "1:demo",
        )
        val json = kotlinx.serialization.json.Json
        val encoded = json.encodeToString(UsageGuardReviewRoute.serializer(), route)
        val restored = json.decodeFromString(UsageGuardReviewRoute.serializer(), encoded)
        assertEquals(route, restored)
        assertEquals(ReviewType.InterceptAttempt, restored.type)
        assertEquals(ReviewRange.Today, UsageGuardReviewRoute().range)
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            restored.range, java.time.LocalDate.ofEpochDay(1), java.time.ZoneOffset.UTC)
        val events = List(23) {
            val id = if (it < 12) "demo" else "other"
            SelfControlAttemptEvent(it.toLong(), "app:$id", 1, id,
                "Sample", bounds.startAt + it, null)
        }
        val source = ReviewSource(emptyList(), events)
        val filtered = restored.filter(source, bounds)
        val result = DigitalSelfDisciplineReviewPolicy.summarize(
            filtered.usageRows, filtered.interceptEvents, bounds, restored.type, restored.kind)
        assertEquals(12, result.eventCount)
        assertEquals(10, result.recentIntervals.size)
        assertEquals(bounds.startAt + 11, result.recentIntervals.first().occurredAt)
    }

    @Test
    fun rankingAndPeriodRoutesMatchStableKeysWithoutRawTagsOrSelectors() {
        val date = java.time.LocalDate.ofEpochDay(2)
        val zone = java.time.ZoneOffset.UTC
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(ReviewRange.Today, date, zone)
        val rows = List(7) {
            UsageReviewRow(it.toLong(), "app.$it", "Same", listOf("private-$it"), 1,
                bounds.startAt + it * 3600000, 1, null)
        }
        val events = List(2) {
            SelfControlAttemptEvent(it.toLong(), "selector-private-$it", 2, "same", "Same", bounds.startAt, null)
        }
        val source = ReviewSource(rows, events)
        val snapshot = HomeDashboardPolicy.summarize(ReviewRange.Today, date, zone, rows, events,
            emptyList(), emptyList(), emptyList(), bounds.endAt)
        for (tab in HomeDashboardPolicy.BreakdownTab.entries) {
            val slices = snapshot.slicesFor(tab)
            for (slice in slices) {
                val route = rankingRoute(ReviewRange.Today, tab, slices, slice)
                assertFalse(slice.key.contains("private"))
                assertFalse(route.toString().contains("private"))
                val filtered = route.filter(source, bounds)
                val result = DigitalSelfDisciplineReviewPolicy.summarize(
                    filtered.usageRows, filtered.interceptEvents, bounds, route.type, route.kind)
                assertEquals(slice.count, result.eventCount)
            }
        }
        val morning = UsageGuardReviewRoute(periodIndex = 1).filter(source, bounds)
        assertEquals(listOf(5L, 6L), morning.usageRows.map { it.id })
    }
}
