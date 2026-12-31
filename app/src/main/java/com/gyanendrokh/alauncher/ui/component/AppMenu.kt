package com.gyanendrokh.alauncher.ui.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.AppExtras
import com.gyanendrokh.alauncher.model.AppShortcut

/** Everything that can be done with an app on the home screen, in the dock and in the drawer. */
class AppActions(
    /** The app grows out of its icon, at these bounds in the root. Null when it is not shown. */
    val open: (AppEntity, iconBounds: Rect?) -> Unit = { _, _ -> },
    val loadExtras: suspend (AppEntity) -> AppExtras = { AppExtras() },
    val openShortcut: (AppEntity, AppShortcut) -> Unit = { _, _ -> },
    val openStorePage: (AppEntity) -> Unit = {},
    val openInfo: (AppEntity) -> Unit = {},
    val hide: (AppEntity) -> Unit = {},
    val uninstall: (AppEntity) -> Unit = {},
    val setInDock: (AppEntity, Boolean) -> Unit = { _, _ -> },
    val isInDock: (AppEntity) -> Boolean = { false },
    val isDockFull: () -> Boolean = { false },
    /** Call on a long press, see [AppDragState.prepare]. */
    val prepareDrag: (AppEntity, onStart: () -> Unit) -> Unit = { _, _ -> }
)

private class MenuItem(
    val label: String,
    @param:DrawableRes val icon: Int? = null,
    /** Used instead of [icon] when the app brings its own one. */
    val image: ImageBitmap? = null,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun AppMenu(
    app: AppEntity,
    actions: AppActions,
    expanded: Boolean,
    onDismiss: () -> Unit
) {
    var extras by remember(app) { mutableStateOf(AppExtras()) }
    var isLoaded by remember(app, expanded) { mutableStateOf(false) }

    LaunchedEffect(app, expanded) {
        if (expanded) {
            extras = actions.loadExtras(app)
            isLoaded = true
        }
    }

    // Loading takes a moment. The menu would jump if it was shown before that.
    DropdownMenuPopup(
        expanded = expanded && isLoaded,
        onDismissRequest = onDismiss,
        modifier = Modifier.verticalScroll(rememberScrollState())
    ) {
        val groups = menuGroups(app, actions, extras)

        Column(
            // The icons behind the menu would shine through the gaps between the groups.
            modifier = Modifier
                .widthIn(min = 200.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MenuDefaults.standaloneGroupShape
                ),
            verticalArrangement = Arrangement.spacedBy(MenuDefaults.GroupSpacing)
        ) {
            groups.forEachIndexed { groupIndex, items ->
                DropdownMenuGroup(
                    shapes = MenuDefaults.groupShape(groupIndex, groups.size),
                    // Stands out from the dimmed wallpaper more than the default does.
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    items.forEachIndexed { index, item ->
                        MenuRow(item, index, items.size, onDismiss)
                    }
                }
            }
        }
    }
}

/** The shortcuts of the app itself, what the launcher does with it, and managing it. */
@Composable
private fun menuGroups(
    app: AppEntity,
    actions: AppActions,
    extras: AppExtras
): List<List<MenuItem>> {
    @Composable
    fun item(
        @StringRes label: Int,
        @DrawableRes icon: Int,
        isDestructive: Boolean = false,
        onClick: () -> Unit
    ) = MenuItem(stringResource(label), icon, isDestructive = isDestructive, onClick = onClick)

    val shortcuts = extras.shortcuts.map { shortcut ->
        MenuItem(shortcut.label, image = shortcut.icon) { actions.openShortcut(app, shortcut) }
    }

    val dockItem = when {
        actions.isInDock(app) -> item(R.string.remove_from_dock, R.drawable.ic_dock_remove) {
            actions.setInDock(app, false)
        }

        !actions.isDockFull() -> item(R.string.add_to_dock, R.drawable.ic_dock_add) {
            actions.setInDock(app, true)
        }

        else -> null
    }
    val launcher = listOfNotNull(
        dockItem,
        item(R.string.hide_app, R.drawable.ic_hide) { actions.hide(app) }
    )

    val management = listOfNotNull(
        item(R.string.app_info, R.drawable.ic_info) { actions.openInfo(app) },
        if (extras.hasStorePage) {
            item(R.string.store_page, R.drawable.ic_store_page) { actions.openStorePage(app) }
        } else {
            null
        },
        if (!app.isSystemApp) {
            item(R.string.uninstall, R.drawable.ic_uninstall, isDestructive = true) {
                actions.uninstall(app)
            }
        } else {
            null
        }
    )

    return listOf(shortcuts, launcher, management).filter { it.isNotEmpty() }
}

@Composable
private fun MenuRow(item: MenuItem, index: Int, count: Int, onDismiss: () -> Unit) {
    val colors = if (item.isDestructive) {
        val color = MaterialTheme.colorScheme.error
        MenuDefaults.itemColors(textColor = color, leadingIconColor = color)
    } else {
        MenuDefaults.itemColors()
    }

    DropdownMenuItem(
        onClick = {
            onDismiss()
            item.onClick()
        },
        text = {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        shape = MenuDefaults.itemShape(index, count).shape,
        leadingIcon = {
            // The icons of apps have a background, and need more space than the others.
            val size = dimensionResource(R.dimen.shortcut_icon_size)

            Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
                if (item.image != null) {
                    Image(bitmap = item.image, contentDescription = null)
                } else if (item.icon != null) {
                    Icon(
                        painter = painterResource(item.icon),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        colors = colors,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    )
}
