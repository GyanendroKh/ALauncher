package com.gyanendrokh.alauncher.model

import com.gyanendrokh.alauncher.data.SearchableLabel

/** Someone with a phone number. */
data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    /** The one the user prefers, if there are several. */
    val number: String,
    val photoUri: String? = null
) {
    /** Unique among the contacts and the apps, and stable across restarts. */
    val key: String = "contact:$lookupKey"

    val searchable = SearchableLabel(name)
}
