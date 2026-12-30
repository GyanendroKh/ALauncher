package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.gyanendrokh.alauncher.data.AppSection
import kotlin.math.ceil

val FastScrollerWidth = 28.dp

private val MaxLetterHeight = 24.dp
private val MinLetterHeight = 14.dp
private val BubbleSize = 64.dp

/** The letters of the [sections] below each other. Touching one of them selects its section. */
@Composable
fun FastScroller(
    sections: List<AppSection>,
    onSelect: (AppSection) -> Unit,
    modifier: Modifier = Modifier
) {
    if (sections.size < 2) return

    val haptics = LocalHapticFeedback.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    var selected by remember(sections) { mutableStateOf<Int?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .width(FastScrollerWidth)
            .fillMaxHeight()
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
            for (index in sections.indices step step) {
                Box(
                    modifier = Modifier
                        .offset(y = sectionHeight * index)
                        .fillMaxWidth()
                        .height(sectionHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sections[index].letter.toString(),
                        fontSize = 11.sp,
                        lineHeight = 11.sp,
                        color = LocalContentColor.current.copy(alpha = 0.7f)
                    )
                }
            }

            selected?.let { index ->
                Box(
                    modifier = Modifier
                        .offset(
                            x = -BubbleSize - 16.dp,
                            y = sectionHeight * index + (sectionHeight - BubbleSize) / 2
                        )
                        .requiredSize(BubbleSize)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sections[index].letter.toString(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}
