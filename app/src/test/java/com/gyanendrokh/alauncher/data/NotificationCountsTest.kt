package com.gyanendrokh.alauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationCountsTest {

    private val chat = ProfilePackage("chat", userSerial = 0)
    private val workChat = ProfilePackage("chat", userSerial = 10)
    private val player = ProfilePackage("player", userSerial = 0)

    @Test
    fun `counts the notifications of each app and profile`() {
        val notifications = listOf(
            BadgeNotification(chat), BadgeNotification(chat), BadgeNotification(workChat)
        )

        assertEquals(mapOf(chat to 2, workChat to 1), notifications.countByOwner())
        assertEquals(emptyMap<ProfilePackage, Int>(), emptyList<BadgeNotification>().countByOwner())
    }

    @Test
    fun `a notification can be about several things`() {
        val notifications = listOf(BadgeNotification(chat, number = 5), BadgeNotification(chat))

        assertEquals(mapOf(chat to 6), notifications.countByOwner())
    }

    @Test
    fun `leaves out what is nothing new`() {
        val notifications = listOf(
            BadgeNotification(player, isOngoing = true),
            BadgeNotification(player, canShowBadge = false),
            BadgeNotification(chat, isGroupSummary = true, number = 3),
            BadgeNotification(chat)
        )

        assertEquals(mapOf(chat to 1), notifications.countByOwner())
    }
}
