package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone
import kotlin.math.exp

class AppUsageTest {

    private val halfLife = AppUsage.HALF_LIFE_MILLIS

    private fun app(label: String) = AppEntity(label, packageName = label, activityName = label)

    private fun launches(count: Int, timeOfWeek: Float) =
        (1..count).fold(AppUsage.None) { usage, _ -> usage.launchedAt(now = 0, timeOfWeek) }

    @Test
    fun `score halves over the half-life`() {
        val usage = AppUsage(score = 4.0, updatedAt = 1_000, hours = mapOf(8 to 4.0))

        assertEquals(4.0, usage.scoreAt(1_000), 1e-9)
        assertEquals(2.0, usage.scoreAt(1_000 + halfLife), 1e-9)
        assertEquals(2.0, usage.scoreAround(8.5f, 1_000 + halfLife), 1e-9)
    }

    @Test
    fun `a clock that was set back does not increase the score`() {
        assertEquals(4.0, AppUsage(score = 4.0, updatedAt = halfLife).scoreAt(0), 1e-9)
    }

    @Test
    fun `a launch adds a point to what is left of the score and to its hour`() {
        val usage = AppUsage(score = 4.0, updatedAt = 0, hours = mapOf(8 to 3.0, 9 to 1.0))

        assertEquals(
            AppUsage(score = 3.0, updatedAt = halfLife, hours = mapOf(8 to 2.5, 9 to 0.5)),
            usage.launchedAt(halfLife, timeOfWeek = 8.9f)
        )
    }

    @Test
    fun `launches count less the further away they are, also across midnight`() {
        val usage = launches(1, timeOfWeek = 23.5f)

        val scores = listOf(23.5f, 0.5f, 1.5f, 12f).map { usage.scoreAround(it, now = 0) }

        assertEquals(1.0, scores[0], 1e-6)
        assertEquals(scores.sortedDescending(), scores)
        assertTrue(scores[2] > 0)
        assertEquals(0.0, scores[3], 0.0)
    }

    @Test
    fun `survives serialization`() {
        val usage = AppUsage(
            score = 1.234567, updatedAt = 1_700_000_000_000, hours = mapOf(0 to 1.0, 167 to 0.25)
        )

        assertEquals(usage, AppUsage.parse(usage.serialize()))
        assertEquals(AppUsage.None, AppUsage.parse(AppUsage.None.serialize()))
        assertNull(AppUsage.parse("1.0"))
        assertNull(AppUsage.parse("a:b"))
    }

    @Test
    fun `reads what older versions saved`() {
        assertEquals(AppUsage(score = 1.5, updatedAt = 20), AppUsage.parse("1.5:20"))

        // Hours without a day count the same on each of them.
        val usage = AppUsage.parse("7.0:0:8=7.0,24=1.0")!!
        assertEquals((0..6).associate { it * 24 + 8 to 1.0 }, usage.hours)
    }

    @Test
    fun `time of week is local`() {
        // 1970 started on a Thursday.
        val halfPastOne = (13 * 60 + 30) * 60_000L

        assertEquals(3 * 24 + 13.5f, timeOfWeek(halfPastOne, TimeZone.getTimeZone("UTC")))
        assertEquals(3 * 24 + 19f, timeOfWeek(halfPastOne, TimeZone.getTimeZone("GMT+05:30")))
        assertEquals(4 * 24 + 1.5f, timeOfWeek(halfPastOne, TimeZone.getTimeZone("GMT+12:00")))
    }

    @Test
    fun `launches count more on similar days`() {
        fun day(day: Int) = day * 24 + 8.5f
        val tuesday = launches(1, timeOfWeek = day(1))
        val sunday = launches(1, timeOfWeek = day(6))

        assertEquals(1.0, tuesday.scoreAround(day(1), now = 0), 1e-6)
        assertEquals(0.7, tuesday.scoreAround(day(4), now = 0), 1e-6)
        assertEquals(0.3, tuesday.scoreAround(day(5), now = 0), 1e-6)
        assertEquals(0.7, sunday.scoreAround(day(5), now = 0), 1e-6)
        assertEquals(0.3, sunday.scoreAround(day(0), now = 0), 1e-6)
    }

    @Test
    fun `the day doesn't change at midnight`() {
        val sunday = launches(1, timeOfWeek = 6 * 24 + 23.5f)

        // An hour later is already Monday. A day after that is a similar one.
        assertEquals(exp(-0.5), sunday.scoreAround(0.5f, now = 0), 1e-6)
        assertEquals(0.7 * exp(-0.5), sunday.scoreAround(24.5f, now = 0), 1e-6)
    }

    @Test
    fun `sorts by usage around the time of day, then by overall usage`() {
        val (a, morning, unused, evening) = listOf(app("A"), app("B"), app("C"), app("D"))
        val apps = listOf(a, morning, unused, evening)
        val usage = mapOf(
            a.key to launches(1, timeOfWeek = 14f),
            morning.key to launches(2, timeOfWeek = 8f),
            evening.key to launches(9, timeOfWeek = 20f)
        )

        fun sortedAt(timeOfWeek: Float) = apps.sortedByUsage(usage, now = 0, timeOfWeek) { it.key }

        assertEquals(listOf(morning, evening, a, unused), sortedAt(8.5f))
        assertEquals(listOf(evening, morning, a, unused), sortedAt(20.5f))
        assertEquals(listOf(evening, morning, a, unused), sortedAt(3f))
    }
}
