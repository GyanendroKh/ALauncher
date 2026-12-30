package com.gyanendrokh.alauncher.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A package of one of the user's profiles (personal and work), which can have the same ones. */
data class ProfilePackage(val packageName: String, val userSerial: Long)

/** What a badge needs to know about a notification. Its content is never kept. */
data class BadgeNotification(
    val owner: ProfilePackage,
    /** How many things it is about, as told by the app. Most don't, which is 0. */
    val number: Int = 0,
    /** Such as music that is playing. There is nothing new to see. */
    val isOngoing: Boolean = false,
    /** Stands for the other notifications of its group, which are counted themselves. */
    val isGroupSummary: Boolean = false,
    /** Whether the user and the app want a badge for it. */
    val canShowBadge: Boolean = true
)

/** How many things there are to see in each app that has any. */
fun Collection<BadgeNotification>.countByOwner(): Map<ProfilePackage, Int> =
    filter { it.canShowBadge && !it.isOngoing && !it.isGroupSummary }
        .groupBy { it.owner }
        .mapValues { (_, notifications) -> notifications.sumOf { it.number.coerceAtLeast(1) } }

/** The current notifications, as reported by the service that listens to them. */
class NotificationCounts {

    private val _counts = MutableStateFlow<Map<ProfilePackage, Int>>(emptyMap())
    val counts: StateFlow<Map<ProfilePackage, Int>> = _counts.asStateFlow()

    fun update(notifications: Collection<BadgeNotification>) {
        _counts.value = notifications.countByOwner()
    }
}
