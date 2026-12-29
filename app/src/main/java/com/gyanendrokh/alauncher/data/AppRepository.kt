package com.gyanendrokh.alauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.provider.Telephony
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.gyanendrokh.alauncher.model.AppEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** The installed apps. Lives as long as the process, and follows installs, updates and removals. */
class AppRepository(private val context: Context, scope: CoroutineScope) {

    private val launcherApps = context.getSystemService<LauncherApps>()!!
    private val userManager = context.getSystemService<UserManager>()!!

    private val iconVersions = ConcurrentHashMap<String, Int>()
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    /** Sorted by label. Null until the first query has finished. */
    private val _apps = MutableStateFlow<List<AppEntity>?>(null)
    val apps: StateFlow<List<AppEntity>?> = _apps.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)

        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)

        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)

        override fun onPackagesAvailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean
        ) = changed(*packageNames)

        override fun onPackagesUnavailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean
        ) = changed(*packageNames)
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))

        scope.launch(Dispatchers.IO) {
            for (request in refreshRequests) {
                try {
                    _apps.value = queryApps()
                } catch (e: RuntimeException) {
                    // The system can fail this call, for example while a profile is being removed.
                    Log.w(TAG, "Unable to query the installed apps", e)
                }
            }
        }

        refresh()
    }

    fun refresh() {
        refreshRequests.trySend(Unit)
    }

    /** Returns false when the app can't be opened, for example because it was just uninstalled. */
    fun launch(app: AppEntity): Boolean = start(app) { component, user ->
        launcherApps.startMainActivity(component, user, null, null)
    }

    fun openAppInfo(app: AppEntity): Boolean = start(app) { component, user ->
        launcherApps.startAppDetailsActivity(component, user, null, null)
    }

    /** Must be called on a background thread. */
    fun loadActivityInfo(app: AppEntity): LauncherActivityInfo? {
        val user = userManager.getUserForSerialNumber(app.userSerial) ?: return null
        return launcherApps.resolveActivity(Intent().setComponent(app.component), user)
    }

    /** The dock of a new installation: phone, browser and a few common apps. */
    fun defaultDock(apps: List<AppEntity>): List<AppEntity> {
        val dialer = context.getSystemService<TelecomManager>()?.defaultDialerPackage
        val browser = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_VIEW, "https://example.com".toUri()),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName

        return listOf(
            listOf(dialer, "com.google.android.dialer"),
            listOf(browser, "com.android.chrome"),
            listOf("com.whatsapp"),
            listOf("com.google.android.youtube"),
            listOf(Telephony.Sms.getDefaultSmsPackage(context))
        ).mapNotNull { alternatives ->
            alternatives.firstNotNullOfOrNull { name -> apps.find { it.packageName == name } }
        }.distinct().take(DOCK_SIZE)
    }

    private val profiles: List<UserHandle>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            launcherApps.profiles
        } else {
            userManager.userProfiles
        }

    private fun queryApps(): List<AppEntity> = profiles
        .flatMap { user ->
            val userSerial = userManager.getSerialNumberForUser(user)

            launcherApps.getActivityList(null, user).map { info ->
                val packageName = info.componentName.packageName

                AppEntity(
                    label = info.label.toString(),
                    packageName = packageName,
                    activityName = info.componentName.className,
                    userSerial = userSerial,
                    isSystemApp = info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    iconVersion = iconVersions[packageName] ?: 0
                )
            }
        }
        .filter { it.packageName != context.packageName }
        // Some packages have several launcher activities that look the same to the user.
        .distinctBy { Triple(it.packageName, it.label, it.userSerial) }
        .sortedBy { it.label.lowercase() }

    private fun changed(vararg packageNames: String) {
        packageNames.forEach { iconVersions[it] = (iconVersions[it] ?: 0) + 1 }
        refresh()
    }

    private fun start(app: AppEntity, block: (ComponentName, UserHandle) -> Unit): Boolean {
        val user = userManager.getUserForSerialNumber(app.userSerial) ?: return false

        return try {
            block(app.component, user)
            true
        } catch (e: RuntimeException) {
            // ActivityNotFoundException or SecurityException, depending on why it isn't available.
            Log.w(TAG, "Unable to open ${app.key}", e)
            false
        }
    }

    private val AppEntity.component get() = ComponentName(packageName, activityName)

    companion object {
        const val DOCK_SIZE = 4
        private const val TAG = "AppRepository"
    }
}
