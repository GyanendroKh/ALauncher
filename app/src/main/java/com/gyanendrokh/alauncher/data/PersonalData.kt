package com.gyanendrokh.alauncher.data

import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Instances
import android.provider.ContactsContract.CommonDataKinds.Phone
import com.gyanendrokh.alauncher.model.CalendarEvent
import com.gyanendrokh.alauncher.model.Contact

// Long enough for the event of the next day, even when the launcher stays open for a while.
private const val EVENTS_AHEAD_MILLIS = 2 * 24 * 60 * 60 * 1000L

/** Everyone with a phone number, sorted by name. */
fun queryContacts(resolver: ContentResolver): List<Contact> = resolver.query(
    Phone.CONTENT_URI,
    arrayOf(
        Phone.CONTACT_ID,
        Phone.LOOKUP_KEY,
        Phone.DISPLAY_NAME_PRIMARY,
        Phone.NUMBER,
        Phone.PHOTO_THUMBNAIL_URI
    ),
    null,
    null,
    // The first number of each contact is used.
    "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone.IS_PRIMARY} DESC, ${Phone._ID}"
).toList { cursor ->
    Contact(
        id = cursor.getLong(0),
        lookupKey = cursor.getString(1) ?: return@toList null,
        name = cursor.getString(2)?.takeIf { it.isNotBlank() } ?: return@toList null,
        number = cursor.getString(3)?.takeIf { it.isNotBlank() } ?: return@toList null,
        photoUri = cursor.getString(4)
    )
}.distinctBy { it.key }.sortedBy { it.name.normalized() }

/** The upcoming events that have a time. Those that take all day are rather notes than events. */
fun queryEvents(resolver: ContentResolver): List<CalendarEvent> {
    val now = System.currentTimeMillis()
    val uri = Instances.CONTENT_URI.buildUpon()
        .also { ContentUris.appendId(it, now) }
        .also { ContentUris.appendId(it, now + EVENTS_AHEAD_MILLIS) }
        .build()

    return resolver.query(
        uri,
        arrayOf(Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END),
        "${Instances.ALL_DAY} = 0 AND ${Instances.VISIBLE} = 1" +
                // Both can be null, which doesn't compare as different.
                " AND IFNULL(${Instances.STATUS}, -1) != ${Instances.STATUS_CANCELED}" +
                " AND IFNULL(${Instances.SELF_ATTENDEE_STATUS}, -1)" +
                " != ${Attendees.ATTENDEE_STATUS_DECLINED}",
        null,
        "${Instances.BEGIN} ASC"
    ).toList { cursor ->
        CalendarEvent(
            id = cursor.getLong(0),
            title = cursor.getString(1).orEmpty(),
            begin = cursor.getLong(2),
            end = cursor.getLong(3)
        )
    }
}

private fun <T : Any> Cursor?.toList(read: (Cursor) -> T?): List<T> = this?.use { cursor ->
    buildList {
        while (cursor.moveToNext()) read(cursor)?.let(::add)
    }
}.orEmpty()
