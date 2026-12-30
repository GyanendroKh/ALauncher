package com.gyanendrokh.alauncher.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LetterChooserTest {

    private fun probabilities(vararg values: Pair<Char, Float>) =
        FloatArray(26).also { array -> values.forEach { (letter, p) -> array[letter - 'A'] = p } }

    @Test
    fun `prefers the most likely letter`() {
        assertEquals('I', chooseLetter(probabilities('I' to .6f, 'L' to .4f), "") { true })
    }

    @Test
    fun `falls back to a similar letter that has matches`() {
        val letter = chooseLetter(probabilities('I' to .6f, 'L' to .4f), "C") { it == "CL" }

        assertEquals('L', letter)
    }

    @Test
    fun `is null when the letter is uncertain`() {
        assertNull(chooseLetter(probabilities('U' to .6f, 'V' to .4f), "") { true })
        assertNull(chooseLetter(probabilities('U' to .6f, 'V' to .4f), "") { it == "V" })
        assertEquals('U', chooseLetter(probabilities('U' to .85f, 'V' to .15f), "") { true })
    }

    @Test
    fun `letters that look the same are not uncertain`() {
        assertEquals('L', chooseLetter(probabilities('L' to .5f, 'I' to .45f), "") { true })
        assertEquals('Q', chooseLetter(probabilities('G' to .5f, 'Q' to .45f), "") { it == "Q" })
        assertNull(chooseLetter(probabilities('L' to .4f, 'I' to .3f, 'J' to .3f), "") { true })
    }

    @Test
    fun `ignores letters that are unlikely`() {
        val letter = chooseLetter(probabilities('I' to .99f, 'L' to .01f), "") { it == "L" }

        assertEquals('I', letter)
    }
}
