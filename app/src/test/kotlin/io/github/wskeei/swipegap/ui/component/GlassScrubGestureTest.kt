package io.github.wskeei.swipegap.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlassScrubGestureTest {
    @Test
    fun crossingFourBoundariesPreviewsAllFiveButOnlyDispatchesTheLast() {
        val gesture = GlassScrubGesture()
        val previews = listOf(1f, 19f, 27f, 41f, 65f, 84f, 108f)
            .mapNotNull { gesture.cross(it, 100f, 5) }
        assertEquals(listOf(0, 1, 2, 3, 4), previews)
        assertEquals(4, gesture.finish(true, selected = 0))
        assertNull(gesture.finish(true, selected = 0))
    }

    @Test
    fun cancelledAndAlreadySelectedGesturesDispatchNothing() {
        val gesture = GlassScrubGesture()
        assertEquals(2, gesture.cross(50f, 100f, 5))
        assertNull(gesture.finish(false, selected = 0))
        assertEquals(2, gesture.cross(50f, 100f, 5))
        assertNull(gesture.finish(true, selected = 2))
    }
}
