package com.gyanendrokh.alauncher.navigation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.ui.component.AppDragHost
import com.gyanendrokh.alauncher.ui.component.AppDragState
import com.gyanendrokh.alauncher.ui.component.LocalNotificationCounts
import com.gyanendrokh.alauncher.ui.screen.HiddenAppsScreen
import com.gyanendrokh.alauncher.ui.screen.MainScreen
import com.gyanendrokh.alauncher.ui.screen.SettingsScreen
import com.gyanendrokh.alauncher.util.launchAnimation
import com.gyanendrokh.alauncher.viewmodel.AppsViewModel

private data object Main : NavKey

private data object Settings : NavKey

private data object HiddenApps : NavKey

private const val HOME_SCRIM = 0.25f
private const val LIST_SCRIM = 0.40f

@Composable
fun Navigation(viewModel: AppsViewModel) {
    val context = LocalContext.current

    // Kept while the screen rotates, but not when the process is killed in the background: the home
    // button has to lead to the home screen, not to where the launcher was left.
    val backStack = retain { mutableStateListOf<NavKey>(Main) }
    val pagerState = retain { PagerState { 2 } }

    // There is nothing behind the launcher that back could lead to. NavDisplay and the screens
    // handle back before this does.
    BackHandler {}

    val focusManager = LocalFocusManager.current
    LaunchedEffect(viewModel, focusManager) {
        viewModel.resetEvents.collect {
            // The pager would scroll back to the search field when the keyboard closes.
            focusManager.clearFocus()
            while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
            pagerState.requestScrollToPage(0)
        }
    }

    val resources = LocalResources.current
    val view = LocalView.current
    val openApp = remember(context, resources, view, viewModel) {
        { app: AppEntity, iconBounds: Rect? ->
            if (!viewModel.launchApp(app, iconBounds?.let(view::launchAnimation))) {
                val message = resources.getString(R.string.unable_to_open, app.label)
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val drag = remember { AppDragState() }
    AppDragHost(
        state = drag,
        onDrop = viewModel::dropOnDock,
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                // Lists of apps need more contrast with the wallpaper than the home screen.
                val drawerFraction = if (backStack.size > 1) {
                    1f
                } else {
                    (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                }
                val alpha = HOME_SCRIM + (LIST_SCRIM - HOME_SCRIM) * drawerFraction

                drawRect(Color.Black.copy(alpha = alpha))
            }
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryProvider = entryProvider {
                entry<Main> {
                    val counts by viewModel.notificationCounts.collectAsStateWithLifecycle()

                    CompositionLocalProvider(LocalNotificationCounts provides counts) {
                        MainScreen(
                            viewModel = viewModel,
                            pagerState = pagerState,
                            drag = drag,
                            onOpenApp = openApp,
                            onSettingsClick = dropUnlessResumed { backStack.add(Settings) }
                        )
                    }
                }

                entry<Settings> {
                    SettingsScreen(
                        viewModel = viewModel,
                        onHiddenAppsClick = dropUnlessResumed { backStack.add(HiddenApps) }
                    )
                }

                entry<HiddenApps> {
                    val state by viewModel.hiddenAppsState.collectAsStateWithLifecycle()

                    HiddenAppsScreen(
                        state = state,
                        onHiddenChange = viewModel::setHidden,
                        onOpenApp = openApp
                    )
                }
            }
        )
    }
}
