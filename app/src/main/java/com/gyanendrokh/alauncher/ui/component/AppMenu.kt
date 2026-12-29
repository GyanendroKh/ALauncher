package com.gyanendrokh.alauncher.ui.component

import androidx.annotation.StringRes
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity

/** Everything that can be done with an app on the home screen, in the dock and in the drawer. */
class AppActions(
    val open: (AppEntity) -> Unit = {},
    val openInfo: (AppEntity) -> Unit = {},
    val hide: (AppEntity) -> Unit = {},
    val uninstall: (AppEntity) -> Unit = {},
    val setInDock: (AppEntity, Boolean) -> Unit = { _, _ -> },
    val isInDock: (AppEntity) -> Boolean = { false },
    val isDockFull: () -> Boolean = { false }
)

@Composable
fun AppMenu(
    app: AppEntity,
    actions: AppActions,
    expanded: Boolean,
    onDismiss: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        @Composable
        fun Item(@StringRes label: Int, onClick: () -> Unit) {
            DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    onDismiss()
                    onClick()
                }
            )
        }

        Item(R.string.app_info) { actions.openInfo(app) }

        if (actions.isInDock(app)) {
            Item(R.string.remove_from_dock) { actions.setInDock(app, false) }
        } else if (!actions.isDockFull()) {
            Item(R.string.add_to_dock) { actions.setInDock(app, true) }
        }

        Item(R.string.hide_app) { actions.hide(app) }

        if (!app.isSystemApp) {
            Item(R.string.uninstall) { actions.uninstall(app) }
        }
    }
}
