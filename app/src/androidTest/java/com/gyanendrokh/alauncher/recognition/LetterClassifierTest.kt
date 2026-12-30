package com.gyanendrokh.alauncher.recognition

import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
class LetterClassifierTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun classify(image: FloatArray): FloatArray =
        LetterClassifier(instrumentation.targetContext).use { it.classify(image) }

    private fun FloatArray.letter() = 'A' + indices.maxBy { this[it] }

    /** One image per letter, all of which the original model recognizes. */
    @Test
    fun recognizesTheTestData() {
        val images = instrumentation.context.assets.open("emnist_letters.bin").use { it.readBytes() }
        val size = LETTER_IMAGE_SIZE * LETTER_IMAGE_SIZE

        val letters = LetterClassifier(instrumentation.targetContext).use { classifier ->
            (0 until 26).map { index ->
                val image = FloatArray(size) { (images[index * size + it].toInt() and 0xFF) / 255f }
                classifier.classify(image).letter()
            }
        }

        assertEquals(('A'..'Z').toList(), letters)
    }

    @Test
    fun recognizesDrawnLetters() {
        fun line(vararg points: Pair<Int, Int>) =
            points.map { (x, y) -> Offset(x.toFloat(), y.toFloat()) }

        fun arc(from: Int, to: Int) = (from..to step 5).map {
            val angle = it * PI.toFloat() / 180
            Offset(500 + 200 * cos(angle), 900 + 250 * sin(angle))
        }

        val drawings = mapOf(
            'C' to listOf(arc(from = 45, to = 315)),
            'O' to listOf(arc(from = 0, to = 360)),
            'M' to listOf(line(300 to 900, 330 to 400, 480 to 750, 630 to 400, 660 to 900)),
            'T' to listOf(line(300 to 400, 700 to 400), line(500 to 400, 500 to 900)),
            'W' to listOf(line(300 to 400, 400 to 900, 500 to 550, 600 to 900, 700 to 400)),
            'Z' to listOf(line(300 to 400, 700 to 400, 300 to 900, 700 to 900))
        )

        assertEquals(
            drawings.keys.toList(),
            drawings.values.map { classify(rasterizeLetter(it)!!).letter() }
        )
    }

    @Test
    fun drawsTheDotOfALetter() {
        val line = listOf(Offset(50f, 40f), Offset(50f, 100f))
        val image = rasterizeLetter(listOf(line, listOf(Offset(50f, 0f))))!!

        // The dot is centered 3.5 px from the top.
        assertEquals(1f, image[3 * LETTER_IMAGE_SIZE + LETTER_IMAGE_SIZE / 2], 0.1f)
    }

    @Test
    fun ignoresDots() {
        assertNull(rasterizeLetter(emptyList()))
        assertNull(rasterizeLetter(listOf(listOf(Offset(5f, 5f)))))
        assertNull(rasterizeLetter(listOf(listOf(Offset(5f, 5f), Offset(5f, 5f)))))
    }
}
