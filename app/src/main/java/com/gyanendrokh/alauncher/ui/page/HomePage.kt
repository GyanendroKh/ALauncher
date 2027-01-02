package com.gyanendrokh.alauncher.ui.page

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.CalendarEvent
import com.gyanendrokh.alauncher.model.HomeRow
import com.gyanendrokh.alauncher.model.Weather
import com.gyanendrokh.alauncher.model.WeatherCondition
import com.gyanendrokh.alauncher.model.homeRows
import com.gyanendrokh.alauncher.theme.LauncherTheme
import com.gyanendrokh.alauncher.ui.component.AppActions
import com.gyanendrokh.alauncher.ui.component.AppDragState
import com.gyanendrokh.alauncher.ui.component.AppItem
import com.gyanendrokh.alauncher.ui.component.BottomBar
import com.gyanendrokh.alauncher.ui.component.ClockWidget
import com.gyanendrokh.alauncher.ui.component.ContactActions
import com.gyanendrokh.alauncher.ui.component.ContactItem
import com.gyanendrokh.alauncher.ui.component.NextEvent
import com.gyanendrokh.alauncher.ui.component.ScribblePad
import com.gyanendrokh.alauncher.ui.component.WebSearchItem
import com.gyanendrokh.alauncher.viewmodel.HomeState

private const val MAX_HOME_APPS = 7
private val AppItemHeight = 76.dp
private val ShortWindowHeight = 480.dp

// Swipes that start this close to the edge open the app drawer, anywhere else they don't.
private val SwipeStripWidth = 40.dp

@Composable
fun HomePage(
    state: HomeState,
    events: List<CalendarEvent>,
    weather: Weather?,
    dock: List<AppEntity>,
    actions: AppActions,
    contactActions: ContactActions,
    onScribble: (strokes: List<List<Offset>>) -> Unit,
    onClearQuery: () -> Unit,
    onWebSearch: (query: String) -> Unit,
    onAppDrawerClick: () -> Unit,
    onTimeClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
    drag: AppDragState = remember { AppDragState() }
) {
    // In landscape on a phone, the clock moves next to the apps to leave enough room for drawing.
    val isShort = LocalWindowInfo.current.containerDpSize.height < ShortWindowHeight

    Column(
        modifier = modifier
            .fillMaxSize()
            // Letters and swipes that start at the edge of the screen are not meant to go back.
            .systemGestureExclusion()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .blockSwipes(endInset = SwipeStripWidth)
            .safeDrawingPadding()
            .padding(vertical = if (isShort) 8.dp else 20.dp)
    ) {
        if (isShort) {
            Row(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.weight(1f)) {
                    ClockWidget(weather, onTimeClick, onDateClick, onWeatherClick)
                    QueryBar(state, events, onClearQuery, onEventClick)
                }

                AppsPad(
                    state = state,
                    actions = actions,
                    contactActions = contactActions,
                    onScribble = onScribble,
                    onWebSearch = onWebSearch,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            ClockWidget(weather, onTimeClick, onDateClick, onWeatherClick)

            QueryBar(state, events, onClearQuery, onEventClick)

            AppsPad(
                state = state,
                actions = actions,
                contactActions = contactActions,
                onScribble = onScribble,
                onWebSearch = onWebSearch,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }

        BottomBar(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (isShort) 8.dp else 20.dp),
            apps = dock,
            actions = actions,
            onAppDrawerClick = onAppDrawerClick,
            drag = drag
        )
    }
}

/**
 * Keeps horizontal swipes from the pager behind this, except for those that start in the strip at
 * the end that is [endInset] wide.
 */
@Composable
private fun Modifier.blockSwipes(endInset: Dp): Modifier {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    return pointerInput(endInset, isRtl) {
        awaitEachGesture {
            // The initial pass comes before the content consumes the touch. It is only consumed
            // already when it stops the pager while that is still moving.
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            val distanceToEnd = if (isRtl) down.position.x else size.width - down.position.x
            if (distanceToEnd < endInset.toPx()) return@awaitEachGesture

            // The content is next. Skip its turn, as it consumes the touch.
            awaitFirstDown(requireUnconsumed = false)

            // Only consumes swipes, so that the content still receives taps.
            val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                change.consume()
            } ?: return@awaitEachGesture

            horizontalDrag(start.id) { it.consume() }
        }
    }
}

/** The apps, which can be drawn on. */
@Composable
private fun AppsPad(
    state: HomeState,
    actions: AppActions,
    contactActions: ContactActions,
    onScribble: (strokes: List<List<Offset>>) -> Unit,
    onWebSearch: (query: String) -> Unit,
    modifier: Modifier = Modifier
) {
    ScribblePad(
        modifier = modifier,
        onScribble = onScribble,
        enabled = !state.isLoading,
        endInset = SwipeStripWidth
    ) {
        when {
            state.isLoading -> CircularProgressIndicator()
            state.apps.isEmpty() && state.query.isEmpty() -> Text(
                text = stringResource(R.string.no_apps_found),
                style = MaterialTheme.typography.titleLarge
            )

            else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // The list doesn't scroll, only show what fits.
                val count = (maxHeight / AppItemHeight).toInt().coerceIn(1, MAX_HOME_APPS)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = if (state.query.isEmpty()) {
                        Arrangement.SpaceAround
                    } else {
                        Arrangement.Top
                    }
                ) {
                    homeRows(state.query, state.apps, state.contacts, count).forEach { row ->
                        when (row) {
                            is HomeRow.App -> key(row.app.key) {
                                AppItem(app = row.app, actions = actions)
                            }

                            is HomeRow.Person -> key(row.contact.key) {
                                ContactItem(contact = row.contact, actions = contactActions)
                            }

                            is HomeRow.Web -> WebSearchItem(
                                query = row.query,
                                onClick = { onWebSearch(row.query) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shows the letters drawn so far, how to draw them, or the next event. Always takes up the same
 * space.
 */
@Composable
private fun QueryBar(
    state: HomeState,
    events: List<CalendarEvent>,
    onClear: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 12.dp, end = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.query.isNotEmpty()) {
            Text(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                // A space at the end would not be visible.
                text = if (state.query.endsWith(' ')) "${state.query.trimEnd()}␣" else state.query,
                style = MaterialTheme.typography.headlineLarge
            )
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = stringResource(R.string.clear)
                )
            }
        } else if (state.showHint && !state.isLoading) {
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = stringResource(R.string.scribble_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = 0.7f)
            )
        } else {
            NextEvent(events = events, onClick = onEventClick)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF303030)
@Composable
private fun HomePagePreview() {
    val apps = listOf("Camera", "Calendar", "Contacts", "Clock").map {
        AppEntity(label = it, packageName = it, activityName = it)
    }

    LauncherTheme {
        HomePage(
            state = HomeState(isLoading = false, query = "C", apps = apps),
            events = emptyList(),
            weather = Weather(WeatherCondition.PartlyCloudy, celsius = 21.0, isDay = true),
            dock = apps,
            actions = AppActions(),
            contactActions = ContactActions(),
            onScribble = {},
            onClearQuery = {},
            onWebSearch = {},
            onAppDrawerClick = {},
            onTimeClick = {},
            onDateClick = {},
            onWeatherClick = {},
            onEventClick = {}
        )
    }
}
