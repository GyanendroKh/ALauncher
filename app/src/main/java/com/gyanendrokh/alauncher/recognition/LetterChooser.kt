package com.gyanendrokh.alauncher.recognition

// Measured with the EMNIST test data: accepts 97 % of the letters, and ignores 29 % of those the
// model gets wrong.
private const val MIN_CONFIDENCE = 0.8f

// Letters less likely than this are never preferred over the most likely one.
private const val MIN_PROBABILITY = 0.05f

// These are drawn the same way, "l" and "I" or "g" and "q". Not knowing which one of them it is
// doesn't mean that it could be anything.
private val Lookalikes = listOf("IL", "GQ")

/**
 * Picks the letter the user most likely drew after having drawn [query], or null when that is too
 * uncertain. Similar letters, such as I and L, are told apart by whether any app would match, which
 * [hasMatches] answers.
 */
fun chooseLetter(
    probabilities: FloatArray,
    query: String,
    hasMatches: (query: String) -> Boolean
): Char? {
    val candidates = probabilities.indices
        .sortedByDescending { probabilities[it] }
        .filterIndexed { rank, letter -> rank == 0 || probabilities[letter] >= MIN_PROBABILITY }
        .map { 'A' + it }

    val best = candidates.first()
    val similar = Lookalikes.find { best in it } ?: best.toString()
    val confidence = similar.map { probabilities[it - 'A'] }.sum()
    if (confidence < MIN_CONFIDENCE) return null

    return candidates.firstOrNull { hasMatches(query + it) } ?: best
}
