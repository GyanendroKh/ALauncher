package com.gyanendrokh.alauncher.ui.component

import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.gyanendrokh.alauncher.data.AppSection
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sign

val FastScrollerWidth = 28.dp

private val MaxLetterHeight = 24.dp
private val MinLetterHeight = 14.dp

// The current letter is this much larger than the others.
private const val MAX_SCALE = 2.5f

// How much more space there is next to the current letter, compared to the height of a letter. The
// letters further away get less, just as they are enlarged less.
private const val MAX_EXTRA_SPACE = 0.5f

// How far the current letter moves away from the edge, so that the finger doesn't cover it.
private val MaxShift = 76.dp

// Up to the first distance from the edge, the list is faded the most. From the second one on, it is
// not faded at all.
private val FadeStart = 90.dp
private val FadeEnd = 150.dp
private const val FADED_ALPHA = 0.25f

// How bright the letters are that are not near the current one.
private const val MIN_ALPHA = 0.6f

// From this many letters away, they are as small and dark as they get.
private const val EMPHASIS_RADIUS = 4

/** From 1 for the current letter to 0 for those that are at least [EMPHASIS_RADIUS] away. */
private fun emphasis(distance: Int): Float =
    (1 - distance.toFloat() / EMPHASIS_RADIUS).coerceAtLeast(0f)

/** How far a letter moves away from the current one, compared to the height of a letter. */
private fun spread(distance: Int): Float =
    MAX_EXTRA_SPACE * (0 until distance).map(::emphasis).sum()

/** Tells the list behind a [FastScroller] whether it is used. */
@Stable
class FastScrollerState {
    var isScrolling by mutableStateOf(false)
        internal set
}

/**
 * The letters of the [sections] below each other. Touching one of them selects its section. It
 * stands out while it is touched, and so do the letters around it, the closer the more. They also
 * make way for the finger.
 *
 * @param state for [fadeBehind], which makes the letters stand out from the list
 */
@Composable
fun FastScroller(
    sections: List<AppSection>,
    onSelect: (AppSection) -> Unit,
    modifier: Modifier = Modifier,
    state: FastScrollerState = remember { FastScrollerState() },
    contentPadding: PaddingValues = PaddingValues()
) {
    if (sections.size < 2) return

    val haptics = LocalHapticFeedback.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    var selected by remember(sections) { mutableStateOf<Int?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .width(FastScrollerWidth)
            .fillMaxHeight()
            .padding(contentPadding)
            // Screen readers scroll the list itself.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        // Leaves out letters when there isn't enough space for all of them.
        fun letterHeight(step: Int): Dp {
            // The letters need some space to spread in both directions.
            val count = ceil(sections.size.toFloat() / step) + 2 * spread(EMPHASIS_RADIUS)
            return min(maxHeight / count, MaxLetterHeight)
        }

        val step = (1..sections.size).firstOrNull { letterHeight(it) >= MinLetterHeight }
            ?: sections.size
        val letterHeight = letterHeight(step)
        val sectionHeight = letterHeight / step

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sectionHeight * sections.size)
                .pointerInput(sections, state) {
                    fun select(y: Float) {
                        val index = (y / size.height * sections.size).toInt()
                            .coerceIn(0, sections.lastIndex)
                        if (index == selected) return

                        selected = index
                        state.isScrolling = true
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        currentOnSelect(sections[index])
                    }

                    awaitEachGesture {
                        try {
                            val down = awaitFirstDown()
                            if (!awaitScrollStart(down)) return@awaitEachGesture

                            var change = currentEvent.changes.find { it.id == down.id }
                            while (change != null && !change.isConsumed) {
                                // The pager behind this must not take over.
                                change.consume()
                                select(change.position.y)

                                if (!change.pressed) break
                                change = awaitPointerEvent().changes.find { it.id == down.id }
                            }
                        } finally {
                            selected = null
                            state.isScrolling = false
                        }
                    }
                }
        ) {
            for (first in sections.indices step step) {
                val current = selected
                // The current letter is always there, in place of the one that is shown otherwise.
                val index = current?.takeIf { it in first until first + step } ?: first
                val distance = current?.let { first / step - it / step }

                Letter(
                    letter = sections[index].letter,
                    emphasis = distance?.let { emphasis(abs(it)) } ?: 0f,
                    shift = letterHeight * (distance?.let { spread(abs(it)) * it.sign } ?: 0f),
                    modifier = Modifier
                        .offset(y = sectionHeight * first)
                        .fillMaxWidth()
                        .height(letterHeight)
                )
            }
        }
    }
}

/**
 * Waits until the finger moves up or down, is lifted, or rests. Returns false when it moves sideways
 * instead: the letters are at the edge of the screen, where the gesture to go back starts.
 */
private suspend fun AwaitPointerEventScope.awaitScrollStart(down: PointerInputChange): Boolean =
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var isScroll: Boolean? = null

        while (isScroll == null) {
            val change = awaitPointerEvent().changes.find { it.id == down.id }
            val (x, y) = (change ?: down).position - down.position

            isScroll = when {
                // Also consumed when the system has recognized its gesture first.
                change == null || change.isConsumed -> false
                !change.pressed -> true
                hypot(x, y) > viewConfiguration.touchSlop -> abs(y) > abs(x)
                else -> null
            }
        }
        isScroll
    } ?: true

/**
 * Fades out the end of the list behind a [FastScroller] while that is used. The letters are on top
 * of the app icons then. Only the list changes, what is behind it stays the same.
 */
@Composable
fun Modifier.fadeBehind(state: FastScrollerState): Modifier {
    val fade by animateFloatAsState(if (state.isScrolling) 1f else 0f)

    return graphicsLayer {
        // Only what is in this layer is faded.
        compositingStrategy =
            if (fade > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        if (fade == 0f) return@drawWithContent

        val isRtl = layoutDirection == LayoutDirection.Rtl
        fun fromEnd(distance: Dp) = if (isRtl) distance.toPx() else size.width - distance.toPx()

        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 1 - (1 - FADED_ALPHA) * fade),
                1f to Color.Black,
                startX = fromEnd(FadeStart),
                endX = fromEnd(FadeEnd)
            ),
            blendMode = BlendMode.DstIn
        )
    }
}

/**
 * @param emphasis from 0 for a small and dark letter to 1 for a large and bright one
 * @param shift how far down the letter is from where it usually is
 */
@Composable
private fun Letter(letter: Char, emphasis: Float, shift: Dp, modifier: Modifier = Modifier) {
    val animatedEmphasis by animateFloatAsState(emphasis)
    val animatedShift by animateDpAsState(shift)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier = modifier.graphicsLayer {
            val scale = 1 + (MAX_SCALE - 1) * animatedEmphasis
            scaleX = scale
            scaleY = scale
            translationX = MaxShift.toPx() * animatedEmphasis * if (isRtl) 1 else -1
            translationY = animatedShift.toPx()
            alpha = MIN_ALPHA + (1 - MIN_ALPHA) * animatedEmphasis
            // Letters that are not opaque would be blurry otherwise.
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter.toString(),
            fontSize = 11.sp,
            lineHeight = 11.sp,
            // Makes it stand out from white icons.
            style = LocalTextStyle.current.copy(
                shadow = Shadow(blurRadius = with(LocalDensity.current) { 3.dp.toPx() })
            )
        )
    }
}
