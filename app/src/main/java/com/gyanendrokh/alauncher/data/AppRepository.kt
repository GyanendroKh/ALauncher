package com.gyanendrokh.alauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.provider.Telephony
import android.telecom.TelecomManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.getSystemService
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.AppShortcut
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** The installed apps. Lives as long as the process, and follows installs, updates and removals. */
class AppRepository(private val context: Context, scope: CoroutineScope) {

    private val launcherApps = context.getSystemService<LauncherApps>()!!
    private val userManager = context.getSystemService<UserManager>()!!

    private val iconVersions = ConcurrentHashMap<String, Int>()
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    /** [sortedByLabel]. Null until the first query has finished. */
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

    /**
     * Returns false when the app can't be opened, for example because it was just uninstalled.
     *
     * @param options the ones of an ActivityOptions, for the animation
     */
    fun launch(app: AppEntity, options: Bundle?): Boolean = start(app) { component, user ->
        launcherApps.startMainActivity(component, user, null, options)
    }

    fun openAppInfo(app: AppEntity): Boolean = start(app) { component, user ->
        launcherApps.startAppDetailsActivity(component, user, null, null)
    }

    /** Must be called on a background thread. */
    fun loadActivityInfo(app: AppEntity): LauncherActivityInfo? {
        val user = userManager.getUserForSerialNumber(app.userSerial) ?: return null
        return launcherApps.resolveActivity(Intent().setComponent(app.component), user)
    }

    /**
     * The shortcuts that [app] declares, those that never change first. Empty unless this is the
     * default launcher, others are not allowed to see them.
     */
    suspend fun loadShortcuts(app: AppEntity): List<AppShortcut> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return@withContext emptyList()
        val user = userManager.getUserForSerialNumber(app.userSerial)
            ?: return@withContext emptyList()

        try {
            if (!launcherApps.hasShortcutHostPermission()) return@withContext emptyList()

            val query = LauncherApps.ShortcutQuery()
                .setActivity(app.component)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                )
            val iconSize = context.resources.getDimensionPixelSize(R.dimen.shortcut_icon_size)

            launcherApps.getShortcuts(query, user).orEmpty()
                .filter { it.isEnabled }
                .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
                .take(MAX_SHORTCUTS)
                .map { shortcut ->
                    AppShortcut(
                        id = shortcut.id,
                        label = shortcut.label,
                        icon = launcherApps.getShortcutBadgedIconDrawable(shortcut, 0)
                            ?.toBitmap(iconSize, iconSize)
                            ?.asImageBitmap()
                    )
                }
        } catch (e: RuntimeException) {
            // SecurityException or IllegalStateException, for example while the profile is locked.
            Log.w(TAG, "Unable to query the shortcuts of ${app.key}", e)
            emptyList()
        }
    }

    fun openShortcut(app: AppEntity, shortcut: AppShortcut): Boolean = start(app) { _, user ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            launcherApps.startShortcut(app.packageName, shortcut.id, null, null, user)
        }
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

    private fun queryApps(): List<AppEntity> {
        val keywords = AppKeywords(context.packageManager)

        return profiles
            .flatMap { user ->
                val userSerial = userManager.getSerialNumberForUser(user)

                launcherApps.getActivityList(null, user).map { info ->
                    val packageName = info.componentName.packageName
                    val flags = info.applicationInfo.flags

                    AppEntity(
                        label = info.label.toString(),
                        packageName = packageName,
                        activityName = info.componentName.className,
                        userSerial = userSerial,
                        isSystemApp = flags and ApplicationInfo.FLAG_SYSTEM != 0,
                        iconVersion = iconVersions[packageName] ?: 0,
                        keywords = keywords.of(info.applicationInfo)
                    )
                }
            }
            .filter { it.packageName != context.packageName }
            // Some packages have several launcher activities that look the same to the user.
            .distinctBy { Triple(it.packageName, it.label, it.userSerial) }
            .sortedByLabel()
    }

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

    // The short label can be ambiguous on its own, such as "Start" for a stopwatch.
    private val ShortcutInfo.label: String
        @RequiresApi(Build.VERSION_CODES.N_MR1)
        get() = longLabel?.takeIf { it.isNotBlank() && it.length <= MAX_LABEL_LENGTH }?.toString()
            ?: shortLabel?.toString().orEmpty()

    private val AppEntity.component get() = ComponentName(packageName, activityName)

    companion object {
        const val DOCK_SIZE = 4
        private const val MAX_SHORTCUTS = 4
        private const val MAX_LABEL_LENGTH = 25
        private const val TAG = "AppRepository"
    }
}
