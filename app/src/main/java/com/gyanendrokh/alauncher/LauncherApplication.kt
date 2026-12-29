package com.gyanendrokh.alauncher

import android.app.Application
import android.util.Log
import java.io.File
import java.util.Date

class LauncherApplication : Application() {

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
