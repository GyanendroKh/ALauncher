package com.gyanendrokh.alauncher.recognition

import android.content.Context
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * The letters and digits that the model knows, in the order of their probabilities. These are
 * followed by the probability that it is something else.
 */
const val CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

/**
 * Runs the letter model trained by the scripts in `hwr/`, with the native library built from
 * `litert/`. Must not be used by multiple threads at once, see [LetterRecognizer].
 */
class LetterClassifier(context: Context) : AutoCloseable {

    private var handle = context.assets.openFd("letters.tflite").use { file ->
        file.createInputStream().channel.use {
            nativeCreate(it.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.length))
        }
    }

    init {
        check(handle != 0L) { "Unable to load the letter model" }

        try {
            // The first run is the slowest one, don't let the user wait for it.
            classify(FloatArray(LETTER_IMAGE_SIZE * LETTER_IMAGE_SIZE))
        } catch (e: IllegalStateException) {
            close()
            throw e
        }
    }

    /** Returns the probabilities of the [CHARACTERS] and of everything else. */
    fun classify(image: FloatArray): FloatArray {
        check(handle != 0L) { "The letter model is closed" }

        return checkNotNull(nativeClassify(handle, image)) { "Unable to run the letter model" }
    }

    override fun close() {
        if (handle != 0L) nativeClose(handle)
        handle = 0L
    }

    private companion object {
        init {
            System.loadLibrary("letters")
        }

        /** Returns 0 when the model can't be loaded. Keeps a reference to the buffer. */
        @JvmStatic
        external fun nativeCreate(model: ByteBuffer): Long

        /** Returns null when the model can't be run, or when the image has the wrong size. */
        @JvmStatic
        external fun nativeClassify(handle: Long, image: FloatArray): FloatArray?

        @JvmStatic
        external fun nativeClose(handle: Long)
    }
}
