package com.gyanendrokh.alauncher.viewmodel

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gyanendrokh.alauncher.LauncherApplication
import com.gyanendrokh.alauncher.data.AppRepository
import com.gyanendrokh.alauncher.data.AppUsage
import com.gyanendrokh.alauncher.data.MatchQuality
import com.gyanendrokh.alauncher.data.search
import com.gyanendrokh.alauncher.data.sortedByUsage
import com.gyanendrokh.alauncher.data.timeOfWeek
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.AppShortcut
import com.gyanendrokh.alauncher.recognition.HorizontalLine
import com.gyanendrokh.alauncher.recognition.LetterRecognizer
import com.gyanendrokh.alauncher.recognition.chooseLetter
import com.gyanendrokh.alauncher.recognition.recognizeHorizontalLine
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeState(
    val isLoading: Boolean = true,
    /** The letters drawn so far. */
    val query: String = "",
    /** The apps matching [query], or the ones outside of the dock that are used around this time. */
    val apps: List<AppEntity> = emptyList(),
    val showHint: Boolean = false
)

data class DrawerState(
    val isLoading: Boolean = true,
    val query: String = "",
    val apps: List<AppEntity> = emptyList()
)

private data class UsageSnapshot(val apps: Map<String, AppUsage>, val now: Long)

class AppsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as LauncherApplication).appRepository
    private val preferences = (application as LauncherApplication).preferences
    private val recognizer = LetterRecognizer(application)

    // Only updated when the launcher is left or shown again. The apps would otherwise change places
    // right when one of them is tapped.
    private val usage = MutableStateFlow(currentUsage())
    private val homeQuery = MutableStateFlow("")

    private val _drawerQuery = MutableStateFlow("")
    val drawerQuery: StateFlow<String> = _drawerQuery.asStateFlow()

    private val _resetEvents =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Asks the UI to go back to the home screen. */
    val resetEvents: SharedFlow<Unit> = _resetEvents.asSharedFlow()

    /** Every installed app, including the hidden ones. */
    val apps: StateFlow<List<AppEntity>> = repository.apps.filterNotNull().state(emptyList())

    val hiddenPackages: StateFlow<Set<String>> = preferences.hiddenPackages

    private val visibleApps: StateFlow<List<AppEntity>?> =
        combine(repository.apps, preferences.hiddenPackages) { apps, hidden ->
            apps?.filter { it.packageName !in hidden }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val dock: StateFlow<List<AppEntity>> = combine(
        repository.apps.filterNotNull(), preferences.dock
    ) { apps, keys -> dockApps(apps, keys) }.state(emptyList())

    val homeState: StateFlow<HomeState> = combine(
        visibleApps, dock, usage, homeQuery, preferences.scribbleLearned
    ) { apps, dock, usage, query, scribbleLearned ->
        if (apps == null) return@combine HomeState()

        val byUsage = apps.sortedByUsage(usage.apps, usage.now, timeOfWeek(usage.now))
        HomeState(
            isLoading = false,
            query = query,
            apps = if (query.isEmpty()) byUsage - dock.toSet() else byUsage.scribbleSearch(query),
            showHint = !scribbleLearned
        )
    }.state(HomeState())

    val drawerState: StateFlow<DrawerState> = combine(visibleApps, drawerQuery) { apps, query ->
        if (apps == null) return@combine DrawerState()

        DrawerState(
            isLoading = false,
            query = query,
            apps = if (query.isBlank()) apps else apps.search(query)
        )
    }.state(DrawerState())

    init {
        viewModelScope.launch { recognizer.prepare() }
    }

    /** Call when the launcher is left, or when the home button is pressed while it is open. */
    fun reset() {
        usage.value = currentUsage()
        homeQuery.value = ""
        _drawerQuery.value = ""
        _resetEvents.tryEmit(Unit)
    }

    /** Call when the launcher is shown. */
    fun refresh() {
        // Other apps may be used at this time than when the launcher was left.
        usage.value = currentUsage()
        repository.refresh()
    }

    /**
     * Adds the drawn letter to the query. A horizontal line removes the last one or adds a space,
     * depending on its direction.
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
            val query = homeQuery.value

            val letter = chooseLetter(probabilities, query) {
                apps.scribbleSearch(it).isNotEmpty()
            } ?: return@launch

            homeQuery.value = query + letter
            preferences.setScribbleLearned()
        }
    }

    private fun addSpace() {
        val query = homeQuery.value
        if (query.isNotEmpty() && !query.endsWith(' ')) homeQuery.value = "$query "
    }

    fun removeLastLetter() {
        homeQuery.value = homeQuery.value.dropLast(1)
    }

    fun clearHomeQuery() {
        homeQuery.value = ""
    }

    fun setDrawerQuery(query: String) {
        _drawerQuery.value = query
    }

    /** Returns false when the app can't be opened. */
    fun launchApp(app: AppEntity): Boolean {
        val launched = repository.launch(app)
        if (launched) preferences.recordLaunch(app.key)
        return launched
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

    override fun onCleared() {
        recognizer.close()
    }

    private fun currentUsage() = UsageSnapshot(preferences.usage, System.currentTimeMillis())

    private fun dockApps(apps: List<AppEntity>, keys: List<String>?): List<AppEntity> =
        keys?.mapNotNull { key -> apps.find { it.key == key } } ?: repository.defaultDock(apps)

    // A drawn letter is an initial. Matching it anywhere in a label would find almost every app.
    private fun List<AppEntity>.scribbleSearch(query: String) = search(query, MatchQuality.Initials)

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
