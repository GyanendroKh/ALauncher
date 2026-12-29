package com.gyanendrokh.alauncher.recognition

// Letters less likely than this are never preferred over the most likely one.
private const val MIN_PROBABILITY = 0.05f

/**
 * Picks the letter the user most likely drew after having drawn [query]. Similar letters, such as I
 * and L, are told apart by whether any app would match, which [hasMatches] answers.
 */
fun chooseLetter(
    probabilities: FloatArray,
    query: String,
    hasMatches: (query: String) -> Boolean
): Char {
    val candidates = probabilities.indices
        .sortedByDescending { probabilities[it] }
        .filterIndexed { rank, letter -> rank == 0 || probabilities[letter] >= MIN_PROBABILITY }
        .map { 'A' + it }

    return candidates.firstOrNull { hasMatches(query + it) } ?: candidates.first()
}
