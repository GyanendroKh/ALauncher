package com.gyanendrokh.alauncher

import android.Manifest
import android.app.Application
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.util.Log
import com.gyanendrokh.alauncher.data.AppRepository
import com.gyanendrokh.alauncher.data.ContentList
import com.gyanendrokh.alauncher.data.IconLoader
import com.gyanendrokh.alauncher.data.LauncherPreferences
import com.gyanendrokh.alauncher.data.NotificationCounts
import com.gyanendrokh.alauncher.data.WeatherRepository
import com.gyanendrokh.alauncher.data.queryContacts
import com.gyanendrokh.alauncher.data.queryEvents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.Date

class LauncherApplication : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val preferences by lazy { LauncherPreferences(this) }
    val appRepository by lazy { AppRepository(this, scope) }
    val iconLoader by lazy { IconLoader(this, appRepository) }

    val notificationCounts = NotificationCounts()
    val contacts by lazy {
        ContentList(
            context = this,
            scope = scope,
            enabled = preferences.searchContacts,
            permission = Manifest.permission.READ_CONTACTS,
            uri = ContactsContract.Contacts.CONTENT_URI,
            query = ::queryContacts
        )
    }
    val events by lazy {
        ContentList(
            context = this,
            scope = scope,
            enabled = preferences.showEvents,
            permission = Manifest.permission.READ_CALENDAR,
            uri = CalendarContract.CONTENT_URI,
            query = ::queryEvents
        )
    }
    val weather by lazy { WeatherRepository(this, scope, preferences.showWeather) }

    override fun onCreate() {
        super.onCreate()

        saveCrashLogs()
    }

    /** Keeps the last crash in `Android/data/com.gyanendrokh.alauncher/files/crash.txt`. */
    private fun saveCrashLogs() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, exception ->
            try {
                File(getExternalFilesDir(null) ?: filesDir, "crash.txt").writeText(
                    "${Date()} on thread ${thread.name}\n\n" +
                            Log.getStackTraceString(exception)
                )
            } catch (e: Exception) {
                Log.e("LauncherApplication", "Unable to save the crash log", e)
            } finally {
                // Without this the process would hang instead of being restarted by the system.
                defaultHandler?.uncaughtException(thread, exception)
            }
        }
    }
}
