package com.gyanendrokh.alauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.theme.LauncherTheme
import com.gyanendrokh.alauncher.ui.screen.HiddenAppsScreen
import com.gyanendrokh.alauncher.viewmodel.HiddenAppsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class HiddenAppsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val apps = List(40) { AppEntity("App $it", "package$it", "activity") }
    private var hidden by mutableStateOf(emptySet<AppEntity>())
    private val opened = mutableListOf<AppEntity>()

    @Before
    fun setContent() {
        composeRule.setContent {
            LauncherTheme {
                HiddenAppsScreen(
                    state = apps.partition { it in hidden }.let { HiddenAppsState(it.first, it.second) },
                    onHiddenChange = { app, isHidden ->
                        hidden = if (isHidden) hidden + app else hidden - app
                    },
                    onOpenApp = { app, _ -> opened += app }
                )
            }
        }
    }

    private fun top(text: String) = composeRule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun tapMovesAnAppBetweenTheSections() {
        composeRule.onNodeWithText("No apps are hidden").assertIsDisplayed()

        composeRule.onNodeWithText("App 1").assertIsOff().performClick()

        composeRule.onNodeWithText("App 1").assertIsOn()
        composeRule.onNodeWithText("No apps are hidden").assertDoesNotExist()
        assertTrue(top("App 1") < top("Other apps"))
        assertTrue(top("App 0") > top("Other apps"))

        composeRule.onNodeWithText("App 1").performClick()

        composeRule.onNodeWithText("App 1").assertIsOff()
        composeRule.onNodeWithText("No apps are hidden").assertIsDisplayed()
        assertTrue(top("App 1") > top("App 0"))
    }

    @Test
    fun listStaysInPlaceWhenTheFirstAppOnTheScreenIsHidden() {
        hidden = setOf(apps[0])
        // Three items and the hidden app come before the title of the other apps.
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(5 + 19)
        val top = top("App 21")

        composeRule.onNodeWithText("App 20").performClick()

        composeRule.onNodeWithText("App 20").assertDoesNotExist()
        assertEquals(top, top("App 21"))
        assertEquals(setOf(apps[0], apps[20]), hidden)
    }

    @Test
    fun holdOpensAnApp() {
        composeRule.onNodeWithText("App 1").performTouchInput { longClick() }

        assertEquals(listOf(apps[1]), opened)
        assertEquals(emptySet<AppEntity>(), hidden)
    }
}
