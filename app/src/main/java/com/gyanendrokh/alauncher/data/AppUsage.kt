package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import kotlin.math.pow

/**
 * How much an app is used: one point per launch, where a point loses half of its value every
 * [HALF_LIFE_MILLIS]. Recent habits therefore outweigh old ones.
 */
data class AppUsage(val score: Double, val updatedAt: Long) {

    fun scoreAt(now: Long): Double {
        val elapsed = (now - updatedAt).coerceAtLeast(0)
        return score * 0.5.pow(elapsed.toDouble() / HALF_LIFE_MILLIS)
    }

    fun launchedAt(now: Long) = AppUsage(score = scoreAt(now) + 1, updatedAt = now)

    fun serialize() = "$score:$updatedAt"

    companion object {
        const val HALF_LIFE_MILLIS = 3L * 24 * 60 * 60 * 1000

        fun parse(value: String): AppUsage? {
            val (score, updatedAt) = value.split(':').takeIf { it.size == 2 } ?: return null

            return AppUsage(
                score = score.toDoubleOrNull() ?: return null,
                updatedAt = updatedAt.toLongOrNull() ?: return null
            )
        }
    }
}

/** Sorts by usage, most used first. Apps that were never launched keep their order at the end. */
fun List<AppEntity>.sortedByUsage(usage: Map<String, AppUsage>, now: Long): List<AppEntity> {
    val scores = associate { it.key to (usage[it.key]?.scoreAt(now) ?: 0.0) }
    return sortedByDescending { scores.getValue(it.key) }
}
