package com.gyanendrokh.alauncher.recognition

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.createBitmap
import kotlin.math.max

/** Width and height of the images the letter model was trained on. */
const val LETTER_IMAGE_SIZE = 28

// The training images (EMNIST) are white letters on black, scaled to touch a 2 px margin.
private const val LETTER_SIZE = 24f
private const val STROKE_WIDTH = 3f

/**
 * Draws [strokes] the way the letters in the training data look, whatever their original size and
 * position. Returns the brightness (0 to 1) of every pixel row by row, or null when the strokes
 * are no more than a dot.
 */
fun rasterizeLetter(strokes: List<List<Offset>>): FloatArray? {
    val points = strokes.flatten()
    if (points.isEmpty()) return null

    val left = points.minOf { it.x }
    val right = points.maxOf { it.x }
    val top = points.minOf { it.y }
    val bottom = points.maxOf { it.y }

    val extent = max(right - left, bottom - top)
    if (extent <= 0f) return null

    // Half of the stroke is drawn outside of the outermost points.
    val scale = (LETTER_SIZE - STROKE_WIDTH) / extent
    val centerX = (left + right) / 2
    val centerY = (top + bottom) / 2

    fun Offset.scaledX() = (x - centerX) * scale + LETTER_IMAGE_SIZE / 2f
    fun Offset.scaledY() = (y - centerY) * scale + LETTER_IMAGE_SIZE / 2f

    val path = Path()
    for (stroke in strokes) {
        stroke.forEachIndexed { index, point ->
            if (index == 0) {
                path.moveTo(point.scaledX(), point.scaledY())
            } else {
                path.lineTo(point.scaledX(), point.scaledY())
            }
        }
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = STROKE_WIDTH
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val bitmap = createBitmap(LETTER_IMAGE_SIZE, LETTER_IMAGE_SIZE, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).run {
        drawColor(Color.BLACK)
        drawPath(path, paint)
    }

    val pixels = IntArray(LETTER_IMAGE_SIZE * LETTER_IMAGE_SIZE)
    bitmap.getPixels(
        pixels, 0, LETTER_IMAGE_SIZE, 0, 0, LETTER_IMAGE_SIZE, LETTER_IMAGE_SIZE
    )
    bitmap.recycle()

    return FloatArray(pixels.size) { Color.red(pixels[it]) / 255f }
}
