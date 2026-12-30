package com.gyanendrokh.alauncher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarEventTest {

    private val minute = 60_000L
    private val hour = 60 * minute
    private val now = 1000 * hour

    private fun event(begin: Long, length: Long = hour) =
        CalendarEvent(id = begin, title = "", begin = now + begin, end = now + begin + length)

    @Test
    fun `the event that starts first is next`() {
        val events = listOf(event(3 * hour), event(1 * hour), event(2 * hour))

        assertEquals(event(1 * hour), events.next(now))
    }

    @Test
    fun `an event that just started is still shown`() {
        assertEquals(event(-9 * minute), listOf(event(-9 * minute), event(hour)).next(now))
        assertEquals(event(hour), listOf(event(-11 * minute), event(hour)).next(now))
        assertNull(listOf(event(-5 * minute, length = 5 * minute)).next(now))
    }

    @Test
    fun `events after more than a day are not shown yet`() {
        assertEquals(event(23 * hour), listOf(event(23 * hour)).next(now))
        assertNull(listOf(event(24 * hour)).next(now))
        assertNull(emptyList<CalendarEvent>().next(now))
    }
}
