package com.gyanendrokh.alauncher.ui

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.data.ProfilePackage
import com.gyanendrokh.alauncher.model.AppEntity
import com.gyanendrokh.alauncher.model.AppExtras
import com.gyanendrokh.alauncher.model.AppShortcut
import com.gyanendrokh.alauncher.model.CalendarEvent
import com.gyanendrokh.alauncher.model.Contact
import com.gyanendrokh.alauncher.model.Weather
import com.gyanendrokh.alauncher.model.WeatherCondition
import com.gyanendrokh.alauncher.theme.LauncherTheme
import com.gyanendrokh.alauncher.ui.component.AppActions
import com.gyanendrokh.alauncher.ui.component.AppDragHost
import com.gyanendrokh.alauncher.ui.component.AppDragState
import com.gyanendrokh.alauncher.ui.component.ContactActions
import com.gyanendrokh.alauncher.ui.component.LocalNotificationCounts
import com.gyanendrokh.alauncher.ui.page.HomePage
import com.gyanendrokh.alauncher.viewmodel.HomeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomePageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()
    private val iconBounds = mutableListOf<Rect?>()
    private val scribbles = mutableListOf<List<List<Offset>>>()

    private fun app(label: String) = AppEntity(label, packageName = label, activityName = label)

    private fun setContent(
        apps: List<AppEntity>,
        dock: List<AppEntity> = emptyList(),
        query: String = "",
        contacts: List<Contact> = emptyList(),
        events: List<CalendarEvent> = emptyList(),
        weather: Weather? = null
    ) {
        composeRule.setContent { Home(apps, dock, query, contacts, events, weather) }
    }

    @Composable
    private fun Home(
        apps: List<AppEntity>,
        dock: List<AppEntity> = emptyList(),
        query: String = "",
        contacts: List<Contact> = emptyList(),
        events: List<CalendarEvent> = emptyList(),
        weather: Weather? = null,
        drag: AppDragState = remember { AppDragState() }
    ) {
        LauncherTheme {
            HomePage(
                state = HomeState(
                    isLoading = false,
                    query = query,
                    apps = apps,
                    contacts = contacts
                ),
                events = events,
                weather = weather,
                dock = dock,
                actions = AppActions(
                    open = { app, bounds ->
                        opened += app.label
                        iconBounds += bounds
                    },
                    loadExtras = {
                        AppExtras(shortcuts = listOf(AppShortcut("tab", "New tab", icon = null)))
                    },
                    openShortcut = { app, shortcut -> opened += "${app.label}: ${shortcut.label}" },
                    prepareDrag = drag::prepare
                ),
                contactActions = ContactActions(
                    call = { opened += "call ${it.name}" },
                    text = { opened += "text ${it.name}" },
                    open = { opened += "contact ${it.name}" }
                ),
                onScribble = { scribbles += it },
                onClearQuery = {},
                onWebSearch = { opened += "web: $it" },
                onAppDrawerClick = {},
                onTimeClick = { opened += "clock" },
                onDateClick = { opened += "calendar" },
                onWeatherClick = { opened += "weather" },
                onEventClick = { opened += it.title },
                drag = drag
            )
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
    fun appsGrowOutOfTheirIcons() {
        setContent(apps = listOf(app("Maps")), dock = listOf(app("Phone")))
        val row = composeRule.onNodeWithText("Maps").fetchSemanticsNode().boundsInRoot
        val dockItem = composeRule.onNodeWithContentDescription("Phone").fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithText("Maps").performClick()
        composeRule.onNodeWithContentDescription("Phone").performClick()

        composeRule.runOnIdle {
            val (inRow, inDock) = iconBounds.map { it!! }

            assertEquals(row.center.y, inRow.center.y, 1f)
            assertTrue(inRow.left > row.center.x)
            assertEquals(dockItem.center.x, inDock.center.x, 1f)
            assertEquals(dockItem.center.y, inDock.center.y, 1f)
        }
    }

    @Test
    fun dockIconsShrinkWhilePressed() {
        setContent(apps = emptyList(), dock = listOf(app("Phone")))
        val item = composeRule.onNodeWithContentDescription("Phone")

        item.performClick()
        composeRule.waitForIdle()
        item.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(300)
        item.performTouchInput { up() }
        composeRule.waitForIdle()
        item.performClick()

        composeRule.runOnIdle {
            val (before, pressed, after) = iconBounds.map { it!!.width }

            assertTrue("$pressed < $before", pressed < before * 0.9f)
            assertEquals(before, after, 1f)
        }
    }

    @Test
    fun searchesTheWebWhenNoAppIsFound() {
        setContent(apps = emptyList(), query = "RAIN")

        composeRule.onNodeWithText("Search the web for \"RAIN\"").performClick()

        composeRule.runOnIdle { assertEquals(listOf("web: RAIN"), opened) }
    }

    @Test
    fun contactsCanBeCalledTextedAndOpened() {
        val contact = Contact(id = 1, lookupKey = "ada", name = "Ada", number = "555 0100")
        setContent(apps = emptyList(), query = "A", contacts = listOf(contact))

        composeRule.onNodeWithText("Ada").performClick()
        composeRule.onNodeWithContentDescription("Text Ada").performClick()
        composeRule.onNodeWithText("Ada").performTouchInput { longClick() }

        composeRule.runOnIdle {
            assertEquals(listOf("call Ada", "text Ada", "contact Ada"), opened)
        }
    }

    @Test
    fun timeAndDateOpenTheirApps() {
        setContent(apps = listOf(app("Maps")))

        for (label in listOf("Open clock", "Open calendar")) {
            composeRule.onNode(
                SemanticsMatcher(label) {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == label
                }
            ).performClick()
        }

        composeRule.runOnIdle { assertEquals(listOf("clock", "calendar"), opened) }
    }

    @Test
    fun nextEventCanBeOpened() {
        val now = System.currentTimeMillis()
        val event = CalendarEvent(id = 1, title = "Standup", begin = now + 60_000, end = now + 120_000)
        setContent(apps = emptyList(), events = listOf(event))

        composeRule.onNodeWithText("Standup", substring = true).performClick()

        composeRule.runOnIdle { assertEquals(listOf("Standup"), opened) }
    }

    @Test
    fun weatherIsShownNextToTheDateAndCanBeOpened() {
        setContent(
            apps = emptyList(),
            weather = Weather(WeatherCondition.Rain, celsius = 0.0, isDay = true)
        )

        composeRule.onNodeWithText("Rain", substring = true).performClick()

        composeRule.runOnIdle { assertEquals(listOf("weather"), opened) }
    }

    @Test
    fun longPressShowsTheMenu() {
        setContent(apps = listOf(app("Maps")))

        composeRule.onNodeWithText("Maps").performTouchInput { longClick() }

        composeRule.onNodeWithText("App info").assertIsDisplayed()
        composeRule.onNodeWithText("Uninstall").assertIsDisplayed()
    }

    @Test
    fun badgesShowTheNumberOfNotifications() {
        composeRule.setContent {
            val counts = mapOf(ProfilePackage("Phone", 0) to 1, ProfilePackage("Mail", 0) to 120)

            CompositionLocalProvider(LocalNotificationCounts provides counts) {
                Home(apps = listOf(app("Mail"), app("Maps")), dock = listOf(app("Phone")))
            }
        }

        composeRule.onNodeWithContentDescription("Phone, 1 notification").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("120 notifications", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription(
            "notification", substring = true, useUnmergedTree = true
        ).assertCountEquals(2)
    }

    @Test
    fun appsCanBeDraggedToTheDock() {
        val drops = mutableListOf<Pair<String, Float>>()
        composeRule.setContent {
            val drag = remember { AppDragState() }
            AppDragHost(state = drag, onDrop = { app, position -> drops += app.label to position }) {
                Home(apps = listOf(app("Maps")), dock = listOf(app("Phone")), drag = drag)
            }
        }

        val button = composeRule.onNodeWithContentDescription("All apps").fetchSemanticsNode()
        val item = composeRule.onNodeWithText("Maps")
        val distance = button.boundsInRoot.center - item.fetchSemanticsNode().boundsInRoot.center

        fun drag(by: Offset) = item.performTouchInput {
            down(center)
            advanceEventTime(1_000)
            repeat(10) { moveBy(by / 10f) }
            up()
        }

        drag(by = distance / 2f)
        composeRule.runOnIdle { assertEquals(emptyList<Any>(), drops) }

        drag(by = distance)
        composeRule.runOnIdle {
            // The button is after the only app, in the second half.
            assertEquals(listOf("Maps"), drops.map { it.first })
            assertEquals(0.75f, drops.single().second, 0.1f)
            assertEquals(emptyList<Any>(), scribbles)
            assertEquals(emptyList<String>(), opened)
        }
        composeRule.onNodeWithText("App info").assertDoesNotExist()
    }

    @Test
    fun menuOpensShortcutsOfTheApp() {
        setContent(apps = listOf(app("Browser")))

        composeRule.onNodeWithText("Browser").performTouchInput { longClick() }
        composeRule.onNodeWithText("Store page").assertDoesNotExist()
        composeRule.onNodeWithText("New tab").performClick()

        composeRule.runOnIdle { assertEquals(listOf("Browser: New tab"), opened) }
        composeRule.onNodeWithText("App info").assertDoesNotExist()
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

    /** The dot of an "i" used to open the app below it. */
    @Test
    fun dotIsPartOfTheLetter() {
        setContent(apps = listOf(app("Maps"), app("Camera")))

        val item = composeRule.onNodeWithText("Camera")
        item.performTouchInput {
            down(topLeft + Offset(60f, 60f))
            moveBy(Offset(0f, 60f))
            moveBy(Offset(0f, 60f))
            up()
        }
        composeRule.mainClock.advanceTimeBy(300)
        item.performTouchInput { click(topLeft + Offset(60f, 10f)) }
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.runOnIdle {
            assertEquals(emptyList<String>(), opened)
            assertEquals(listOf(2), scribbles.map { it.size })
        }
    }

    @Test
    fun lateDotOpensNothing() {
        setContent(apps = listOf(app("Maps")))

        val item = composeRule.onNodeWithText("Maps")
        composeRule.mainClock.autoAdvance = false
        item.performTouchInput {
            down(topLeft)
            moveBy(Offset(0f, 60f))
            moveBy(Offset(0f, 60f))
            up()
        }
        composeRule.mainClock.advanceTimeBy(800)
        assertEquals(1, scribbles.size)

        item.performTouchInput { click() }
        composeRule.mainClock.advanceTimeBy(2_000)
        assertEquals(emptyList<String>(), opened)
        assertEquals(1, scribbles.size)

        // Taps work again after that.
        item.performTouchInput { click() }
        composeRule.mainClock.advanceTimeBy(500)
        assertEquals(listOf("Maps"), opened)
    }

    /** The pager used to take over the stroke, which stretched the page. */
    @Test
    fun pagerIgnoresAStrokeWithARest() = assertPagerIgnores {
        down(center)
        repeat(3) { moveBy(Offset(-30f, 0f)) }
        repeat(4) { moveBy(Offset.Zero) }
        repeat(3) { moveBy(Offset(30f, 0f)) }
        up()
    }

    @Test
    fun pagerIgnoresAStrokeWithASecondFinger() = assertPagerIgnores {
        down(center)
        repeat(3) { moveBy(Offset(-30f, 0f)) }
        down(1, center)
        repeat(4) { moveBy(1, Offset(30f, 0f)) }
        up(0)
        repeat(4) { moveBy(1, Offset(30f, 0f)) }
        up(1)
    }

    @Test
    fun swipeFromTheEdgeOpensTheAppDrawer() {
        assertEquals(1, pageAfterSwipe(distanceToEdge = 20.dp, y = 0.5f))
    }

    @Test
    fun swipeFromTheEdgeWorksNextToTheClock() {
        assertEquals(1, pageAfterSwipe(distanceToEdge = 20.dp, y = 0.1f))
    }

    @Test
    fun swipeAwayFromTheEdgeIsALetter() {
        assertEquals(0, pageAfterSwipe(distanceToEdge = 60.dp, y = 0.5f))
        assertEquals(1, scribbles.size)
    }

    @Test
    fun swipeAwayFromTheEdgeDoesNothingOnTheClock() {
        assertEquals(0, pageAfterSwipe(distanceToEdge = 60.dp, y = 0.1f))
        assertEquals(emptyList<String>(), opened)
    }

    /** Swipes towards the start at [y], which is a fraction of the height. */
    private fun pageAfterSwipe(distanceToEdge: Dp, y: Float): Int {
        val pagerState = PagerState { 2 }
        composeRule.setContent {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.testTag("pager"),
                overscrollEffect = null
            ) { page ->
                if (page == 0) Home(apps = listOf(app("Maps")))
            }
        }

        composeRule.onNodeWithTag("pager").performTouchInput {
            val start = Offset(width - distanceToEdge.toPx(), height * y)
            swipe(start, start.copy(x = width * 0.1f), durationMillis = 200)
        }
        composeRule.mainClock.advanceTimeBy(1_000)

        return composeRule.runOnIdle { pagerState.currentPage }
    }

    private fun assertPagerIgnores(stroke: TouchInjectionScope.() -> Unit) {
        val pagerState = PagerState { 2 }
        var drags = 0

        composeRule.setContent {
            LaunchedEffect(Unit) {
                pagerState.interactionSource.interactions.collect {
                    if (it is DragInteraction.Start) drags++
                }
            }
            // The stretch would never let the test become idle.
            HorizontalPager(state = pagerState, overscrollEffect = null) { page ->
                if (page == 0) Home(apps = listOf(app("Maps")))
            }
        }

        composeRule.onNodeWithText("Maps").performTouchInput(stroke)
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.runOnIdle {
            assertEquals(0, drags)
            assertEquals(listOf(1), scribbles.map { it.size })
        }
    }
}
