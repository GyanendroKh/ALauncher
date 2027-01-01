package com.gyanendrokh.alauncher.recognition

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.max

// These are relative to the height of the letter without its dot.
private const val MAX_DOT_SIZE = 0.25f
private const val MAX_DOT_OVERLAP = 0.1f
private const val MIN_HOOK_SIZE = 0.15f

/**
 * Returns the probabilities, see [CHARACTERS], when [strokes] are a line with a dot above it,
 * otherwise null.
 *
 * The model is unsure about these, it mixes up "i", "l" and "j". But only "i" and "j" have
 * a dot, and only "j" has a hook to the left.
 */
fun recognizeDottedLetter(strokes: List<List<Offset>>): FloatArray? {
    if (strokes.size != 2 || strokes.any { it.isEmpty() }) return null

    val (dot, line) = strokes.sortedBy { it.bounds().maxDimension }
    val dotBounds = dot.bounds()
    val lineBounds = line.bounds()
    val height = lineBounds.height

    if (dotBounds.maxDimension > height * MAX_DOT_SIZE) return null
    if (dotBounds.center.y > lineBounds.top + height * MAX_DOT_OVERLAP) return null

    val top = line.minBy { it.y }
    val end = if ((line.first() - top).getDistance() < (line.last() - top).getDistance()) {
        line.last()
    } else {
        line.first()
    }
    val direction = end - top
    // The line of an "i" or "j" ends near the bottom, unlike that of an "o" or a dash.
    if (direction.y < height / 2) return null

    // How far the line bends to the right of the direct way from its top to its end.
    val bend = line.maxOf {
        val offset = it - top
        (offset.x * direction.y - offset.y * direction.x) / direction.getDistance()
    }
    val isJ = bend > height * MIN_HOOK_SIZE

    return FloatArray(CHARACTERS.length + 1).also {
        it[CHARACTERS.indexOf('I')] = if (isJ) 0.1f else 0.9f
        it[CHARACTERS.indexOf('J')] = if (isJ) 0.9f else 0.1f
    }
}

private fun List<Offset>.bounds() =
    Rect(left = minOf { it.x }, top = minOf { it.y }, right = maxOf { it.x }, bottom = maxOf { it.y })

private val Rect.maxDimension get() = max(width, height)
