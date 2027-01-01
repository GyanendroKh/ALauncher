package com.gyanendrokh.alauncher.recognition

// Measured with the strokes that hwr tests the model with: accepts 94 % of the letters and digits,
// and ignores half of those the model gets wrong, and more than 99 % of scribbles and doodles.
private const val MIN_CONFIDENCE = 0.8f

// Letters less likely than this are never preferred over the most likely one.
private const val MIN_PROBABILITY = 0.05f

// Few labels have words that start with a digit. Low enough to prefer a letter when the model can't
// tell, but a digit that is likely enough on its own is still preferred over every letter.
private const val DIGIT_WEIGHT = 0.25f

// These are drawn the same way, "l", "I" and "1" or "g", "q" and "9". Not knowing which one of them
// it is doesn't mean that it could be anything.
private val Lookalikes = listOf("IL1", "GQ9", "O0", "S5", "Z2")

/**
 * Picks the letter or digit the user most likely drew after having drawn [query], or null when that
 * is too uncertain. Similar ones, such as I and L, are told apart by whether any app would match,
 * which [hasMatches] answers.
 */
fun chooseLetter(
    probabilities: FloatArray,
    query: String,
    hasMatches: (query: String) -> Boolean
): Char? {
    fun probability(character: Char) = probabilities[CHARACTERS.indexOf(character)]

    val candidates = CHARACTERS
        .toList()
        .sortedByDescending { probability(it) * if (it.isDigit()) DIGIT_WEIGHT else 1f }
        .filterIndexed { rank, character ->
            rank == 0 || probability(character) >= MIN_PROBABILITY
        }

    val best = candidates.first()
    val similar = Lookalikes.find { best in it } ?: best.toString()
    val confidence = similar.map { probability(it) }.sum()
    if (confidence < MIN_CONFIDENCE) return null

    return candidates.firstOrNull { hasMatches(query + it) } ?: best
}
