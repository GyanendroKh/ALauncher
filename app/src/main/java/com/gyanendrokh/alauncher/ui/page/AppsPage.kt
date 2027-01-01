package com.gyanendrokh.alauncher.ui.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.data.sections
import com.gyanendrokh.alauncher.ui.component.AppActions
import com.gyanendrokh.alauncher.ui.component.AppItem
import com.gyanendrokh.alauncher.ui.component.FastScroller
import com.gyanendrokh.alauncher.ui.component.FastScrollerState
import com.gyanendrokh.alauncher.ui.component.FastScrollerWidth
import com.gyanendrokh.alauncher.ui.component.fadeBehind
import com.gyanendrokh.alauncher.viewmodel.DrawerState

// The space between the header and the apps, where they fade out when they are scrolled.
private val TopFadeHeight = 32.dp

/** @param isActive whether this is the page the user is looking at */
@Composable
fun AppsPage(
    state: DrawerState,
    isActive: Boolean,
    actions: AppActions,
    onStoreClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val fastScrollerState = remember { FastScrollerState() }

    LaunchedEffect(isActive) {
        if (!isActive) listState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .padding(top = 20.dp)
    ) {
        Header(onStoreClick = onStoreClick, onSettingsClick = onSettingsClick)

        if (state.isLoading || state.apps.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator()
                } else {
                    Text(
                        text = stringResource(R.string.no_apps_found),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
        } else {
            val sections = remember(state.apps) { state.apps.sections() }
            val bottomPadding =
                WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()

            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .fadeTop(TopFadeHeight)
                        .fadeBehind(fastScrollerState),
                    state = listState,
                    // The items have some space at the end themselves.
                    contentPadding = PaddingValues(
                        top = TopFadeHeight,
                        end = FastScrollerWidth - 16.dp,
                        bottom = bottomPadding
                    )
                ) {
                    items(items = state.apps, key = { it.key }, contentType = { "app" }) { app ->
                        AppItem(app = app, actions = actions, modifier = Modifier.animateItem())
                    }
                }

                FastScroller(
                    sections = sections,
                    onSelect = { listState.requestScrollToItem(it.index) },
                    modifier = Modifier.align(Alignment.CenterEnd),
                    state = fastScrollerState,
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding + 8.dp)
                )
            }
        }
    }
}

/** Fades out what is in the topmost [height], instead of cutting it off at the top. */
private fun Modifier.fadeTop(height: Dp): Modifier =
    // Only what is in this layer is faded, not the wallpaper.
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black,
                    endY = height.toPx()
                ),
                blendMode = BlendMode.DstIn
            )
        }

@Composable
private fun Header(onStoreClick: () -> Unit, onSettingsClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(R.string.apps),
            style = MaterialTheme.typography.headlineLarge
        )

        IconButton(onClick = onStoreClick) {
            Icon(
                modifier = Modifier.size(28.dp),
                painter = painterResource(R.drawable.ic_icons8_google_play),
                contentDescription = stringResource(R.string.open_app_store)
            )
        }

        IconButton(onClick = onSettingsClick) {
            Icon(
                modifier = Modifier.size(28.dp),
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.settings)
            )
        }
    }
}
