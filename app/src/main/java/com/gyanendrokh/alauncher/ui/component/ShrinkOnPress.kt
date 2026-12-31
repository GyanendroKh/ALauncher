package com.gyanendrokh.alauncher.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch

private const val PRESSED_SCALE = 0.85f
private const val PRESS_MILLIS = 80

/** Makes an icon smaller while it is pressed, and bounce back after that. */
@Composable
fun Modifier.shrinkOnPress(interactionSource: InteractionSource): Modifier {
    val scale = remember { Animatable(1f) }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                // Finishes before the release is handled. The two come at the same time for a quick
                // tap, which would not be visible otherwise.
                is PressInteraction.Press -> scale.animateTo(PRESSED_SCALE, tween(PRESS_MILLIS))

                is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                    scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
            }
        }
    }

    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
