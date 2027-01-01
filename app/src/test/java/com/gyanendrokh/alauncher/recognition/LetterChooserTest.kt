package com.gyanendrokh.alauncher.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LetterChooserTest {

    private fun probabilities(vararg values: Pair<Char, Float>) =
        FloatArray(CHARACTERS.length + 1).also { array ->
            values.forEach { (character, p) -> array[CHARACTERS.indexOf(character)] = p }
        }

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

    @Test
    fun `prefers a letter over a digit that looks the same`() {
        assertEquals('O', chooseLetter(probabilities('0' to .7f, 'O' to .3f), "") { true })
        assertEquals('0', chooseLetter(probabilities('0' to .7f, 'O' to .3f), "2") { it == "20" })
    }

    @Test
    fun `digits that are certain are not replaced by a letter`() {
        assertEquals('7', chooseLetter(probabilities('7' to .81f, 'T' to .19f), "") { true })
        assertEquals('5', chooseLetter(probabilities('5' to .9f, 'S' to .1f), "") { true })
    }

    @Test
    fun `is null when it is probably something else`() {
        // Everything else is left out of these, all of them add up to 1.
        assertNull(chooseLetter(probabilities('G' to .3f, 'Q' to .2f), "") { true })
        assertNull(chooseLetter(probabilities(), "") { true })
    }
}
