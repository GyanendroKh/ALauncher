package com.gyanendrokh.alauncher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRowTest {

    private fun apps(count: Int) = List(count) { AppEntity("App $it", "app$it", "") }

    /** The number of apps and web searches. */
    private fun rows(query: String, apps: Int, count: Int = 7): List<Int> {
        val rows = homeRows(query, apps(apps), count)

        return listOf(rows.count { it is HomeRow.App }, rows.count { it is HomeRow.Web })
    }

    @Test
    fun `only shows apps without a query`() {
        assertEquals(listOf(7, 0), rows("", apps = 9))
        assertEquals(listOf(2, 0), rows("", apps = 2))
    }

    @Test
    fun `the web comes last, when there is space or enough letters`() {
        assertEquals(listOf(7, 0), rows("AB", apps = 9))
        assertEquals(listOf(2, 1), rows("A", apps = 2))
        assertEquals(listOf(6, 1), rows("ABC", apps = 9))
        assertEquals(listOf(0, 1), rows("ABC", apps = 0))
        assertEquals(HomeRow.Web("AB C"), homeRows("AB C ", apps(9), 7).last())
    }

    @Test
    fun `a single row is for the best app`() {
        assertEquals(listOf(1, 0), rows("ABC", apps = 9, count = 1))
        assertEquals(listOf(0, 1), rows("ABC", apps = 0, count = 1))
    }
}
