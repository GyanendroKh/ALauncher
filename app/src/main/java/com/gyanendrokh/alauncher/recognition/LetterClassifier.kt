package com.gyanendrokh.alauncher.recognition

import android.content.Context
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer

private val environment by lazy { Environment.create() }

/**
 * Runs the letter model trained by the scripts in `hwr/`. Must be created, used and closed on the
 * same background thread, see [LetterRecognizer].
 */
class LetterClassifier(context: Context) : AutoCloseable {

    private val model = CompiledModel.create(
        context.assets,
        "letters.tflite",
        CompiledModel.Options(Accelerator.CPU),
        environment
    )
    private val inputs = mutableListOf<TensorBuffer>()
    private val outputs = mutableListOf<TensorBuffer>()

    init {
        try {
            inputs += model.createInputBuffers()
            outputs += model.createOutputBuffers()

            // The first run is the slowest one, don't let the user wait for it.
            classify(FloatArray(LETTER_IMAGE_SIZE * LETTER_IMAGE_SIZE))
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    /** Returns the probability of each letter, from A to Z. */
    fun classify(image: FloatArray): FloatArray {
        // LiteRT accepts a shorter array without complaining.
        require(image.size == LETTER_IMAGE_SIZE * LETTER_IMAGE_SIZE)

        inputs[0].writeFloat(image)
        model.run(inputs, outputs)
        return outputs[0].readFloat()
    }

    override fun close() {
        (inputs + outputs).forEach { it.close() }
        model.close()
    }
}
