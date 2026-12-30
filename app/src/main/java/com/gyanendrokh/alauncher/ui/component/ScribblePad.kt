package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long to wait for another stroke before a letter counts as finished. */
private const val LETTER_TIMEOUT_MILLIS = 700L

/** How long taps are still ignored after that, in case the dot of an "i" comes a bit late. */
private const val LATE_TAP_MILLIS = 300L

private class Scribble {
    val strokes = mutableListOf<MutableList<Offset>>()
    val path = Path()

    /** The path itself is not observable, reading this makes the drawing follow it. */
    var revision by mutableIntStateOf(0)
        private set

    /** Whether a letter is being drawn, in which case every touch belongs to it, even a tap. */
    var isActive = false

    fun moveTo(point: Offset) {
        strokes += mutableListOf(point)
        path.moveTo(point.x, point.y)
        // Makes a tap visible, as a dot.
        path.lineTo(point.x, point.y)
        revision++
    }

    fun lineTo(point: Offset) {
        strokes.last() += point
        path.lineTo(point.x, point.y)
        revision++
    }

    fun clear() {
        strokes.clear()
        path.rewind()
        revision++
    }
}

/**
 * Lets the user draw letters with a finger on top of [content], which still receives taps, except
 * for those that are part of a letter.
 *
 * @param endInset width of the strip at the end where a letter can't start, so that swipes there
 * reach the pager behind the pad
 */
@Composable
fun ScribblePad(
    onScribble: (strokes: List<List<Offset>>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    endInset: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val scribble = remember { Scribble() }
    val scope = rememberCoroutineScope()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnScribble by rememberUpdatedState(onScribble)

    Box(
        modifier = modifier
            .clipToBounds()
            .drawWithContent {
                drawContent()

                if (scribble.revision > 0) {
                    drawPath(
                        path = scribble.path,
                        color = Color.White,
                        style = Stroke(
                            width = 7.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
            .pointerInput(enabled, endInset, isRtl) {
                if (!enabled) return@pointerInput

                var timeout: Job? = null

                awaitEachGesture {
                    // The initial pass comes before the content gets to see the touch.
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    if (down.isConsumed) return@awaitEachGesture

                    if (scribble.isActive) {
                        timeout?.cancel()
                        down.consume()
                        scribble.moveTo(down.position)
                    } else {
                        val distanceToEnd =
                            if (isRtl) down.position.x else size.width - down.position.x
                        if (distanceToEnd < endInset.toPx()) return@awaitEachGesture

                        // The content is next. Skip its turn, as it consumes the touch.
                        awaitFirstDown(requireUnconsumed = false)

                        val start = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                            change.consume()
                        } ?: return@awaitEachGesture

                        scribble.isActive = true
                        scribble.moveTo(down.position)
                        scribble.lineTo(start.position)
                    }

                    try {
                        val isComplete = drawStroke(down.id, scribble)

                        // Without a line it is a late dot, the letter it belongs to is done.
                        val hasLine = scribble.strokes.any { stroke ->
                            stroke.any {
                                (it - stroke[0]).getDistance() > viewConfiguration.touchSlop
                            }
                        }
                        if (!isComplete || !hasLine) scribble.clear()
                    } finally {
                        timeout = scope.launch {
                            if (scribble.strokes.isNotEmpty()) {
                                delay(LETTER_TIMEOUT_MILLIS)
                                currentOnScribble(scribble.strokes.map { it.toList() })
                                scribble.clear()
                            }
                            delay(LATE_TAP_MILLIS)
                            scribble.isActive = false
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Adds the movement of [pointer] to [scribble] until all fingers are lifted. Returns false when
 * the system took over the gesture.
 *
 * Every event is consumed, also those of other fingers and those without any movement. The pager
 * behind the pad would otherwise take over the gesture.
 */
private suspend fun AwaitPointerEventScope.drawStroke(
    pointer: PointerId,
    scribble: Scribble
): Boolean {
    var isDown = true

    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)

        val change = event.changes.find { it.id == pointer }
        if (isDown && change != null) {
            // The events that are made up for a cancelled gesture are already consumed.
            if (change.isConsumed) return false

            if (change.positionChanged()) {
                change.historical.forEach { scribble.lineTo(it.position) }
                scribble.lineTo(change.position)
            }
            isDown = change.pressed
        }

        event.changes.forEach { it.consume() }
        if (event.changes.none { it.pressed }) return true
    }
}
