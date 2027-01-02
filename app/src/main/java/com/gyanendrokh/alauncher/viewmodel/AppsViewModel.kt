package com.gyanendrokh.alauncher.viewmodel

import android.app.Application
import android.os.Bundle
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gyanendrokh.alauncher.LauncherApplication
import com.gyanendrokh.alauncher.NotificationListener
import com.gyanendrokh.alauncher.data.AppRepository
import com.gyanendrokh.alauncher.data.AppUsage
import com.gyanendrokh.alauncher.data.MatchQuality
import com.gyanendrokh.alauncher.data.ProfilePackage
import com.gyanendrokh.alauncher.data.bestMatches
import com.gyanendrokh.alauncher.data.search
import com.gyanendrokh.alauncher.data.sortedByUsage
import com.gyanendrokh.alauncher.data.timeOfWeek
import com.gyanendrokh.alauncher.data.withDropped
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.AppShortcut
import com.gyanendrokh.alauncher.model.CalendarEvent
import com.gyanendrokh.alauncher.model.Contact
import com.gyanendrokh.alauncher.model.Weather
import com.gyanendrokh.alauncher.recognition.HorizontalLine
import com.gyanendrokh.alauncher.recognition.LetterRecognizer
import com.gyanendrokh.alauncher.recognition.chooseLetter
import com.gyanendrokh.alauncher.recognition.recognizeHorizontalLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeState(
    val isLoading: Boolean = true,
    /** The letters drawn so far. */
    val query: String = "",
    /** The apps matching [query], or the ones outside of the dock that are used around this time. */
    val apps: List<AppEntity> = emptyList(),
    /** The contacts matching [query], if the user wants to find them. */
    val contacts: List<Contact> = emptyList(),
    val showHint: Boolean = false
)

data class DrawerState(
    val isLoading: Boolean = true,
    val apps: List<AppEntity> = emptyList()
)

/** Every installed app, by whether the user has hidden it. */
data class HiddenAppsState(
    val hidden: List<AppEntity> = emptyList(),
    val visible: List<AppEntity> = emptyList()
)

private data class UsageSnapshot(val byKey: Map<String, AppUsage>, val now: Long)

class AppsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as LauncherApplication).appRepository
    private val preferences = (application as LauncherApplication).preferences
    private val contacts = (application as LauncherApplication).contacts
    private val events = (application as LauncherApplication).events
    private val weatherRepository = (application as LauncherApplication).weather
    private val recognizer = LetterRecognizer(application)

    // Only updated when the launcher is left or shown again. The apps would otherwise change places
    // right when one of them is tapped.
    private val usage = MutableStateFlow(currentUsage())
    private val homeQuery = MutableStateFlow("")

    private val _resetEvents =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Asks the UI to go back to the home screen. */
    val resetEvents: SharedFlow<Unit> = _resetEvents.asSharedFlow()

    // Always up to date, so that the settings don't show for a moment that no app is hidden.
    val hiddenAppsState: StateFlow<HiddenAppsState> = combine(
        repository.apps.filterNotNull(), preferences.hiddenPackages
    ) { apps, hiddenPackages ->
        val (hidden, visible) = apps.partition { it.packageName in hiddenPackages }
        HiddenAppsState(hidden, visible)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HiddenAppsState())

    private val visibleApps: StateFlow<List<AppEntity>?> =
        combine(repository.apps, preferences.hiddenPackages) { apps, hidden ->
            apps?.filter { it.packageName !in hidden }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val dock: StateFlow<List<AppEntity>> = combine(
        repository.apps.filterNotNull(), preferences.dock
    ) { apps, keys -> dockApps(apps, keys) }.state(emptyList())

    private val appsByUsage: Flow<List<AppEntity>?> =
        combine(visibleApps, usage) { apps, usage -> apps?.sortedByUsage(usage) { it.key } }

    private val contactsByUsage: Flow<List<Contact>> =
        combine(contacts.items, usage) { contacts, usage -> contacts.sortedByUsage(usage) { it.key } }

    val homeState: StateFlow<HomeState> = combine(
        appsByUsage, contactsByUsage, dock, homeQuery, preferences.scribbleLearned
    ) { apps, contacts, dock, query, scribbleLearned ->
        if (apps == null) return@combine HomeState()

        HomeState(
            isLoading = false,
            query = query,
            apps = if (query.isEmpty()) apps - dock.toSet() else apps.scribbleSearch(query),
            contacts = contacts.search(query),
            showHint = !scribbleLearned
        )
    }.flowOn(Dispatchers.Default).state(HomeState())

    /** The events of the next days, if the user wants to see them. */
    val calendarEvents: StateFlow<List<CalendarEvent>> = events.items

    /** Null while it is not known, or the user doesn't want to see it. */
    val weather: StateFlow<Weather?> = weatherRepository.weather

    /** Empty unless the user wants to see badges. */
    val notificationCounts: StateFlow<Map<ProfilePackage, Int>> =
        (application as LauncherApplication).notificationCounts.counts

    val searchContacts: StateFlow<Boolean> = preferences.searchContacts
    val showEvents: StateFlow<Boolean> = preferences.showEvents
    val showWeather: StateFlow<Boolean> = preferences.showWeather
    val showBadges: StateFlow<Boolean> = preferences.showBadges

    val drawerState: StateFlow<DrawerState> = visibleApps.map { apps ->
        if (apps == null) DrawerState() else DrawerState(isLoading = false, apps = apps)
    }.state(DrawerState())

    init {
        viewModelScope.launch { recognizer.prepare() }
    }

    /** Call when the launcher is left, or when the home button is pressed while it is open. */
    fun reset() {
        usage.value = currentUsage()
        homeQuery.value = ""
        _resetEvents.tryEmit(Unit)
    }

    /** Call when the launcher is shown. */
    fun refresh() {
        // Other apps may be used at this time than when the launcher was left.
        usage.value = currentUsage()
        repository.refresh()
        contacts.refreshIfMissing()
        // What is upcoming changes even when the calendar doesn't.
        events.refresh()
    }

    /** Call every now and then while the weather is visible. */
    fun refreshWeather() = weatherRepository.refresh()

    /**
     * Adds the drawn letter or digit to the query. A horizontal line removes the last one or adds a
     * space, depending on its direction.
     */
    fun onScribble(strokes: List<List<Offset>>) {
        when (recognizeHorizontalLine(strokes)) {
            HorizontalLine.Left -> removeLastLetter()
            HorizontalLine.Right -> addSpace()
            null -> addLetter(strokes)
        }
    }

    private fun addLetter(strokes: List<List<Offset>>) {
        viewModelScope.launch {
            val probabilities = recognizer.recognize(strokes) ?: return@launch
            val apps = visibleApps.value ?: return@launch
            val contacts = contacts.items.value
            val query = homeQuery.value

            val letter = withContext(Dispatchers.Default) {
                chooseLetter(probabilities, query) {
                    apps.scribbleSearch(it).isNotEmpty() || contacts.search(it).isNotEmpty()
                }
            } ?: return@launch

            // Fails when the letters were deleted in the meantime.
            if (homeQuery.compareAndSet(query, query + letter)) preferences.setScribbleLearned()
        }
    }

    private fun addSpace() {
        homeQuery.update { if (it.isEmpty() || it.endsWith(' ')) it else "$it " }
    }

    fun removeLastLetter() {
        homeQuery.update { it.dropLast(1) }
    }

    fun clearHomeQuery() {
        homeQuery.value = ""
    }

    /** Returns false when the app can't be opened. */
    fun launchApp(app: AppEntity, options: Bundle?): Boolean {
        val launched = repository.launch(app, options)
        if (launched) preferences.recordLaunch(app.key)
        return launched
    }

    /** Call when a contact was called or texted. */
    fun onContactUsed(contact: Contact) = preferences.recordLaunch(contact.key)

    fun setSearchContacts(enabled: Boolean) = preferences.setSearchContacts(enabled)

    fun setShowEvents(enabled: Boolean) = preferences.setShowEvents(enabled)

    fun setShowWeather(enabled: Boolean) = preferences.setShowWeather(enabled)

    fun setShowBadges(enabled: Boolean) {
        preferences.setShowBadges(enabled)
        if (enabled) NotificationListener.start(getApplication())
    }

    suspend fun loadShortcuts(app: AppEntity): List<AppShortcut> = repository.loadShortcuts(app)

    /** Returns false when the shortcut can't be opened. */
    fun openShortcut(app: AppEntity, shortcut: AppShortcut): Boolean {
        val opened = repository.openShortcut(app, shortcut)
        if (opened) preferences.recordLaunch(app.key)
        return opened
    }

    fun openAppInfo(app: AppEntity): Boolean = repository.openAppInfo(app)

    fun setHidden(app: AppEntity, hidden: Boolean) = preferences.setHidden(app.packageName, hidden)

    fun setInDock(app: AppEntity, inDock: Boolean) {
        val apps = repository.apps.value ?: return
        val keys = dockApps(apps, preferences.dock.value).map { it.key }

        preferences.setDock(
            if (inDock) (keys + app.key).distinct().take(AppRepository.DOCK_SIZE) else keys - app.key
        )
    }

    /** Adds, moves or replaces an app. See [withDropped] for the [position]. */
    fun dropOnDock(app: AppEntity, position: Float) {
        val dock = dockApps(repository.apps.value ?: return, preferences.dock.value)

        preferences.setDock(dock.withDropped(app, position, AppRepository.DOCK_SIZE).map { it.key })
    }

    override fun onCleared() {
        recognizer.close()
    }

    private fun currentUsage() = UsageSnapshot(preferences.usage, System.currentTimeMillis())

    private fun dockApps(apps: List<AppEntity>, keys: List<String>?): List<AppEntity> =
        keys?.mapNotNull { key -> apps.find { it.key == key } } ?: repository.defaultDock(apps)

    // A drawn letter is an initial. Matching it anywhere in a label would find almost every app.
    private fun List<AppEntity>.scribbleSearch(query: String) = search(query, MatchQuality.Keyword)

    private fun List<Contact>.search(query: String) =
        bestMatches(MatchQuality.Initials) { it.searchable.match(query) }

    private fun <T> List<T>.sortedByUsage(usage: UsageSnapshot, key: (T) -> String) =
        sortedByUsage(usage.byKey, usage.now, timeOfWeek(usage.now), key)

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
