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

    /** Whether contacts are searched. Only has an effect together with the permission. */
    private val _searchContacts = MutableStateFlow(apps.getBoolean(SEARCH_CONTACTS, false))
    val searchContacts: StateFlow<Boolean> = _searchContacts.asStateFlow()

    /** Whether the next event is shown. Only has an effect together with the permission. */
    private val _showEvents = MutableStateFlow(apps.getBoolean(SHOW_EVENTS, false))
    val showEvents: StateFlow<Boolean> = _showEvents.asStateFlow()

    /** Whether the weather is shown. Only has an effect together with the permission. */
    private val _showWeather = MutableStateFlow(apps.getBoolean(SHOW_WEATHER, false))
    val showWeather: StateFlow<Boolean> = _showWeather.asStateFlow()

    /** Whether icons have badges. Only has an effect together with the access to notifications. */
    private val _showBadges = MutableStateFlow(apps.getBoolean(SHOW_BADGES, false))
    val showBadges: StateFlow<Boolean> = _showBadges.asStateFlow()

    /** By the keys of the apps and contacts. */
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

    fun setSearchContacts(enabled: Boolean) {
        _searchContacts.value = enabled
        apps.edit { putBoolean(SEARCH_CONTACTS, enabled) }
    }

    fun setShowEvents(enabled: Boolean) {
        _showEvents.value = enabled
        apps.edit { putBoolean(SHOW_EVENTS, enabled) }
    }

    fun setShowWeather(enabled: Boolean) {
        _showWeather.value = enabled
        apps.edit { putBoolean(SHOW_WEATHER, enabled) }
    }

    fun setShowBadges(enabled: Boolean) {
        _showBadges.value = enabled
        apps.edit { putBoolean(SHOW_BADGES, enabled) }
    }

    fun recordLaunch(key: String, now: Long = System.currentTimeMillis()) {
        val updated = (usage[key] ?: AppUsage.None).launchedAt(now, timeOfWeek(now))

        usage = usage + (key to updated)
        launches.edit { putString(key, updated.serialize()) }
    }

    private fun String?.toEntries(): List<String> =
        orEmpty().split(SEPARATOR).filter { it.isNotEmpty() }

    private companion object {
        const val HIDDEN_APPS = "HIDDEN_APPS"
        const val DOCK_APPS = "DOCK_APPS"
        const val SCRIBBLE_LEARNED = "SCRIBBLE_LEARNED"
        const val SEARCH_CONTACTS = "SEARCH_CONTACTS"
        const val SHOW_EVENTS = "SHOW_EVENTS"
        const val SHOW_WEATHER = "SHOW_WEATHER"
        const val SHOW_BADGES = "SHOW_BADGES"
        const val SEPARATOR = ";"
    }
}
