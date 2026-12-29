package com.gyanendrokh.alauncher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.theme.LauncherTheme
import com.gyanendrokh.alauncher.ui.component.AppActions
import com.gyanendrokh.alauncher.ui.page.HomePage
import com.gyanendrokh.alauncher.viewmodel.HomeState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomePageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()
    private val scribbles = mutableListOf<List<List<Offset>>>()

    private fun app(label: String) = AppEntity(label, packageName = label, activityName = label)

    private fun setContent(apps: List<AppEntity>, dock: List<AppEntity> = emptyList()) {
        composeRule.setContent {
            LauncherTheme {
                HomePage(
                    state = HomeState(isLoading = false, apps = apps),
                    dock = dock,
                    actions = AppActions(open = { opened += it.label }),
                    onScribble = { scribbles += it },
                    onClearQuery = {},
                    onAppDrawerClick = {}
                )
            }
        }
    }

    /** Used to crash with anything but zero, or two and more apps. */
    @Test
    fun dockWorksWithAnyNumberOfApps() {
        setContent(apps = listOf(app("Maps")), dock = listOf(app("Phone")))

        composeRule.onNodeWithText("Maps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("All apps").assertIsDisplayed()
    }

    @Test
    fun tapOpensAnApp() {
        setContent(apps = listOf(app("Maps"), app("Camera")))

        composeRule.onNodeWithText("Camera").performClick()

        composeRule.runOnIdle { assertEquals(listOf("Camera"), opened) }
    }

    @Test
    fun longPressShowsTheMenu() {
        setContent(apps = listOf(app("Maps")))

        composeRule.onNodeWithText("Maps").performTouchInput { longClick() }

        composeRule.onNodeWithText("App info").assertIsDisplayed()
        composeRule.onNodeWithText("Uninstall").assertIsDisplayed()
    }

    @Test
    fun strokesDrawnInARowAreOneLetter() {
        setContent(apps = listOf(app("Maps")))

        // Starts on top of an app, which must not be opened by it.
        val item = composeRule.onNodeWithText("Maps")
        item.performTouchInput {
            down(topLeft)
            moveBy(Offset(60f, 60f))
            moveBy(Offset(60f, 60f))
            up()
            down(topLeft + Offset(120f, 0f))
            moveBy(Offset(-60f, 60f))
            moveBy(Offset(-60f, 60f))
            up()
        }
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.runOnIdle {
            assertEquals(1, scribbles.size)
            assertEquals(2, scribbles.single().size)
            assertEquals(emptyList<String>(), opened)
        }
    }
}
