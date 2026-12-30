package com.gyanendrokh.alauncher.recognition

import android.content.Context
import android.util.Log
import androidx.compose.ui.geometry.Offset
import com.google.ai.edge.litert.LiteRtException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/** Recognizes drawn letters. Owns the single thread that the model has to stay on. */
class LetterRecognizer(private val context: Context) : AutoCloseable {

    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()

    private val classifier = lazy(LazyThreadSafetyMode.NONE) {
        try {
            LetterClassifier(context)
        } catch (e: LiteRtException) {
            Log.e(TAG, "Unable to load the letter model", e)
            null
        } catch (e: LinkageError) {
            Log.e(TAG, "LiteRT is not available for this device", e)
            null
        }
    }

    /** Loads the model ahead of the first letter. */
    suspend fun prepare() {
        withContext(dispatcher) { classifier.value }
    }

    /**
     * Returns the probability of each letter from A to Z, or null when the strokes are not a letter
     * or the model isn't available.
     */
    suspend fun recognize(strokes: List<List<Offset>>): FloatArray? = withContext(dispatcher) {
        try {
            recognizeDottedLetter(strokes)
                ?: rasterizeLetter(strokes)?.let { classifier.value?.classify(it) }
        } catch (e: LiteRtException) {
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
