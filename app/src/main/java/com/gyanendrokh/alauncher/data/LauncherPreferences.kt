package com.gyanendrokh.alauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the launcher remembers between restarts. */
class LauncherPreferences(context: Context) {

    private val apps = context.getSharedPreferences("APPS", Context.MODE_PRIVATE)
    private val launches = context.getSharedPreferences("USAGE", Context.MODE_PRIVATE)

    private val _hiddenPackages = MutableStateFlow(
        apps.getString(HIDDEN_APPS, null).toEntries().toSet()
    )
    val hiddenPackages: StateFlow<Set<String>> = _hiddenPackages.asStateFlow()

    /** Keys of the apps in the dock, or null while the user hasn't changed the default dock. */
    private val _dock = MutableStateFlow(apps.getString(DOCK_APPS, null)?.toEntries())
    val dock: StateFlow<List<String>?> = _dock.asStateFlow()

    private val _scribbleLearned = MutableStateFlow(apps.getBoolean(SCRIBBLE_LEARNED, false))
    val scribbleLearned: StateFlow<Boolean> = _scribbleLearned.asStateFlow()

    var usage: Map<String, AppUsage> = launches.all
        .mapNotNull { (key, value) -> (value as? String)?.let(AppUsage::parse)?.let { key to it } }
        .toMap()
        private set

    fun setHidden(packageName: String, hidden: Boolean) {
        _hiddenPackages.value =
            if (hidden) _hiddenPackages.value + packageName else _hiddenPackages.value - packageName

        apps.edit { putString(HIDDEN_APPS, _hiddenPackages.value.joinToString(SEPARATOR)) }
    }

    fun setDock(keys: List<String>) {
        _dock.value = keys
        apps.edit { putString(DOCK_APPS, keys.joinToString(SEPARATOR)) }
    }

    fun setScribbleLearned() {
        if (_scribbleLearned.value) return

        _scribbleLearned.value = true
        apps.edit { putBoolean(SCRIBBLE_LEARNED, true) }
    }

    fun recordLaunch(key: String, now: Long = System.currentTimeMillis()) {
        val updated = usage[key]?.launchedAt(now) ?: AppUsage(score = 1.0, updatedAt = now)

        usage = usage + (key to updated)
        launches.edit { putString(key, updated.serialize()) }
    }

    private fun String?.toEntries(): List<String> =
        orEmpty().split(SEPARATOR).filter { it.isNotEmpty() }

    private companion object {
        const val HIDDEN_APPS = "HIDDEN_APPS"
        const val DOCK_APPS = "DOCK_APPS"
        const val SCRIBBLE_LEARNED = "SCRIBBLE_LEARNED"
        const val SEPARATOR = ";"
    }
}
