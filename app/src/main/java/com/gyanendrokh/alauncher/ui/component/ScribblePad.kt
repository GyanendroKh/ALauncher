package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** How long to wait for another stroke before a letter counts as finished. */
private const val LETTER_TIMEOUT_MILLIS = 700L

private class Scribble {
    val strokes = mutableListOf<MutableList<Offset>>()
    val path = Path()

    /** The path itself is not observable, reading this makes the drawing follow it. */
    var revision by mutableIntStateOf(0)
        private set

    var isDrawing by mutableStateOf(false)

    fun moveTo(point: Offset) {
        strokes += mutableListOf(point)
        path.moveTo(point.x, point.y)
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
 * Lets the user draw letters with a finger on top of [content], which still receives taps.
 *
 * @param endInset width of the strip at the end where drawing can't start, so that swipes there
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
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnScribble by rememberUpdatedState(onScribble)

    LaunchedEffect(scribble.isDrawing) {
        if (scribble.isDrawing || scribble.strokes.isEmpty()) return@LaunchedEffect

        delay(LETTER_TIMEOUT_MILLIS)
        currentOnScribble(scribble.strokes.map { it.toList() })
        scribble.clear()
    }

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

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val distanceToEnd =
                        if (isRtl) down.position.x else size.width - down.position.x
                    if (distanceToEnd < endInset.toPx()) return@awaitEachGesture

                    val start = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                    } ?: return@awaitEachGesture

                    scribble.isDrawing = true
                    try {
                        scribble.moveTo(down.position)
                        scribble.lineTo(start.position)

                        drag(start.id) { change ->
                            change.historical.forEach { scribble.lineTo(it.position) }
                            scribble.lineTo(change.position)
                            change.consume()
                        }
                    } finally {
                        scribble.isDrawing = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}
