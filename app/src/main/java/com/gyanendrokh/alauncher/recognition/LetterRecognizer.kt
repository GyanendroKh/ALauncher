package com.gyanendrokh.alauncher.recognition

import android.content.Context
import android.util.Log
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/** Recognizes drawn letters and digits. Owns the single thread that the model has to stay on. */
class LetterRecognizer(private val context: Context) : AutoCloseable {

    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()

    private val classifier = lazy(LazyThreadSafetyMode.NONE) {
        try {
            LetterClassifier(context)
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Unable to load the letter model", e)
            null
        } catch (e: LinkageError) {
            Log.e(TAG, "The letter model is not available for this device", e)
            null
        }
    }

    /** Loads the model ahead of the first letter. */
    suspend fun prepare() {
        withContext(dispatcher) { classifier.value }
    }

    /**
     * Returns the probabilities of the [CHARACTERS] and of everything else, or null when the strokes
     * are no more than a dot or the model isn't available.
     */
    suspend fun recognize(strokes: List<List<Offset>>): FloatArray? = withContext(dispatcher) {
        try {
            recognizeDottedLetter(strokes)
                ?: rasterizeLetter(strokes)?.let { classifier.value?.classify(it) }
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Unable to recognize a letter", e)
            null
        }
    }

    override fun close() {
        executor.execute { if (classifier.isInitialized()) classifier.value?.close() }
        executor.shutdown()
    }

    private companion object {
        const val TAG = "LetterRecognizer"
    }
}
