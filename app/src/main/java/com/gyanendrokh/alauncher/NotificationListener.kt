package com.gyanendrokh.alauncher

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import com.gyanendrokh.alauncher.data.BadgeNotification
import com.gyanendrokh.alauncher.data.ProfilePackage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Counts the notifications for the badges of the apps. The system starts it once the user has
 * granted the access, and calls it on the main thread.
 */
class NotificationListener : NotificationListenerService() {

    private val launcher get() = application as LauncherApplication
    private val notifications = mutableMapOf<String, BadgeNotification>()
    private var scope: CoroutineScope? = null

    override fun onListenerConnected() {
        notifications.clear()
        try {
            activeNotifications.orEmpty().forEach { notifications[it.key] = it.toBadge() }
        } catch (e: RuntimeException) {
            // The access may just have been revoked, or there is too much to send at once.
            Log.w(TAG, "Unable to get the current notifications", e)
        }
        update(currentRanking)

        // Don't listen without a reason when the badges are turned off, but the access isn't.
        scope?.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also {
            it.launch {
                launcher.preferences.showBadges.first { isEnabled -> !isEnabled }
                requestUnbind()
            }
        }
    }

    override fun onListenerDisconnected() = stop()

    override fun onDestroy() {
        stop()
        super.onDestroy()
    }

    override fun onNotificationPosted(notification: StatusBarNotification, ranking: RankingMap) {
        notifications[notification.key] = notification.toBadge()
        update(ranking)
    }

    override fun onNotificationRemoved(notification: StatusBarNotification, ranking: RankingMap) {
        notifications -= notification.key
        update(ranking)
    }

    /** Also called when the user turns the badges of an app on or off. */
    override fun onNotificationRankingUpdate(ranking: RankingMap) = update(ranking)

    private fun stop() {
        scope?.cancel()
        scope = null
        notifications.clear()
        launcher.notificationCounts.update(emptyList())
    }

    private fun update(rankings: RankingMap?) {
        if (rankings != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ranking = Ranking()
            for (entry in notifications) {
                if (rankings.getRanking(entry.key, ranking)) {
                    entry.setValue(entry.value.copy(canShowBadge = ranking.canShowBadge()))
                }
            }
        }

        launcher.notificationCounts.update(notifications.values)
    }

    private fun StatusBarNotification.toBadge() = BadgeNotification(
        owner = ProfilePackage(
            packageName = packageName,
            userSerial = getSystemService<UserManager>()!!.getSerialNumberForUser(user)
        ),
        number = notification.number,
        isOngoing = isOngoing,
        isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
    )

    companion object {
        private const val TAG = "NotificationListener"

        fun component(context: Context) = ComponentName(context, NotificationListener::class.java)

        fun isAllowed(context: Context): Boolean =
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

        /** Call when the badges are turned on. Does nothing without the access. */
        fun start(context: Context) {
            if (isAllowed(context)) requestRebind(component(context))
        }
    }
}
