package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity

@Composable
fun AppItem(app: AppEntity, actions: AppActions, modifier: Modifier = Modifier) {
    val icon = remember { IconPosition() }
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .combinedClickable(
                onClick = { actions.open(app, icon.bounds) },
                onLongClickLabel = stringResource(R.string.app_menu),
                onLongClick = {
                    showMenu = true
                    actions.prepareDrag(app) { showMenu = false }
                }
            )
            .fillMaxWidth()
            .padding(vertical = 10.dp, horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = app.label,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box {
            AppIcon(app, modifier = Modifier.trackPosition(icon))
            AppBadge(app, modifier = Modifier.align(Alignment.TopEnd))
            AppMenu(app, actions, expanded = showMenu, onDismiss = { showMenu = false })
        }
    }
}
