package com.gyanendrokh.alauncher.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.gyanendrokh.alauncher.data.AppSection
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min

val FastScrollerWidth = 28.dp

private val MaxLetterHeight = 24.dp
private val MinLetterHeight = 14.dp

// The current letter is this much larger than the others. It gets smaller when they are close to
// each other, so that they don't overlap.
private const val MAX_SCALE = 2.5f
private const val MAX_SCALE_WHEN_DENSE = 1.8f

// How far the current letter moves away from the edge, so that the finger doesn't cover it.
private val MaxShift = 36.dp

// The letters are on top of the app icons then, which are dimmed up to this far from the edge.
private val ScrimWidth = 120.dp
private const val SCRIM_ALPHA = 0.85f

// How bright the letters are that are not near the current one.
private const val MIN_ALPHA = 0.6f

// From this many letters away, they are as small and dark as they get.
private const val EMPHASIS_RADIUS = 4f

/**
 * The letters of the [sections] below each other. Touching one of them selects its section. It
 * stands out while it is touched, and so do the letters around it, the closer the more. They also
 * make way for the finger.
 *
 * @param contentPadding space around the letters, which is still dimmed while scrolling
 */
@Composable
fun FastScroller(
    sections: List<AppSection>,
    onSelect: (AppSection) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues()
) {
    if (sections.size < 2) return

    val haptics = LocalHapticFeedback.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    var selected by remember(sections) { mutableStateOf<Int?>(null) }

    val scrimAlpha by animateFloatAsState(if (selected != null) SCRIM_ALPHA else 0f)

    BoxWithConstraints(
        modifier = modifier
            .width(FastScrollerWidth)
            .fillMaxHeight()
            .drawBehind { drawScrim(scrimAlpha) }
            .padding(contentPadding)
            // Screen readers scroll the list itself.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        val sectionHeight = min(maxHeight / sections.size, MaxLetterHeight)
        // Leaves out letters when there isn't enough space for all of them.
        val step = ceil(MinLetterHeight / sectionHeight).toInt().coerceAtLeast(1)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sectionHeight * sections.size)
                .pointerInput(sections) {
                    fun select(y: Float) {
                        val index = (y / size.height * sections.size).toInt()
                            .coerceIn(0, sections.lastIndex)
                        if (index == selected) return

                        selected = index
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        currentOnSelect(sections[index])
                    }

                    awaitEachGesture {
                        try {
                            val down = awaitFirstDown()
                            down.consume()
                            select(down.position.y)

                            while (true) {
                                val change = awaitPointerEvent().changes.find { it.id == down.id }
                                if (change == null || change.isConsumed || !change.pressed) break

                                // The pager behind this must not take over.
                                change.consume()
                                select(change.position.y)
                            }
                        } finally {
                            selected = null
                        }
                    }
                }
        ) {
            val letterHeight = sectionHeight * step
            val maxScale = (MAX_SCALE_WHEN_DENSE * (letterHeight / MinLetterHeight))
                .coerceAtMost(MAX_SCALE)

            for (first in sections.indices step step) {
                val current = selected
                // The current letter is always there, in place of the one that is shown otherwise.
                val index = current?.takeIf { it in first until first + step } ?: first
                val distance = current?.let { abs(it / step - first / step) }

                Letter(
                    letter = sections[index].letter,
                    emphasis = distance?.let { (1 - it / EMPHASIS_RADIUS).coerceAtLeast(0f) } ?: 0f,
                    maxScale = maxScale,
                    modifier = Modifier
                        .offset(y = sectionHeight * first)
                        .fillMaxWidth()
                        .height(letterHeight)
                )
            }
        }
    }
}

/** Gets darker towards the edge of the screen. */
private fun DrawScope.drawScrim(alpha: Float) {
    if (alpha == 0f) return

    val isRtl = layoutDirection == LayoutDirection.Rtl
    val edge = if (isRtl) 0f else size.width
    val end = if (isRtl) ScrimWidth.toPx() else size.width - ScrimWidth.toPx()

    drawRect(
        brush = Brush.horizontalGradient(
            0f to Color.Black,
            0.6f to Color.Black.copy(alpha = 0.8f),
            1f to Color.Transparent,
            startX = edge,
            endX = end
        ),
        topLeft = Offset(min(edge, end), 0f),
        size = Size(abs(edge - end), size.height),
        alpha = alpha
    )
}

/** @param emphasis from 0 for a small and dark letter to 1 for a large and bright one */
@Composable
private fun Letter(letter: Char, emphasis: Float, maxScale: Float, modifier: Modifier = Modifier) {
    val animatedEmphasis by animateFloatAsState(emphasis)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier = modifier.graphicsLayer {
            val scale = 1 + (maxScale - 1) * animatedEmphasis
            scaleX = scale
            scaleY = scale
            translationX = MaxShift.toPx() * animatedEmphasis * if (isRtl) 1 else -1
            alpha = MIN_ALPHA + (1 - MIN_ALPHA) * animatedEmphasis
            // Letters that are not opaque would be blurry otherwise.
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
        contentAlignment = Alignment.Center
    ) {
        Text(text = letter.toString(), fontSize = 11.sp, lineHeight = 11.sp)
    }
}
