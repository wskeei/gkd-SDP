package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.ReviewMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsExampleTest {
    @Test
    fun allExamplesUseRealAggregationAndRemainReproducible() {
        for (range in Range.entries) {
            val sample = analyticsExample(range)
            assertEquals(sample, analyticsExample(range))
            assertFalse(sample.isEmpty)
            assertEquals(range, sample.range)
            assertEquals(sample.heroMetrics.requestCount, sample.barColumns.sumOf { it.requestCount })
            assertEquals(sample.heroMetrics.interceptCount, sample.barColumns.sumOf { it.interceptCount })
            assertTrue(sample.focusOptions().mapNotNull { it.metric }.containsAll(ReviewMetric.entries))
            assertTrue(HomeDashboardPolicy.BreakdownTab.entries.all { sample.slicesFor(it).isNotEmpty() })
        }
    }
}
