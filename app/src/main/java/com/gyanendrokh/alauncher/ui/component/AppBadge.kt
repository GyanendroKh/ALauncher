package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.data.ProfilePackage
import com.gyanendrokh.alauncher.model.AppEntity

private const val MAX_COUNT = 99

/** The number of notifications by app. Empty when the user doesn't want to see them. */
val LocalNotificationCounts = compositionLocalOf<Map<ProfilePackage, Int>> { emptyMap() }

@Composable
fun notificationCount(app: AppEntity): Int =
    LocalNotificationCounts.current[ProfilePackage(app.packageName, app.userSerial)] ?: 0

/** Shows the number of notifications on top of the icon of [app], or nothing without any. */
@Composable
fun AppBadge(app: AppEntity, modifier: Modifier = Modifier) {
    val count = notificationCount(app)
    if (count == 0) return

    val description = pluralStringResource(R.plurals.notifications, count, count)

    Box(
        modifier = modifier
            .clearAndSetSemantics { contentDescription = description }
            // The outline makes it stand out from white icons.
            .background(MaterialTheme.colorScheme.onPrimary, CircleShape)
            .padding(1.5.dp)
            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > MAX_COUNT) "$MAX_COUNT+" else count.toString(),
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 12.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
