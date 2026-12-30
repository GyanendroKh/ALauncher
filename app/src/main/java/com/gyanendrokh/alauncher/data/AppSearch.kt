package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import java.text.Normalizer
import java.util.Locale

/** How well a label matches a query, best first. */
enum class MatchQuality { LabelPrefix, WordPrefix, Initials, Keyword, Contains }

private val diacritics = Regex("\\p{Mn}+")
private val whitespace = Regex("\\s+")
private val wordBoundary = Regex("[^\\p{L}\\p{N}]+|(?<=\\p{Ll})(?=\\p{Lu})")

private fun String.normalized(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(diacritics, "").lowercase(Locale.ROOT)

/** Returns how [label] matches [query], or null when it doesn't. */
fun matchLabel(label: String, query: String): MatchQuality? {
    val needle = query.trim().normalized()
    if (needle.isEmpty()) return null

    val haystack = label.trim().normalized()
    if (haystack.startsWith(needle)) return MatchQuality.LabelPrefix

    val words = label.split(wordBoundary).filter { it.isNotEmpty() }.map { it.normalized() }

    return when {
        words.containPrefixes(needle.split(whitespace)) -> MatchQuality.WordPrefix
        words.mapNotNull { it.firstOrNull() }.joinToString("").startsWith(needle) ->
            MatchQuality.Initials

        haystack.contains(needle) -> MatchQuality.Contains
        else -> null
    }
}

/** Whether there is a word for each of the [prefixes], in the same order. */
private fun List<String>.containPrefixes(prefixes: List<String>): Boolean {
    val remaining = iterator()

    return prefixes.all { prefix ->
        while (remaining.hasNext()) {
            if (remaining.next().startsWith(prefix)) return@all true
        }
        false
    }
}

/** Like [matchLabel], but also finds the app by what it is for. */
private fun AppEntity.match(query: String): MatchQuality? {
    val quality = matchLabel(label, query)
    if (quality != null && quality < MatchQuality.Keyword) return quality

    val keyword = query.trim().normalized()
    val isKeyword = keyword.isNotEmpty() && keywords.any { it.startsWith(keyword) }

    return if (isKeyword) MatchQuality.Keyword else quality
}

/**
 * Returns the apps matching [query], best match first. Equally good matches keep their order in
 * the receiver. Matches worse than [worst] are left out.
 */
fun List<AppEntity>.search(
    query: String,
    worst: MatchQuality = MatchQuality.Contains
): List<AppEntity> =
    mapNotNull { app -> app.match(query)?.let { app to it } }
        .filter { (_, quality) -> quality <= worst }
        .sortedBy { (_, quality) -> quality }
        .map { (app, _) -> app }
