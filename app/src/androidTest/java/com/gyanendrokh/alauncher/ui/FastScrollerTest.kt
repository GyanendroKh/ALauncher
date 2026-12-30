package com.gyanendrokh.alauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.gyanendrokh.alauncher.data.AppSection
import com.gyanendrokh.alauncher.theme.LauncherTheme
import com.gyanendrokh.alauncher.ui.component.FastScroller
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class FastScrollerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val selected = mutableListOf<Char>()

    @Before
    fun setContent() {
        composeRule.setContent {
            LauncherTheme {
                // B is in the center.
                Box(modifier = Modifier.height(300.dp).testTag("scroller")) {
                    FastScroller(
                        sections = "ABC".mapIndexed { index, letter -> AppSection(letter, index) },
                        onSelect = { selected += it.letter }
                    )
                }
            }
        }
    }

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        composeRule.onNodeWithTag("scroller").performTouchInput(block)
        composeRule.waitForIdle()
    }

    @Test
    fun tapSelectsALetter() {
        touch { click() }

        assertEquals(listOf('B'), selected)
    }

    @Test
    fun dragSelectsTheLettersOnItsWay() {
        touch {
            down(center)
            repeat(20) { moveBy(Offset(0f, 3.dp.toPx())) }
            // The finger doesn't have to stay on the letters.
            moveBy(Offset(-200f, 0f))
            up()
        }

        assertEquals(listOf('B', 'C'), selected)
    }

    @Test
    fun holdSelectsALetter() {
        touch { down(center) }
        assertEquals(emptyList<Char>(), selected)

        composeRule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf('B'), selected)

        touch { up() }
        assertEquals(listOf('B'), selected)
    }

    /** Going back with a gesture starts at the edge of the screen, where the letters are. */
    @Test
    fun sidewaysSwipeSelectsNothing() {
        touch {
            down(center)
            repeat(10) { moveBy(Offset(-6.dp.toPx(), 1.dp.toPx())) }
            repeat(10) { moveBy(Offset(0f, 6.dp.toPx())) }
            up()
        }

        assertEquals(emptyList<Char>(), selected)
    }

    /** The system cancels the touch when it takes over. */
    @Test
    fun cancelledTouchSelectsNothing() {
        touch {
            down(center)
            moveBy(Offset(-2f, 0f))
            cancel()
        }

        assertEquals(emptyList<Char>(), selected)
    }
}
