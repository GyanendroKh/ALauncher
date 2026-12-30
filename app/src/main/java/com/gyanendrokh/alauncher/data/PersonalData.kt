package com.gyanendrokh.alauncher.data

import android.content.ContentResolver
import android.database.Cursor
import android.provider.ContactsContract.CommonDataKinds.Phone
import com.gyanendrokh.alauncher.model.Contact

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

private fun <T : Any> Cursor?.toList(read: (Cursor) -> T?): List<T> = this?.use { cursor ->
    buildList {
        while (cursor.moveToNext()) read(cursor)?.let(::add)
    }
}.orEmpty()
