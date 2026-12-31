package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.data.AppRepository
import com.gyanendrokh.alauncher.data.appsBeforeDrawerButton
import com.gyanendrokh.alauncher.data.withDropped
import com.gyanendrokh.alauncher.model.AppEntity

/**
 * The dock: the app drawer button, with half of the [apps] on each side. While an app is dragged on
 * top of it, it looks like it would after dropping the app.
 */
@Composable
fun BottomBar(
    apps: List<AppEntity>,
    actions: AppActions,
    onAppDrawerClick: () -> Unit,
    drag: AppDragState,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shownApps by remember(apps, drag, density, isRtl) {
        derivedStateOf {
            val dragged = drag.app
            val position = drag.positionInDock(density, isRtl)

            if (dragged == null || position == null) {
                apps
            } else {
                apps.withDropped(dragged, position, AppRepository.DOCK_SIZE)
            }
        }
    }
    val buttonPosition = appsBeforeDrawerButton(shownApps.size)

    DisposableEffect(drag) {
        onDispose { drag.dockBounds = null }
    }

    Row(
        modifier = modifier.onGloballyPositioned { drag.dockBounds = it.boundsInRoot() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        shownApps.take(buttonPosition).forEach { DockItem(it, actions, drag) }

        IconButton(
            modifier = Modifier
                .size(dimensionResource(R.dimen.app_icon_size))
                .border(width = 1.dp, color = LocalContentColor.current, shape = CircleShape),
            onClick = onAppDrawerClick
        ) {
            Icon(
                modifier = Modifier.size(36.dp),
                imageVector = Icons.AutoMirrored.Outlined.List,
                contentDescription = stringResource(R.string.open_app_drawer)
            )
        }

        shownApps.drop(buttonPosition).forEach { DockItem(it, actions, drag) }
    }
}

@Composable
private fun DockItem(app: AppEntity, actions: AppActions, drag: AppDragState) = key(app.key) {
    val icon = remember { IconPosition() }
    val interactionSource = remember { MutableInteractionSource() }
    var showMenu by remember { mutableStateOf(false) }

    val count = notificationCount(app)
    val description = if (count > 0) {
        "${app.label}, " + pluralStringResource(R.plurals.notifications, count, count)
    } else {
        app.label
    }

    // The app itself is below the finger while it is dragged.
    Box(modifier = Modifier.alpha(if (drag.app?.key == app.key) 0.4f else 1f)) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = { actions.open(app, icon.bounds) },
                    onLongClickLabel = stringResource(R.string.app_menu),
                    onLongClick = {
                        showMenu = true
                        actions.prepareDrag(app) { showMenu = false }
                    }
                )
                .semantics { contentDescription = description }
                .padding(2.dp)
        ) {
            // The ripple is hardly visible on top of an icon.
            AppIcon(app, modifier = Modifier.shrinkOnPress(interactionSource).trackPosition(icon))
            AppMenu(app, actions, expanded = showMenu, onDismiss = { showMenu = false })
        }

        // Would be cut off inside of the circle. The description of the app includes it.
        AppBadge(app, modifier = Modifier.align(Alignment.TopEnd).clearAndSetSemantics {})
    }
}
