package com.gyanendrokh.alauncher.util

import android.app.SearchManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.UserHandle
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.Settings
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.gyanendrokh.alauncher.model.AppEntity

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

/** Uses the search app, or else the browser. */
fun Context.searchWeb(query: String): Boolean =
    tryStartActivity(
        Intent(Intent.ACTION_WEB_SEARCH)
            .putExtra(SearchManager.QUERY, query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    ) || tryStartActivity(
        Intent(
            Intent.ACTION_VIEW,
            "https://www.google.com/search".toUri().buildUpon()
                .appendQueryParameter("q", query)
                .build()
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

fun Context.openCalendar(): Boolean = tryStartActivity(mainIntent(Intent.CATEGORY_APP_CALENDAR))

/** There is no category for clocks. Opens the app that shows the alarms, the system's if possible. */
fun Context.openClock(): Boolean {
    val intent = packageManager
        .queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
        .map { it.activityInfo.applicationInfo }
        .sortedByDescending { it.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
        .firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it.packageName) }

    return intent != null && tryStartActivity(intent)
}

private fun mainIntent(category: String) =
    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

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
