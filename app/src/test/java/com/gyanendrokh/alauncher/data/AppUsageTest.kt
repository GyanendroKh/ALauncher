package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class AppUsageTest {

    private val halfLife = AppUsage.HALF_LIFE_MILLIS

    private fun app(label: String) = AppEntity(label, packageName = label, activityName = label)

    private fun launches(count: Int, timeOfDay: Float) =
        (1..count).fold(AppUsage.None) { usage, _ -> usage.launchedAt(now = 0, timeOfDay) }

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
            usage.launchedAt(halfLife, timeOfDay = 8.9f)
        )
    }

    @Test
    fun `launches count less the further away they are, also across midnight`() {
        val usage = launches(1, timeOfDay = 23.5f)

        val scores = listOf(23.5f, 0.5f, 1.5f, 12f).map { usage.scoreAround(it, now = 0) }

        assertEquals(1.0, scores[0], 1e-6)
        assertEquals(scores.sortedDescending(), scores)
        assertTrue(scores[2] > 0)
        assertEquals(0.0, scores[3], 0.0)
    }

    @Test
    fun `survives serialization`() {
        val usage = AppUsage(
            score = 1.234567, updatedAt = 1_700_000_000_000, hours = mapOf(0 to 1.0, 23 to 0.25)
        )

        assertEquals(usage, AppUsage.parse(usage.serialize()))
        assertEquals(AppUsage.None, AppUsage.parse(AppUsage.None.serialize()))
        assertNull(AppUsage.parse("1.0"))
        assertNull(AppUsage.parse("a:b"))
    }

    @Test
    fun `reads what was saved before hours were`() {
        assertEquals(AppUsage(score = 1.5, updatedAt = 20), AppUsage.parse("1.5:20"))
    }

    @Test
    fun `time of day is local`() {
        val halfPastOne = (13 * 60 + 30) * 60_000L

        assertEquals(13.5f, timeOfDay(halfPastOne, TimeZone.getTimeZone("UTC")))
        assertEquals(19f, timeOfDay(halfPastOne, TimeZone.getTimeZone("GMT+05:30")))
    }

    @Test
    fun `sorts by usage around the time of day, then by overall usage`() {
        val (a, morning, unused, evening) = listOf(app("A"), app("B"), app("C"), app("D"))
        val apps = listOf(a, morning, unused, evening)
        val usage = mapOf(
            a.key to launches(1, timeOfDay = 14f),
            morning.key to launches(2, timeOfDay = 8f),
            evening.key to launches(9, timeOfDay = 20f)
        )

        fun sortedAt(timeOfDay: Float) = apps.sortedByUsage(usage, now = 0, timeOfDay)

        assertEquals(listOf(morning, evening, a, unused), sortedAt(8.5f))
        assertEquals(listOf(evening, morning, a, unused), sortedAt(20.5f))
        assertEquals(listOf(evening, morning, a, unused), sortedAt(3f))
    }
}
