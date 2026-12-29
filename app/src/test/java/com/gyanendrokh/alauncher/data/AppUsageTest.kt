package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUsageTest {

    private val halfLife = AppUsage.HALF_LIFE_MILLIS

    private fun app(label: String) = AppEntity(label, packageName = label, activityName = label)

    @Test
    fun `score halves over the half-life`() {
        val usage = AppUsage(score = 4.0, updatedAt = 1_000)

        assertEquals(4.0, usage.scoreAt(1_000), 1e-9)
        assertEquals(2.0, usage.scoreAt(1_000 + halfLife), 1e-9)
    }

    @Test
    fun `a clock that was set back does not increase the score`() {
        assertEquals(4.0, AppUsage(score = 4.0, updatedAt = halfLife).scoreAt(0), 1e-9)
    }

    @Test
    fun `a launch adds a point to what is left of the score`() {
        val usage = AppUsage(score = 4.0, updatedAt = 0).launchedAt(halfLife)

        assertEquals(AppUsage(score = 3.0, updatedAt = halfLife), usage)
    }

    @Test
    fun `survives serialization`() {
        val usage = AppUsage(score = 1.234567, updatedAt = 1_700_000_000_000)

        assertEquals(usage, AppUsage.parse(usage.serialize()))
        assertNull(AppUsage.parse("1.0"))
        assertNull(AppUsage.parse("a:b"))
    }

    @Test
    fun `sorts by usage and keeps the order of unused apps`() {
        val (a, b, c, d) = listOf(app("A"), app("B"), app("C"), app("D"))
        val usage = mapOf(
            c.key to AppUsage(score = 1.0, updatedAt = 0),
            d.key to AppUsage(score = 2.0, updatedAt = 0)
        )

        assertEquals(listOf(d, c, a, b), listOf(a, b, c, d).sortedByUsage(usage, now = 0))
    }
}
