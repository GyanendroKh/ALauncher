package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import java.text.Normalizer
import java.util.Locale

/** How well a label matches a query, best first. */
enum class MatchQuality { LabelPrefix, WordPrefix, Initials, Keyword, Contains }

private val diacritics = Regex("\\p{Mn}+")
private val whitespace = Regex("\\s+")
private val wordBoundary = Regex("[^\\p{L}\\p{N}]+|(?<=\\p{Ll})(?=\\p{Lu})")

/** Lowercase and without accents. */
fun String.normalized(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(diacritics, "").lowercase(Locale.ROOT)

/** A label that is prepared for being searched, which takes longer than the search itself. */
class SearchableLabel(label: String) {
    private val text = label.trim().normalized()
    private val words =
        label.split(wordBoundary).filter { it.isNotEmpty() }.map { it.normalized() }
    private val initials = words.mapNotNull { it.firstOrNull() }.joinToString("")

    /** Returns how the label matches [query], or null when it doesn't. */
    fun match(query: String): MatchQuality? {
        val needle = query.trim().normalized()

        return when {
            needle.isEmpty() -> null
            text.startsWith(needle) -> MatchQuality.LabelPrefix
            hasWords(needle.split(whitespace)) -> MatchQuality.WordPrefix
            initials.startsWith(needle) -> MatchQuality.Initials
            text.contains(needle) -> MatchQuality.Contains
            else -> null
        }
    }

    /** Whether there is a word for each of the [prefixes], in the same order. */
    private fun hasWords(prefixes: List<String>): Boolean {
        val remaining = words.iterator()

        return prefixes.all { prefix ->
            while (remaining.hasNext()) {
                if (remaining.next().startsWith(prefix)) return@all true
            }
            false
        }
    }
}

/** Returns how [label] matches [query], or null when it doesn't. */
fun matchLabel(label: String, query: String): MatchQuality? = SearchableLabel(label).match(query)

/**
 * Returns the items matching a query, best match first. Equally good matches keep their order in
 * the receiver. Matches worse than [worst] are left out.
 */
fun <T> List<T>.bestMatches(worst: MatchQuality, match: (T) -> MatchQuality?): List<T> =
    mapNotNull { item -> match(item)?.let { item to it } }
        .filter { (_, quality) -> quality <= worst }
        .sortedBy { (_, quality) -> quality }
        .map { (item, _) -> item }

/** Like [matchLabel], but also finds the app by what it is for. */
private fun AppEntity.match(query: String): MatchQuality? {
    val quality = matchLabel(label, query)
    if (quality != null && quality < MatchQuality.Keyword) return quality

    val keyword = query.trim().normalized()
    val isKeyword = keyword.isNotEmpty() && keywords.any { it.startsWith(keyword) }

    return if (isKeyword) MatchQuality.Keyword else quality
}

/** Searches the labels of the apps, and what they are for. */
fun List<AppEntity>.search(
    query: String,
    worst: MatchQuality = MatchQuality.Contains
): List<AppEntity> = bestMatches(worst) { it.match(query) }
