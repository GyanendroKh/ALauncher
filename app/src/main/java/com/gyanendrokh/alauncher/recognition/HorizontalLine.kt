package com.gyanendrokh.alauncher.recognition

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

// Both are relative to the distance between the ends of the line.
private const val MAX_HEIGHT = 0.25f
private const val MAX_LENGTH = 1.2f

/** A line that edits the letters drawn so far, named after the direction it is drawn in. */
enum class HorizontalLine {
    /** Deletes the last letter. */
    Left,

    /** Adds a space. */
    Right
}

/** Returns null when [strokes] are something else than a horizontal line. */
fun recognizeHorizontalLine(strokes: List<List<Offset>>): HorizontalLine? {
    val line = strokes.singleOrNull() ?: return null
    if (line.size < 2) return null

    val distance = line.last().x - line.first().x
    val width = abs(distance)
    val height = line.maxOf { it.y } - line.minOf { it.y }
    // Longer when the line goes back and forth.
    val length = line.zipWithNext { a, b -> (b - a).getDistance() }.sum()

    return when {
        width == 0f || height > width * MAX_HEIGHT || length > width * MAX_LENGTH -> null
        distance < 0 -> HorizontalLine.Left
        else -> HorizontalLine.Right
    }
}
