package com.gyanendrokh.alauncher.ui.screen

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.data.AppRepository
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.AppExtras
import com.gyanendrokh.alauncher.model.Contact
import com.gyanendrokh.alauncher.ui.component.AppActions
import com.gyanendrokh.alauncher.ui.component.AppDragState
import com.gyanendrokh.alauncher.ui.component.ContactActions
import com.gyanendrokh.alauncher.ui.page.AppsPage
import com.gyanendrokh.alauncher.ui.page.HomePage
import com.gyanendrokh.alauncher.util.dial
import com.gyanendrokh.alauncher.util.openAppStore
import com.gyanendrokh.alauncher.util.openCalendar
import com.gyanendrokh.alauncher.util.openClock
import com.gyanendrokh.alauncher.util.openContact
import com.gyanendrokh.alauncher.util.openEvent
import com.gyanendrokh.alauncher.util.openWeather
import com.gyanendrokh.alauncher.util.searchWeb
import com.gyanendrokh.alauncher.util.storePageIntent
import com.gyanendrokh.alauncher.util.text
import com.gyanendrokh.alauncher.util.tryStartActivity
import com.gyanendrokh.alauncher.util.uninstall
import com.gyanendrokh.alauncher.viewmodel.AppsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val WEATHER_CHECK_MILLIS = 10 * 60 * 1000L

@Composable
fun MainScreen(
    viewModel: AppsViewModel,
    pagerState: PagerState,
    drag: AppDragState,
    onOpenApp: (AppEntity, iconBounds: Rect?) -> Unit,
    onSettingsClick: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    val home by viewModel.homeState.collectAsStateWithLifecycle()
    val drawer by viewModel.drawerState.collectAsStateWithLifecycle()
    val dock by viewModel.dock.collectAsStateWithLifecycle()
    val events by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Also while the launcher stays open, such as on a device that is charging.
            while (true) {
                viewModel.refreshWeather()
                delay(WEATHER_CHECK_MILLIS)
            }
        }
    }

    val actions = remember(context, resources, viewModel, pagerState, drag, onOpenApp, dock) {
        AppActions(
            open = onOpenApp,
            loadExtras = { app ->
                AppExtras(
                    shortcuts = viewModel.loadShortcuts(app),
                    hasStorePage = withContext(Dispatchers.IO) {
                        context.storePageIntent(app) != null
                    }
                )
            },
            openShortcut = { app, shortcut ->
                if (!viewModel.openShortcut(app, shortcut)) {
                    context.toast(resources.getString(R.string.unable_to_open, shortcut.label))
                }
            },
            openStorePage = { app -> context.storePageIntent(app)?.let(context::tryStartActivity) },
            openInfo = { viewModel.openAppInfo(it) },
            hide = { viewModel.setHidden(it, hidden = true) },
            uninstall = { context.uninstall(it) },
            setInDock = viewModel::setInDock,
            isInDock = { app -> dock.any { it.key == app.key } },
            isDockFull = { dock.size >= AppRepository.DOCK_SIZE },
            prepareDrag = { app, onStart ->
                drag.prepare(app) {
                    onStart()
                    // This is where the dock is.
                    scope.launch { pagerState.animateScrollToPage(0) }
                }
            }
        )
    }

    val contactActions = remember(context, resources, viewModel) {
        fun contact(contact: Contact, isUse: Boolean, start: Context.(Contact) -> Boolean) {
            if (!context.start(contact)) {
                context.toast(resources.getString(R.string.unable_to_open, contact.name))
            } else if (isUse) {
                viewModel.onContactUsed(contact)
            }
        }

        ContactActions(
            call = { contact(it, isUse = true, Context::dial) },
            text = { contact(it, isUse = true, Context::text) },
            open = { contact(it, isUse = false, Context::openContact) }
        )
    }

    // The handler that is enabled last wins, so these are sorted by increasing priority.
    BackHandler(enabled = pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }
    BackHandler(enabled = pagerState.currentPage == 0 && home.query.isNotEmpty()) {
        viewModel.removeLastLetter()
    }

    // Without the overscroll effect, which stretches the page when a letter is started outside of
    // the area for drawing.
    HorizontalPager(state = pagerState, overscrollEffect = null) { page ->
        if (page == 0) {
            HomePage(
                state = home,
                events = events,
                weather = weather,
                dock = dock,
                actions = actions,
                contactActions = contactActions,
                onScribble = viewModel::onScribble,
                onClearQuery = viewModel::clearHomeQuery,
                onWebSearch = { query ->
                    if (!context.searchWeb(query)) {
                        context.toast(resources.getString(R.string.no_web_search))
                    }
                },
                onAppDrawerClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                onTimeClick = { if (!context.openClock()) context.toast(resources.getString(R.string.no_clock)) },
                onDateClick = { if (!context.openCalendar()) context.toast(resources.getString(R.string.no_calendar)) },
                onWeatherClick = { if (!context.openWeather()) context.toast(resources.getString(R.string.no_weather)) },
                onEventClick = { if (!context.openEvent(it)) context.toast(resources.getString(R.string.no_calendar)) },
                drag = drag
            )
        } else {
            AppsPage(
                state = drawer,
                isActive = pagerState.settledPage == page,
                actions = actions,
                onStoreClick = {
                    if (!context.openAppStore()) context.toast(resources.getString(R.string.no_app_store))
                },
                onSettingsClick = onSettingsClick
            )
        }
    }
}

private fun Context.toast(text: String) =
    Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
