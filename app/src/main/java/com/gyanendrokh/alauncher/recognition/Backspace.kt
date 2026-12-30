package com.gyanendrokh.alauncher.recognition

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

// Both are relative to the distance between the ends of the line.
private const val MAX_HEIGHT = 0.25f
private const val MAX_LENGTH = 1.2f

/** Whether [strokes] are a horizontal line in either direction, which deletes the last letter. */
fun isBackspace(strokes: List<List<Offset>>): Boolean {
    val line = strokes.singleOrNull() ?: return false
    if (line.size < 2) return false

    val width = abs(line.last().x - line.first().x)
    val height = line.maxOf { it.y } - line.minOf { it.y }
    // Longer when the line goes back and forth.
    val length = line.zipWithNext { a, b -> (b - a).getDistance() }.sum()

    return width > 0 && height <= width * MAX_HEIGHT && length <= width * MAX_LENGTH
}
