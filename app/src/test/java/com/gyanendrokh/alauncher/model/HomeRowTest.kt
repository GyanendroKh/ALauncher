package com.gyanendrokh.alauncher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRowTest {

    private fun apps(count: Int) = List(count) { AppEntity("App $it", "app$it", "") }

    private fun contacts(count: Int) =
        List(count) { Contact(it.toLong(), "key$it", "Contact $it", "123") }

    /** The number of apps, contacts and web searches. */
    private fun rows(query: String, apps: Int, contacts: Int = 0, count: Int = 7): List<Int> {
        val rows = homeRows(query, apps(apps), contacts(contacts), count)

        return listOf(
            rows.count { it is HomeRow.App },
            rows.count { it is HomeRow.Person },
            rows.count { it is HomeRow.Web }
        )
    }

    @Test
    fun `only shows apps without a query`() {
        assertEquals(listOf(7, 0, 0), rows("", apps = 9))
        assertEquals(listOf(2, 0, 0), rows("", apps = 2))
    }

    @Test
    fun `the web comes last, when there is space or enough letters`() {
        assertEquals(listOf(7, 0, 0), rows("AB", apps = 9))
        assertEquals(listOf(2, 0, 1), rows("A", apps = 2))
        assertEquals(listOf(6, 0, 1), rows("ABC", apps = 9))
        assertEquals(listOf(0, 0, 1), rows("ABC", apps = 0))
        assertEquals(HomeRow.Web("AB C"), homeRows("AB C ", apps(9), contacts(9), 7).last())
    }

    @Test
    fun `contacts fill the space, and are sure to have some with enough letters`() {
        assertEquals(listOf(7, 0, 0), rows("A", apps = 9, contacts = 9))
        assertEquals(listOf(3, 4, 0), rows("A", apps = 3, contacts = 9))
        assertEquals(listOf(5, 2, 0), rows("AB", apps = 9, contacts = 9))
        assertEquals(listOf(6, 1, 0), rows("AB", apps = 9, contacts = 1))
        assertEquals(listOf(4, 2, 1), rows("ABC", apps = 9, contacts = 9))
        assertEquals(listOf(0, 6, 1), rows("ABC", apps = 0, contacts = 9))
    }

    @Test
    fun `a single row is for the best match`() {
        assertEquals(listOf(1, 0, 0), rows("ABC", apps = 9, contacts = 9, count = 1))
        assertEquals(listOf(0, 1, 0), rows("ABC", apps = 0, contacts = 9, count = 1))
        assertEquals(listOf(0, 0, 1), rows("ABC", apps = 0, count = 1))
    }
}
