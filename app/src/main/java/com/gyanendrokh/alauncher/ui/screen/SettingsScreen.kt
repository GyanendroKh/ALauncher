package com.gyanendrokh.alauncher.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gyanendrokh.alauncher.NotificationListener
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.ui.component.AppIcon
import com.gyanendrokh.alauncher.util.changeWallpaper
import com.gyanendrokh.alauncher.util.defaultLauncherIntent
import com.gyanendrokh.alauncher.util.isDefaultLauncher
import com.gyanendrokh.alauncher.util.openNotificationAccess
import com.gyanendrokh.alauncher.util.openOwnAppInfo
import com.gyanendrokh.alauncher.viewmodel.AppsViewModel

@Composable
fun SettingsScreen(viewModel: AppsViewModel, onOpenApp: (AppEntity) -> Unit) {
    val context = LocalContext.current

    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val hiddenPackages by viewModel.hiddenPackages.collectAsStateWithLifecycle()

    val searchContacts by viewModel.searchContacts.collectAsStateWithLifecycle()
    val showEvents by viewModel.showEvents.collectAsStateWithLifecycle()
    val showBadges by viewModel.showBadges.collectAsStateWithLifecycle()

    var isDefaultLauncher by remember { mutableStateOf(context.isDefaultLauncher()) }
    var canReadNotifications by remember { mutableStateOf(NotificationListener.isAllowed(context)) }
    LifecycleResumeEffect(context) {
        isDefaultLauncher = context.isDefaultLauncher()
        canReadNotifications = NotificationListener.isAllowed(context)
        onPauseOrDispose {}
    }
    // The system only shows the role request when it is started for a result.
    val defaultLauncherRequest = rememberLauncherForActivityResult(StartActivityForResult()) {}

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues()
    ) {
        item(contentType = "title") {
            Text(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .semantics { heading() },
                text = stringResource(R.string.settings),
                style = MaterialTheme.typography.headlineLarge
            )
        }

        if (!isDefaultLauncher) {
            item(contentType = "action") {
                TitleAndSummary(
                    modifier = Modifier.clickable {
                        defaultLauncherRequest.launch(context.defaultLauncherIntent())
                    },
                    title = stringResource(R.string.set_default_launcher),
                    summary = stringResource(R.string.set_default_launcher_summary)
                )
            }
        }

        item(contentType = "action") {
            TitleAndSummary(
                modifier = Modifier.clickable {
                    if (!context.changeWallpaper()) {
                        Toast.makeText(context, R.string.no_wallpapers, Toast.LENGTH_SHORT).show()
                    }
                },
                title = stringResource(R.string.change_wallpaper),
                summary = stringResource(R.string.change_wallpaper_summary)
            )
        }

        item(contentType = "switch") {
            PermissionSwitch(
                title = stringResource(R.string.search_contacts),
                summary = stringResource(R.string.search_contacts_summary),
                permission = Manifest.permission.READ_CONTACTS,
                isEnabled = searchContacts,
                onEnabledChange = viewModel::setSearchContacts
            )
        }

        item(contentType = "switch") {
            PermissionSwitch(
                title = stringResource(R.string.show_events),
                summary = stringResource(R.string.show_events_summary),
                permission = Manifest.permission.READ_CALENDAR,
                isEnabled = showEvents,
                onEnabledChange = viewModel::setShowEvents
            )
        }

        item(contentType = "switch") {
            SwitchItem(
                title = stringResource(R.string.show_badges),
                summary = stringResource(R.string.show_badges_summary),
                isOn = showBadges && canReadNotifications,
                onChange = { turnOn ->
                    // Without the access, they show up when the user grants it.
                    viewModel.setShowBadges(turnOn)
                    if (turnOn && !canReadNotifications) {
                        context.openNotificationAccess(NotificationListener.component(context))
                    }
                }
            )
        }

        item(contentType = "section") {
            TitleAndSummary(
                modifier = Modifier.semantics { heading() },
                title = stringResource(R.string.hidden_apps),
                summary = stringResource(R.string.hidden_apps_summary)
            )
        }

        items(items = apps, key = { it.key }, contentType = { "app" }) { app ->
            HiddenAppItem(
                app = app,
                isHidden = app.packageName in hiddenPackages,
                onHiddenChange = { viewModel.setHidden(app, it) },
                onOpen = { onOpenApp(app) }
            )
        }
    }
}

/** Asks for [permission] when it is turned on. Without the permission, it is always off. */
@Composable
private fun PermissionSwitch(
    title: String,
    summary: String,
    permission: String,
    isEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = LocalActivity.current

    fun isGranted() = ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED

    fun canExplain() =
        activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)

    var isGranted by remember { mutableStateOf(isGranted()) }
    LifecycleResumeEffect(context) {
        isGranted = isGranted()
        onPauseOrDispose {}
    }

    var couldExplain by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        isGranted = granted

        if (granted) {
            onEnabledChange(true)
        } else if (!couldExplain && !canExplain()) {
            // The system doesn't ask again. Turns on when the user allows it in the settings.
            onEnabledChange(true)
            Toast.makeText(context, R.string.permission_needed, Toast.LENGTH_LONG).show()
            context.openOwnAppInfo()
        }
    }

    SwitchItem(
        title = title,
        summary = summary,
        isOn = isEnabled && isGranted,
        onChange = { turnOn ->
            if (turnOn && !isGranted) {
                couldExplain = canExplain()
                request.launch(permission)
            } else {
                onEnabledChange(turnOn)
            }
        }
    )
}

@Composable
private fun SwitchItem(
    title: String,
    summary: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
            .fillMaxWidth()
            .padding(end = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TitleAndSummary(title = title, summary = summary, modifier = Modifier.weight(1f))

        // The whole row is the click target.
        Switch(checked = isOn, onCheckedChange = null)
    }
}

@Composable
private fun TitleAndSummary(title: String, summary: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalContentColor.current.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun HiddenAppItem(
    app: AppEntity,
    isHidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .combinedClickable(
                role = Role.Checkbox,
                onClick = { onHiddenChange(!isHidden) },
                onLongClick = onOpen
            )
            .semantics { toggleableState = ToggleableState(isHidden) }
            .fillMaxWidth()
            .padding(vertical = 15.dp, horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app, size = 45.dp)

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
