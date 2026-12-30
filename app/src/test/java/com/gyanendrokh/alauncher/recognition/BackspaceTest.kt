package com.gyanendrokh.alauncher.recognition

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackspaceTest {

    private fun line(vararg points: Pair<Int, Int>) =
        points.map { (x, y) -> Offset(x.toFloat(), y.toFloat()) }

    @Test
    fun `a horizontal line is a backspace in both directions`() {
        assertTrue(isBackspace(listOf(line(600 to 500, 400 to 505, 200 to 498))))
        assertTrue(isBackspace(listOf(line(200 to 500, 400 to 505, 600 to 498))))
    }

    @Test
    fun `the line may be a bit slanted or bent`() {
        assertTrue(isBackspace(listOf(line(200 to 560, 600 to 500))))
        assertTrue(isBackspace(listOf(line(200 to 500, 400 to 550, 600 to 500))))
    }

    @Test
    fun `letters are not a backspace`() {
        assertFalse(isBackspace(emptyList()))
        assertFalse(isBackspace(listOf(line(200 to 500))))
        // I, a slanted line, L, V, W, a flat scribble and T.
        assertFalse(isBackspace(listOf(line(200 to 200, 200 to 600))))
        assertFalse(isBackspace(listOf(line(200 to 500, 600 to 300))))
        assertFalse(isBackspace(listOf(line(200 to 200, 200 to 600, 500 to 600))))
        assertFalse(isBackspace(listOf(line(200 to 200, 400 to 600, 600 to 200))))
        assertFalse(
            isBackspace(listOf(line(200 to 200, 300 to 600, 400 to 300, 500 to 600, 600 to 200)))
        )
        assertFalse(isBackspace(listOf(line(200 to 500, 600 to 520, 220 to 540, 600 to 560))))
        assertFalse(isBackspace(listOf(line(200 to 200, 600 to 200), line(400 to 200, 400 to 600))))
    }
}
