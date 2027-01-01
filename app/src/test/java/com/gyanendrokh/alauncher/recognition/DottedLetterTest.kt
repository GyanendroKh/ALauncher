package com.gyanendrokh.alauncher.recognition

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DottedLetterTest {

    private fun line(vararg points: Pair<Int, Int>) =
        points.map { (x, y) -> Offset(x.toFloat(), y.toFloat()) }

    private fun recognize(vararg strokes: List<Offset>) =
        recognizeDottedLetter(strokes.toList())?.let { p -> CHARACTERS[p.indices.maxBy { p[it] }] }

    private val dot = line(500 to 400)
    private val hook = line(500 to 500, 500 to 700, 490 to 770, 450 to 800, 390 to 790)

    @Test
    fun `a line with a dot is an I`() {
        assertEquals('I', recognize(line(500 to 500, 503 to 650, 500 to 800), dot))
        // Slanted, drawn upwards, with the dot first, and with a tail to the right.
        assertEquals('I', recognize(line(500 to 500, 440 to 800), dot))
        assertEquals('I', recognize(line(500 to 800, 500 to 500), dot))
        assertEquals('I', recognize(dot, line(500 to 500, 500 to 800)))
        assertEquals('I', recognize(line(500 to 500, 500 to 760, 530 to 800, 570 to 780), dot))
    }

    @Test
    fun `the dot may be a bit of a line, and touch the letter`() {
        assertEquals('I', recognize(line(500 to 500, 500 to 800), line(490 to 505, 510 to 520)))
    }

    @Test
    fun `leaves a curve with a dot to the model`() {
        assertNull(recognize(hook, dot))
        assertNull(recognize(hook.reversed(), dot))
        // A cursive "i", with an upstroke that is longer than its tail.
        assertNull(recognize(line(350 to 700, 500 to 500, 500 to 780, 570 to 690), dot))
    }

    @Test
    fun `leaves other letters to the model`() {
        val stem = line(500 to 500, 500 to 800)

        assertNull(recognize())
        assertNull(recognize(stem))
        assertNull(recognize(hook))
        // T, X, a dot at the bottom, and one above an O.
        assertNull(recognize(stem, line(400 to 500, 600 to 500)))
        assertNull(recognize(line(400 to 500, 600 to 800), line(600 to 500, 400 to 800)))
        assertNull(recognize(stem, line(500 to 850)))
        assertNull(recognize(line(500 to 500, 400 to 650, 500 to 800, 600 to 650, 505 to 505), dot))
    }
}
