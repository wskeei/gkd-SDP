package io.github.wskeei.swipegap.a11y

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class QueryEventBatchTest {
    private class Event(val kind: Int) {
        fun sameAs(other: Event) = kind == other.kind
    }

    @Test
    fun preservesTheOriginalEventsForNodeChecks() {
        assertNull(emptyList<Event>().querySourceCandidates(Event::sameAs))
        val events = List(4) { Event(0) }
        assertSame(events[0], events.take(1).querySourceCandidates(Event::sameAs)!!.single())
        val pair = events.querySourceCandidates(Event::sameAs)!!
        assertEquals(2, pair.size)
        assertSame(events[2], pair[0])
        assertSame(events[3], pair[1])
    }

    @Test
    fun anyMismatchForcesRootEvenWithAMatchingTail() {
        for (position in 0..4) {
            val events = List(5) { Event(if (it == position) 1 else 0) }
            assertNull(events.querySourceCandidates(Event::sameAs))
        }
    }

    @Test
    fun comparesOncePerRemainingEventAndStopsAtFirstMismatch() {
        val events = List(100) { Event(0) }
        var comparisons = 0
        fun compare(first: Event, other: Event): Boolean {
            comparisons++
            return first.sameAs(other)
        }

        events.querySourceCandidates(::compare)
        assertEquals(99, comparisons)
        comparisons = 0
        assertNull((listOf(Event(1)) + events).querySourceCandidates(::compare))
        assertEquals(1, comparisons)
    }
}
