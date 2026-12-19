package io.github.wskeei.swipegap.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardReviewStateContractTest {
    @Test
    fun reviewPageUsesOneStateFlowAndUnifiedSummaryOnly() {
        val source = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/UsageGuardReviewPage.kt").readText()

        assertTrue(source.contains("val reviewUiStateFlow"))
        assertTrue(source.contains("selectedMetricFlow"))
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
        var directory = File(System.getProperty("user.dir"))
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }
}
