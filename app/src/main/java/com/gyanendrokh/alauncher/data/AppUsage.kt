package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow

private const val HOURS_PER_DAY = 24

// Launches further away than this from a time of day don't count for it.
private const val MAX_HOURS_APART = 3f

// Hours that are left with less than this are forgotten.
private const val MIN_HOUR_SCORE = 0.01

/**
 * How much an app is used: one point per launch, where a point loses half of its value every
 * [HALF_LIFE_MILLIS]. Recent habits therefore outweigh old ones.
 *
 * @param score all points
 * @param hours the points per hour of the day (0 to 23), in the local time of each launch
 */
data class AppUsage(
    val score: Double,
    val updatedAt: Long,
    val hours: Map<Int, Double> = emptyMap()
) {

    fun scoreAt(now: Long): Double = score * decay(now)

    /** The points from launches around [timeOfDay] on any day, the closer the more they count. */
    fun scoreAround(timeOfDay: Float, now: Long): Double =
        decay(now) * hours.entries.sumOf { (hour, score) ->
            score * closeness(hoursApart(timeOfDay, hour + 0.5f))
        }

    fun launchedAt(now: Long, timeOfDay: Float): AppUsage {
        val decay = decay(now)
        val hour = timeOfDay.toInt()
        val remaining = hours.mapValues { it.value * decay }.filterValues { it >= MIN_HOUR_SCORE }

        return AppUsage(
            score = score * decay + 1,
            updatedAt = now,
            hours = remaining + (hour to (remaining[hour] ?: 0.0) + 1)
        )
    }

    fun serialize(): String =
        "$score:$updatedAt:" + hours.entries.joinToString(",") { "${it.key}=${it.value}" }

    private fun decay(now: Long): Double {
        val elapsed = (now - updatedAt).coerceAtLeast(0)
        return 0.5.pow(elapsed.toDouble() / HALF_LIFE_MILLIS)
    }

    companion object {
        const val HALF_LIFE_MILLIS = 7L * 24 * 60 * 60 * 1000

        val None = AppUsage(score = 0.0, updatedAt = 0)

        fun parse(value: String): AppUsage? {
            val parts = value.split(':')
            // Older versions didn't save the hours.
            if (parts.size !in 2..3) return null

            return AppUsage(
                score = parts[0].toDoubleOrNull() ?: return null,
                updatedAt = parts[1].toLongOrNull() ?: return null,
                hours = parts.getOrElse(2) { "" }.split(',').mapNotNull { entry ->
                    val hour = entry.substringBefore('=').toIntOrNull()
                    val score = entry.substringAfter('=').toDoubleOrNull()

                    if (hour in 0 until HOURS_PER_DAY && score != null) hour!! to score else null
                }.toMap()
            )
        }
    }
}

/** The local time as the number of hours since midnight, 13.5 being half past one. */
fun timeOfDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Float {
    val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
    return calendar.get(Calendar.HOUR_OF_DAY) + calendar.get(Calendar.MINUTE) / 60f
}

/** 23:00 and 01:00 are two hours apart. */
private fun hoursApart(a: Float, b: Float): Float {
    val difference = abs(a - b)
    return min(difference, HOURS_PER_DAY - difference)
}

/** 1 at the same time, about 0.6 an hour away, and 0 beyond [MAX_HOURS_APART]. */
private fun closeness(hoursApart: Float): Double =
    if (hoursApart > MAX_HOURS_APART) 0.0 else exp(-hoursApart * hoursApart / 2.0)

/**
 * Sorts by usage around [timeOfDay], most used first. The apps that aren't used around that time
 * follow, sorted by usage at any time. Apps that were never launched keep their order at the end.
 */
fun List<AppEntity>.sortedByUsage(
    usage: Map<String, AppUsage>,
    now: Long,
    timeOfDay: Float
): List<AppEntity> =
    map { app ->
        val appUsage = usage[app.key] ?: AppUsage.None
        Triple(app, appUsage.scoreAround(timeOfDay, now), appUsage.scoreAt(now))
    }
        .sortedWith(compareByDescending<Triple<AppEntity, Double, Double>> { it.second }
            .thenByDescending { it.third })
        .map { it.first }
