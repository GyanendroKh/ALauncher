package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity

// A finger never rests completely. The menu would disappear again if a drag started right away.
private val DragStartDistance = 16.dp

// An app counts as being on the dock a bit before it gets there, and anywhere below.
private val DockMargin = 24.dp

/**
 * An app that is being dragged to the dock. Dragging starts with a long press, which shows the menu
 * of the app as long as the finger doesn't move.
 */
@Stable
class AppDragState {

    private class Prepared(val app: AppEntity, val origin: Offset, val onStart: () -> Unit)

    /** Null while nothing is dragged. */
    var app: AppEntity? by mutableStateOf(null)
        private set

    /** Where the finger is, relative to the [AppDragHost]. Only updated while dragging. */
    var position by mutableStateOf(Offset.Zero)
        private set

    /** The bounds of the dock relative to the [AppDragHost], or null when it isn't there. */
    var dockBounds: Rect? by mutableStateOf(null)

    /** From 0 at the start of the dock to 1 at its end, or null when the app is not on it. */
    fun positionInDock(density: Density, isRtl: Boolean): Float? {
        val bounds = dockBounds ?: return null
        val margin = with(density) { DockMargin.toPx() }
        if (app == null || position.y < bounds.top - margin) return null
        if (position.x !in bounds.left..bounds.right || bounds.width <= 0) return null

        val fraction = (position.x - bounds.left) / bounds.width
        return if (isRtl) 1 - fraction else fraction
    }

    private var finger: Offset? = null
    private var prepared: Prepared? = null

    /** Call on a long press. The [app] is dragged, and [onStart] called, when the finger moves. */
    fun prepare(app: AppEntity, onStart: () -> Unit) {
        // Screen readers can do a long press without touching anything.
        prepared = finger?.let { Prepared(app, origin = it, onStart) }
    }

    internal fun moveTo(position: Offset, startDistance: Float) {
        finger = position

        val next = prepared
        if (next != null && (position - next.origin).getDistance() > startDistance) {
            prepared = null
            app = next.app
            next.onStart()
        }
        if (app != null) this.position = position
    }

    internal fun end() {
        finger = null
        prepared = null
        app = null
    }
}

/**
 * Lets the apps in [content] be dragged, on top of everything else.
 *
 * This is where the finger is followed, and not in the item that was pressed: that one is gone as
 * soon as the list of apps makes way for the dock.
 *
 * @param onDrop called with the position in the dock, see [AppDragState.positionInDock]
 */
@Composable
fun AppDragHost(
    state: AppDragState,
    onDrop: (app: AppEntity, position: Float) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val currentOnDrop by rememberUpdatedState(onDrop)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier = modifier.pointerInput(state, isRtl) {
            awaitEachGesture {
                try {
                    // The initial pass comes before the content gets to see the touch.
                    val down =
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    state.moveTo(down.position, DragStartDistance.toPx())

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.find { it.id == down.id } ?: break
                        // The events that are made up for a cancelled gesture are already consumed.
                        if (change.isConsumed) break

                        state.moveTo(change.position, DragStartDistance.toPx())
                        val app = state.app
                        if (app != null) event.changes.forEach { it.consume() }

                        if (!change.pressed) {
                            val position = state.positionInDock(density = this, isRtl)
                            if (app != null && position != null) currentOnDrop(app, position)
                            break
                        }
                    }
                } finally {
                    state.end()
                }
            }
        }
    ) {
        content()

        state.app?.let { app ->
            val size = dimensionResource(R.dimen.app_icon_size)

            AppIcon(
                app = app,
                modifier = Modifier
                    .offset {
                        val center = Offset(size.toPx() / 2, size.toPx() / 2)
                        (state.position - center).round()
                    }
                    .alpha(0.9f),
                size = size
            )
        }
    }
}
