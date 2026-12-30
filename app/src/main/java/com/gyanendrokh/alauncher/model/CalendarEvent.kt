package com.gyanendrokh.alauncher.model

data class CalendarEvent(val id: Long, val title: String, val begin: Long, val end: Long)

// An event is still worth showing to someone who is late, but the one after it matters more soon.
private const val LATE_MILLIS = 10 * 60 * 1000L

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/** The event that starts next within a day, or just did. */
fun List<CalendarEvent>.next(now: Long): CalendarEvent? =
    filter { it.end > now && it.begin >= now - LATE_MILLIS && it.begin < now + DAY_MILLIS }
        .minByOrNull { it.begin }
