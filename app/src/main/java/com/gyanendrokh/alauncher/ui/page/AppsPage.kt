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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.data.sections
import com.gyanendrokh.alauncher.ui.component.AppActions
import com.gyanendrokh.alauncher.ui.component.AppItem
import com.gyanendrokh.alauncher.ui.component.FastScroller
import com.gyanendrokh.alauncher.ui.component.FastScrollerWidth
import com.gyanendrokh.alauncher.viewmodel.DrawerState

/** @param isActive whether this is the page the user is looking at */
@Composable
fun AppsPage(
    state: DrawerState,
    query: String,
    onQueryChange: (String) -> Unit,
    isActive: Boolean,
    actions: AppActions,
    onStoreClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    LaunchedEffect(isActive) {
        if (!isActive) {
            focusManager.clearFocus()
            listState.scrollToItem(0)
        }
    }

    // The best match comes first.
    LaunchedEffect(state.query) { listState.scrollToItem(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .padding(top = 20.dp)
    ) {
        Header(onStoreClick = onStoreClick, onSettingsClick = onSettingsClick)

        SearchField(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = { state.apps.firstOrNull()?.let(actions.open) }
        )

        if (state.isLoading || state.apps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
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
            val bottomInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)

            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    // The items have some space at the end themselves.
                    contentPadding = PaddingValues(
                        end = FastScrollerWidth - 16.dp,
                        bottom = bottomInset.asPaddingValues().calculateBottomPadding()
                    )
                ) {
                    items(items = state.apps, key = { it.key }, contentType = { "app" }) { app ->
                        AppItem(app = app, actions = actions, modifier = Modifier.animateItem())
                    }
                }

                // Search results are sorted by how well they match.
                if (state.query.isBlank()) {
                    FastScroller(
                        sections = sections,
                        onSelect = { listState.requestScrollToItem(it.index) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .windowInsetsPadding(bottomInset)
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(onStoreClick: () -> Unit, onSettingsClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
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

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.search_apps)) },
        leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.clear)
                    )
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Go
        ),
        keyboardActions = KeyboardActions(onGo = { onSearch() })
    )
}
