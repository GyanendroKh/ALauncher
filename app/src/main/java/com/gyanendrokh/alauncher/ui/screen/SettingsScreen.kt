package com.gyanendrokh.alauncher.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gyanendrokh.alauncher.NotificationListener
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.ui.component.ScreenTitle
import com.gyanendrokh.alauncher.util.changeWallpaper
import com.gyanendrokh.alauncher.util.defaultLauncherIntent
import com.gyanendrokh.alauncher.util.isDefaultLauncher
import com.gyanendrokh.alauncher.util.openNotificationAccess
import com.gyanendrokh.alauncher.util.openOwnAppInfo
import com.gyanendrokh.alauncher.viewmodel.AppsViewModel

@Composable
fun SettingsScreen(viewModel: AppsViewModel, onHiddenAppsClick: () -> Unit) {
    val context = LocalContext.current

    val hiddenApps by viewModel.hiddenAppsState.collectAsStateWithLifecycle()
    val searchContacts by viewModel.searchContacts.collectAsStateWithLifecycle()
    val showEvents by viewModel.showEvents.collectAsStateWithLifecycle()
    val showWeather by viewModel.showWeather.collectAsStateWithLifecycle()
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
            ScreenTitle(stringResource(R.string.settings))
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
            PermissionSwitch(
                title = stringResource(R.string.show_weather),
                summary = stringResource(R.string.show_weather_summary),
                permission = Manifest.permission.ACCESS_COARSE_LOCATION,
                isEnabled = showWeather,
                onEnabledChange = viewModel::setShowWeather,
                explanation = stringResource(R.string.weather_explanation)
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

        item(contentType = "action") {
            val count = hiddenApps.hidden.size

            TitleAndSummary(
                modifier = Modifier.clickable(onClick = onHiddenAppsClick),
                title = stringResource(R.string.hidden_apps),
                summary = if (count == 0) {
                    stringResource(R.string.hide_apps_summary)
                } else {
                    pluralStringResource(R.plurals.hidden_apps_count, count, count)
                }
            )
        }
    }
}

/**
 * Asks for [permission] when it is turned on, after a dialog with the [explanation] if there is one.
 * Without the permission, it is always off.
 */
@Composable
private fun PermissionSwitch(
    title: String,
    summary: String,
    permission: String,
    isEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    explanation: String? = null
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

    fun turnOn() {
        if (isGranted) {
            onEnabledChange(true)
        } else {
            couldExplain = canExplain()
            request.launch(permission)
        }
    }

    var isExplaining by rememberSaveable { mutableStateOf(false) }
    if (isExplaining && explanation != null) {
        AlertDialog(
            onDismissRequest = { isExplaining = false },
            title = { Text(title) },
            text = { Text(explanation) },
            confirmButton = {
                TextButton(
                    onClick = {
                        isExplaining = false
                        turnOn()
                    }
                ) { Text(stringResource(R.string.continue_to_permission)) }
            },
            dismissButton = {
                TextButton(onClick = { isExplaining = false }) {
                    Text(stringResource(R.string.not_now))
                }
            }
        )
    }

    SwitchItem(
        title = title,
        summary = summary,
        isOn = isEnabled && isGranted,
        onChange = { isOn ->
            when {
                !isOn -> onEnabledChange(false)
                explanation != null -> isExplaining = true
                else -> turnOn()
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
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalContentColor.current.copy(alpha = 0.7f)
        )
    }
}
