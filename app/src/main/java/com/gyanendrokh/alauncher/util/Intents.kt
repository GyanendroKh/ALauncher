package com.gyanendrokh.alauncher.util

import android.app.SearchManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.UserHandle
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.CalendarEvent
import com.gyanendrokh.alauncher.model.Contact

fun Context.tryStartActivity(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}

fun Context.openAppStore(): Boolean = tryStartActivity(
    packageManager.getLaunchIntentForPackage("com.android.vending")
        ?: mainIntent(Intent.CATEGORY_APP_MARKET)
)

/** Opens [app] in the store it was installed from. Null when there is no such store. */
fun Context.storePageIntent(app: AppEntity): Intent? {
    val store = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packageManager.getInstallSourceInfo(app.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstallerPackageName(app.packageName)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } ?: return null

    return Intent(Intent.ACTION_VIEW, "market://details?id=${app.packageName}".toUri())
        .setPackage(store)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .takeIf { it.resolveActivity(packageManager) != null }
}

/** Opens the phone app, where the user can still decide not to call. */
fun Context.dial(contact: Contact): Boolean =
    tryStartActivity(newTaskIntent(Intent.ACTION_DIAL, Uri.fromParts("tel", contact.number, null)))

fun Context.text(contact: Contact): Boolean = tryStartActivity(
    newTaskIntent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", contact.number, null))
)

fun Context.openContact(contact: Contact): Boolean = tryStartActivity(
    newTaskIntent(
        Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
    )
)

/** Uses the search app, or else the browser. */
fun Context.searchWeb(query: String): Boolean =
    tryStartActivity(
        Intent(Intent.ACTION_WEB_SEARCH)
            .putExtra(SearchManager.QUERY, query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    ) || tryStartActivity(
        newTaskIntent(
            Intent.ACTION_VIEW,
            "https://www.google.com/search".toUri().buildUpon()
                .appendQueryParameter("q", query)
                .build()
        )
    )

fun Context.openCalendar(): Boolean = tryStartActivity(mainIntent(Intent.CATEGORY_APP_CALENDAR))

/** Apps for the weather have a category since Android 13. Searches the web without one. */
fun Context.openWeather(): Boolean {
    val isOpen = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            tryStartActivity(mainIntent(Intent.CATEGORY_APP_WEATHER))

    return isOpen || searchWeb(getString(R.string.weather_query))
}

fun Context.openEvent(event: CalendarEvent): Boolean = tryStartActivity(
    newTaskIntent(
        Intent.ACTION_VIEW, ContentUris.withAppendedId(Events.CONTENT_URI, event.id)
    )
        // An event that repeats would otherwise open at its first date.
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
)

/** There is no category for clocks. Opens the app that shows the alarms, the system's if possible. */
fun Context.openClock(): Boolean {
    val intent = packageManager
        .queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
        .map { it.activityInfo.applicationInfo }
        .sortedByDescending { it.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
        .firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it.packageName) }

    return intent != null && tryStartActivity(intent)
}

private fun newTaskIntent(action: String, uri: Uri) =
    Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun mainIntent(category: String) =
    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Lets the user pick one of the apps that can change the wallpaper, if there are several. */
fun Context.changeWallpaper(): Boolean = tryStartActivity(Intent(Intent.ACTION_SET_WALLPAPER))

/** Where the user can grant permissions that this app can't ask for anymore. */
fun Context.openOwnAppInfo(): Boolean = tryStartActivity(
    Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)
    )
)

/** Where the user can let [listener] see the notifications. */
fun Context.openNotificationAccess(listener: ComponentName): Boolean {
    val isOpen = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && tryStartActivity(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString()
        )
    )

    return isOpen || tryStartActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

/** Asks the user to confirm. */
fun Context.uninstall(app: AppEntity): Boolean {
    val user: UserHandle? =
        getSystemService<UserManager>()?.getUserForSerialNumber(app.userSerial)

    return tryStartActivity(
        Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
            .putExtra(Intent.EXTRA_USER, user)
    )
}

fun Context.isDefaultLauncher(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        homeRoleManager?.let { return it.isRoleHeld(RoleManager.ROLE_HOME) }
    }

    // Only reliable before Android 11, which hides other launchers from this app.
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val info = packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)

    return info?.activityInfo?.packageName == packageName
}

/** Lets the user choose the default launcher. Must be started for a result. */
fun Context.defaultLauncherIntent(): Intent {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        homeRoleManager?.let { return it.createRequestRoleIntent(RoleManager.ROLE_HOME) }
    }

    return Intent(Settings.ACTION_HOME_SETTINGS)
}

/** Null when the device doesn't support choosing the launcher through a role. */
private val Context.homeRoleManager: RoleManager?
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        getSystemService<RoleManager>()?.takeIf { it.isRoleAvailable(RoleManager.ROLE_HOME) }
    } else {
        null
    }
