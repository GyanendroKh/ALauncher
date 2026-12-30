package com.gyanendrokh.alauncher.ui.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

// Everything below is in dp, and speeds are in dp per millisecond.
private const val SLOW_WIDTH = 17f
private const val FAST_WIDTH = 9f
private const val FAST_SPEED = 2f

/** The distance over which the width adapts to a new speed. */
private const val WIDTH_SMOOTHING = 14f

/** The ends of a long enough stroke are this much thinner, over this length. */
private const val TIP_SCALE = 0.4f
private const val TIP_LENGTH = 45f

private const val LINE_LENGTH = 1.5f

/**
 * A stroke that looks like it was drawn with a brush: wide where the finger is slow, narrow where
 * it is fast, and with thin ends.
 */
class InkStroke(start: Offset, timeMillis: Long, private val density: Float) {

    private class Sample(val position: Offset, val width: Float, val distance: Float)

    private val _points = mutableListOf(start)

    /** Where the finger has been. */
    val points: List<Offset> = _points

    private var lastTimeMillis = timeMillis
    private var width = (SLOW_WIDTH + FAST_WIDTH) / 2 * density

    /** The smoothed stroke, up to the middle between the last two points. */
    private val samples = mutableListOf(Sample(start, width, distance = 0f))

    fun lineTo(point: Offset, timeMillis: Long) {
        val previous = _points.last()
        val length = (point - previous).getDistance()
        if (length == 0f) return

        val elapsed = (timeMillis - lastTimeMillis).coerceAtLeast(1)
        val speed = length / density / elapsed
        val targetWidth =
            lerp(SLOW_WIDTH, FAST_WIDTH, (speed / FAST_SPEED).coerceAtMost(1f)) * density
        width += (targetWidth - width) * (1 - exp(-length / (WIDTH_SMOOTHING * density)))

        _points += point
        lastTimeMillis = timeMillis
        curveTo(control = previous, end = lerp(previous, point, 0.5f))
    }

    private fun curveTo(control: Offset, end: Offset) {
        val start = samples.last()
        val length = (control - start.position).getDistance() + (end - control).getDistance()
        val steps = ceil(length / (LINE_LENGTH * density)).toInt().coerceAtLeast(1)

        for (step in 1..steps) {
            val fraction = step / steps.toFloat()
            val position = lerp(
                lerp(start.position, control, fraction),
                lerp(control, end, fraction),
                fraction
            )
            val last = samples.last()

            samples += Sample(
                position = position,
                width = lerp(start.width, width, fraction),
                distance = last.distance + (position - last.position).getDistance()
            )
        }
    }

    /** Calls [draw] with every line the stroke consists of. A dot is a line without a length. */
    fun forEachLine(draw: (start: Offset, end: Offset, width: Float) -> Unit) {
        val last = samples.last()
        val end = _points.last()
        val total = last.distance + (end - last.position).getDistance()

        // Short strokes have thicker ends, so that a dot doesn't suddenly shrink when it moves.
        val tipLength = min(TIP_LENGTH * density, total / 3)
        val tipScale = lerp(1f, TIP_SCALE, tipLength / (TIP_LENGTH * density))

        fun widthAt(width: Float, distance: Float): Float {
            val distanceToEnd = min(distance, total - distance)
            if (distanceToEnd >= tipLength) return width

            // Eases into the full width, for a round shape rather than that of a pencil.
            val fraction = sin(distanceToEnd.coerceAtLeast(0f) / tipLength * PI.toFloat() / 2)
            return width * lerp(tipScale, 1f, fraction)
        }

        for (index in 1 until samples.size) {
            val sample = samples[index]
            draw(samples[index - 1].position, sample.position, widthAt(sample.width, sample.distance))
        }
        draw(last.position, end, widthAt(width, total))
    }
}
