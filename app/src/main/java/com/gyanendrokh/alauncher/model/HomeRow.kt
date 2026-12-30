package com.gyanendrokh.alauncher.model

/** A line on the home screen. */
sealed interface HomeRow {
    data class App(val app: AppEntity) : HomeRow

    data class Person(val contact: Contact) : HomeRow

    /** Searches the web for the letters drawn so far. */
    data class Web(val query: String) : HomeRow
}

// Space that is kept free for others when there are more apps than fit. A single letter finds too
// much of everything, so the apps come first until there are more.
private const val MIN_LETTERS_FOR_CONTACTS = 2
private const val CONTACT_ROWS = 2
private const val MIN_LETTERS_FOR_WEB = 3

/** Chooses what to show in [count] rows, at least one: apps, then contacts, then the web. */
fun homeRows(
    query: String,
    apps: List<AppEntity>,
    contacts: List<Contact>,
    count: Int
): List<HomeRow> {
    if (query.isBlank()) return apps.take(count).map { HomeRow.App(it) }

    val letters = query.count { !it.isWhitespace() }
    val contactRows =
        if (letters >= MIN_LETTERS_FOR_CONTACTS) contacts.size.coerceAtMost(CONTACT_ROWS) else 0
    val webRows = if (letters >= MIN_LETTERS_FOR_WEB) 1 else 0

    return buildList {
        apps.take((count - contactRows - webRows).coerceAtLeast(1))
            .mapTo(this) { HomeRow.App(it) }
        contacts.take((count - size - webRows).coerceAtLeast(if (isEmpty()) 1 else 0))
            .mapTo(this) { HomeRow.Person(it) }
        if (size < count) add(HomeRow.Web(query.trim()))
    }
}
