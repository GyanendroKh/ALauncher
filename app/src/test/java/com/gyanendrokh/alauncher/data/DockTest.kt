package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class DockTest {

    private fun dock(labels: String) =
        labels.map { AppEntity("$it", packageName = "$it", activityName = "") }

    /** One letter per app. */
    private fun drop(app: Char, on: String, position: Float) =
        dock(on).withDropped(dock("$app").single(), position, maxSize = 4)
            .joinToString("") { it.label }

    @Test
    fun `a new app is inserted where it is dropped`() {
        // The cells are A, B, the button and C.
        assertEquals("xAB", drop('x', on = "AB", position = 0.1f))
        assertEquals("AxB", drop('x', on = "AB", position = 0.3f))
        assertEquals("ABx", drop('x', on = "AB", position = 0.9f))
        assertEquals("x", drop('x', on = "", position = 0.9f))
    }

    @Test
    fun `a new app replaces another one when the dock is full`() {
        assertEquals("xBCD", drop('x', on = "ABCD", position = 0f))
        assertEquals("AxCD", drop('x', on = "ABCD", position = 0.3f))
        assertEquals("ABxD", drop('x', on = "ABCD", position = 0.7f))
        assertEquals("ABCx", drop('x', on = "ABCD", position = 1f))
    }

    @Test
    fun `an app of the dock moves`() {
        assertEquals("BCAD", drop('A', on = "ABCD", position = 0.7f))
        assertEquals("DABC", drop('D', on = "ABCD", position = 0.1f))
        assertEquals("ABCD", drop('B', on = "ABCD", position = 0.3f))
        assertEquals("A", drop('A', on = "A", position = 0.9f))
    }

    @Test
    fun `each half of the button belongs to the app next to it`() {
        assertEquals("AxCD", drop('x', on = "ABCD", position = 0.45f))
        assertEquals("ABxD", drop('x', on = "ABCD", position = 0.55f))
    }
}
