package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.ConstraintConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class ConstraintLockStatusTest {
    @Test
    fun preservesFirstMatchAndBoundary() {
        val now = 1_000L
        val expiredFirst = firstConstraintByKey(listOf(
            ConstraintConfig(1L, ConstraintConfig.TYPE_APP, 1L, "p", null, now),
            ConstraintConfig(2L, ConstraintConfig.TYPE_APP, 1L, "p", null, 2_000L),
        ))
        assertEquals(false to 0L, expiredFirst.getLockStatus(ConstraintConfig.TYPE_APP, 1L, "p", null, now))
        val activeFirst = firstConstraintByKey(listOf(
            ConstraintConfig(3L, ConstraintConfig.TYPE_APP, 1L, "p", null, 2_000L),
            ConstraintConfig(4L, ConstraintConfig.TYPE_APP, 1L, "p", null, 3_000L),
        ))
        assertEquals(true to 2_000L, activeFirst.getLockStatus(ConstraintConfig.TYPE_APP, 1L, "p", null, now))
        assertEquals(false to 0L, activeFirst.getLockStatus(ConstraintConfig.TYPE_SUBSCRIPTION, 1L, null, null, now))
    }
}
