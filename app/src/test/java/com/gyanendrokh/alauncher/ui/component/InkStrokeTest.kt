package com.gyanendrokh.alauncher.ui.component

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InkStrokeTest {

    /** Draws 300 dp to the right, and returns the widths along the way. */
    private fun widths(speed: Float, density: Float = 1f): List<Float> {
        val stroke = InkStroke(Offset.Zero, timeMillis = 0, density = density)
        val step = speed * 10 * density
        val count = (300 * density / step).toInt()
        for (i in 1..count) stroke.lineTo(Offset(i * step, 0f), timeMillis = i * 10L)

        return buildList { stroke.forEachLine { _, _, width -> add(width) } }
    }

    private fun List<Float>.middle() = this[size / 2]

    @Test
    fun `fast strokes are thinner than slow ones`() {
        assertEquals(9f, widths(speed = 3f).middle(), 0.5f)
        assertTrue(widths(speed = 0.2f).middle() > widths(speed = 1f).middle() + 1)
    }

    @Test
    fun `both ends are thin`() {
        val widths = widths(speed = 0.5f)

        assertTrue(widths.first() < widths.middle() / 1.5f)
        assertTrue(widths.last() < widths.middle() / 1.5f)
    }

    @Test
    fun `looks the same on every density`() {
        assertEquals(widths(speed = 1f).middle() * 3, widths(speed = 1f, density = 3f).middle(), 0.5f)
    }

    @Test
    fun `a tap is a dot`() {
        val lines = mutableListOf<Triple<Offset, Offset, Float>>()
        val stroke = InkStroke(Offset(5f, 5f), timeMillis = 0, density = 1f)
        // Doesn't move, which must not divide by zero.
        stroke.lineTo(Offset(5f, 5f), timeMillis = 0)
        stroke.forEachLine { start, end, width -> lines += Triple(start, end, width) }

        assertEquals(listOf(Triple(Offset(5f, 5f), Offset(5f, 5f), 13f)), lines)
        assertEquals(listOf(Offset(5f, 5f)), stroke.points)
    }

    @Test
    fun `reaches the finger without gaps`() {
        val stroke = InkStroke(Offset.Zero, timeMillis = 0, density = 1f)
        stroke.lineTo(Offset(50f, 0f), timeMillis = 20)
        stroke.lineTo(Offset(50f, 80f), timeMillis = 40)

        var position = Offset.Zero
        stroke.forEachLine { start, end, _ ->
            assertEquals(position, start)
            position = end
        }
        assertEquals(Offset(50f, 80f), position)
    }
}
