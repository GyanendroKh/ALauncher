package com.gyanendrokh.alauncher.model

/** A line on the home screen. */
sealed interface HomeRow {
    data class App(val app: AppEntity) : HomeRow

    /** Searches the web for the letters drawn so far. */
    data class Web(val query: String) : HomeRow
}

// With fewer letters, the web is only offered when the apps leave some space.
private const val MIN_LETTERS_FOR_WEB = 3

/** Chooses what to show in [count] rows, at least one: apps, then the web. */
fun homeRows(query: String, apps: List<AppEntity>, count: Int): List<HomeRow> {
    if (query.isBlank()) return apps.take(count).map { HomeRow.App(it) }

    val letters = query.count { !it.isWhitespace() }
    val webRows = if (letters >= MIN_LETTERS_FOR_WEB) 1 else 0

    return buildList {
        apps.take((count - webRows).coerceAtLeast(1)).mapTo(this) { HomeRow.App(it) }
        if (size < count) add(HomeRow.Web(query.trim()))
    }
}
