package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity

/** The dock: the app drawer button, with half of the [apps] on each side. */
@Composable
fun BottomBar(
    apps: List<AppEntity>,
    actions: AppActions,
    onAppDrawerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val buttonPosition = (apps.size + 1) / 2

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        apps.take(buttonPosition).forEach { DockItem(it, actions) }

        IconButton(
            modifier = Modifier
                .size(dimensionResource(R.dimen.dock_icon_size))
                .border(width = 1.dp, color = LocalContentColor.current, shape = CircleShape),
            onClick = onAppDrawerClick
        ) {
            Icon(
                modifier = Modifier.size(36.dp),
                imageVector = Icons.AutoMirrored.Outlined.List,
                contentDescription = stringResource(R.string.open_app_drawer)
            )
        }

        apps.drop(buttonPosition).forEach { DockItem(it, actions) }
    }
}

@Composable
private fun DockItem(app: AppEntity, actions: AppActions) = key(app.key) {
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .combinedClickable(
                onClick = { actions.open(app) },
                onLongClickLabel = stringResource(R.string.app_menu),
                onLongClick = { showMenu = true }
            )
            .padding(2.dp)
    ) {
        AppIcon(
            app = app,
            size = dimensionResource(R.dimen.dock_icon_size),
            contentDescription = app.label
        )
        AppMenu(app, actions, expanded = showMenu, onDismiss = { showMenu = false })
    }
}
