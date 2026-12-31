package com.gyanendrokh.alauncher.ui.screen

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.ui.component.AppIcon
import com.gyanendrokh.alauncher.ui.component.IconPosition
import com.gyanendrokh.alauncher.ui.component.ScreenTitle
import com.gyanendrokh.alauncher.ui.component.trackPosition
import com.gyanendrokh.alauncher.viewmodel.HiddenAppsState

/** The hidden apps, followed by the ones that can be hidden. */
@Composable
fun HiddenAppsScreen(
    state: HiddenAppsState,
    onHiddenChange: (AppEntity, Boolean) -> Unit,
    onOpenApp: (AppEntity, iconBounds: Rect?) -> Unit
) {
    fun LazyListScope.apps(apps: List<AppEntity>, isHidden: Boolean) {
        // With the same key in both sections, the list would scroll along when the first app on the
        // screen moves to the other one.
        items(items = apps, key = { "$isHidden ${it.key}" }, contentType = { "app" }) { app ->
            HiddenAppItem(
                app = app,
                isHidden = isHidden,
                onHiddenChange = { onHiddenChange(app, it) },
                onOpen = { iconBounds -> onOpenApp(app, iconBounds) },
                modifier = Modifier.animateItem()
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues()
    ) {
        item(key = "title", contentType = "title") {
            ScreenTitle(stringResource(R.string.hidden_apps))
        }

        item(key = "summary", contentType = "text") {
            SecondaryText(stringResource(R.string.hidden_apps_summary))
        }

        item(key = "hidden", contentType = "section") {
            SectionTitle(stringResource(R.string.hidden_apps_section))
        }

        if (state.hidden.isEmpty()) {
            item(key = "empty", contentType = "text") {
                SecondaryText(
                    text = stringResource(R.string.no_hidden_apps),
                    modifier = Modifier.animateItem()
                )
            }
        }

        apps(state.hidden, isHidden = true)

        item(key = "visible", contentType = "section") {
            SectionTitle(
                text = stringResource(R.string.visible_apps_section),
                modifier = Modifier.animateItem()
            )
        }

        apps(state.visible, isHidden = false)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            .semantics { heading() },
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SecondaryText(text: String, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalContentColor.current.copy(alpha = 0.7f)
    )
}

@Composable
private fun HiddenAppItem(
    app: AppEntity,
    isHidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
    onOpen: (iconBounds: Rect?) -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = remember { IconPosition() }

    Row(
        modifier = modifier
            .combinedClickable(
                role = Role.Checkbox,
                onClick = { onHiddenChange(!isHidden) },
                onLongClick = { onOpen(icon.bounds) }
            )
            .semantics { toggleableState = ToggleableState(isHidden) }
            .fillMaxWidth()
            .padding(vertical = 15.dp, horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app, modifier = Modifier.trackPosition(icon), size = 45.dp)

        Text(
            modifier = Modifier.weight(1f),
            text = app.label,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // The whole row is the click target.
        Checkbox(checked = isHidden, onCheckedChange = null)
    }
}
