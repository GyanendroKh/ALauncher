package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

private const val HOURS_PER_DAY = 24
private const val DAYS_PER_WEEK = 7
private const val HOURS_PER_WEEK = DAYS_PER_WEEK * HOURS_PER_DAY

// Launches further away than this from a time of day don't count for it.
private const val MAX_HOURS_APART = 3f

// How much launches count on another day, compared to the same day of the week. Working days have
// more in common with each other than with the weekend, assumed to be Saturday and Sunday.
private const val SIMILAR_DAY_WEIGHT = 0.7
private const val OTHER_DAY_WEIGHT = 0.3

// Hours that are left with less than this are forgotten.
private const val MIN_HOUR_SCORE = 0.01

/**
 * How much an app is used: one point per launch, where a point loses half of its value every
 * [HALF_LIFE_MILLIS]. Recent habits therefore outweigh old ones.
 *
 * @param score all points
 * @param hours the points per hour of the week (0 to 167, starting on Monday), in the local time of
 * each launch
 */
data class AppUsage(
    val score: Double,
    val updatedAt: Long,
    val hours: Map<Int, Double> = emptyMap()
) {

    fun scoreAt(now: Long): Double = score * decay(now)

    /**
     * The points from launches around the time of day of [timeOfWeek]. The closer they are, and the
     * more similar the day of the week is, the more they count.
     */
    fun scoreAround(timeOfWeek: Float, now: Long): Double =
        decay(now) * hours.entries.sumOf { (hour, score) ->
            score * similarity(timeOfWeek, hour + 0.5f)
        }

    fun launchedAt(now: Long, timeOfWeek: Float): AppUsage {
        val decay = decay(now)
        val hour = timeOfWeek.toInt()
        val remaining = hours.mapValues { it.value * decay }.filterValues { it >= MIN_HOUR_SCORE }

        return AppUsage(
            score = score * decay + 1,
            updatedAt = now,
            hours = remaining + (hour to (remaining[hour] ?: 0.0) + 1)
        )
    }

    fun serialize(): String =
        "$score:$updatedAt:" + hours.entries.joinToString(",") { (hour, score) ->
            "${hour / HOURS_PER_DAY}.${hour % HOURS_PER_DAY}=$score"
        }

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
                hours = parts.getOrElse(2) { "" }.split(',').flatMap(::parseHour).toMap()
            )
        }

        private fun parseHour(entry: String): List<Pair<Int, Double>> {
            val score = entry.substringAfter('=').toDoubleOrNull() ?: return emptyList()
            val time = entry.substringBefore('=').split('.')
            val hour = time.last().toIntOrNull()?.takeIf { it in 0 until HOURS_PER_DAY }
                ?: return emptyList()

            // Older versions didn't save the day. It could have been any.
            if (time.size == 1) {
                return List(DAYS_PER_WEEK) { it * HOURS_PER_DAY + hour to score / DAYS_PER_WEEK }
            }

            val day = time.first().toIntOrNull()?.takeIf { it in 0 until DAYS_PER_WEEK }
                ?: return emptyList()
            return listOf(day * HOURS_PER_DAY + hour to score)
        }
    }
}

/** The local time as the number of hours since Monday at midnight, 37.5 being Tuesday 13:30. */
fun timeOfWeek(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Float {
    val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
    val day = (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY).mod(DAYS_PER_WEEK)

    return day * HOURS_PER_DAY +
            calendar.get(Calendar.HOUR_OF_DAY) + calendar.get(Calendar.MINUTE) / 60f
}

/** How much a launch at the time [launch] of the week says about [time], from 0 to 1. */
private fun similarity(time: Float, launch: Float): Double {
    val difference = (time - launch).mod(HOURS_PER_WEEK.toFloat())

    // 23:00 on Sunday and 01:00 on Monday are two hours apart, and count as the same day.
    val daysAgo = (difference / HOURS_PER_DAY).roundToInt()
    val hoursApart = abs(difference - daysAgo * HOURS_PER_DAY)

    // 1 at the same time, about 0.6 an hour away.
    val closeness =
        if (hoursApart > MAX_HOURS_APART) 0.0 else exp(-hoursApart * hoursApart / 2.0)

    val day = time.toInt() / HOURS_PER_DAY
    val launchDay = (day - daysAgo).mod(DAYS_PER_WEEK)
    val dayWeight = when {
        launchDay == day -> 1.0
        isWeekend(launchDay) == isWeekend(day) -> SIMILAR_DAY_WEIGHT
        else -> OTHER_DAY_WEIGHT
    }

    return closeness * dayWeight
}

private fun isWeekend(day: Int) = day >= 5

/**
 * Sorts by usage around [timeOfWeek], most used first. The apps that aren't used around that time
 * follow, sorted by usage at any time. Apps that were never launched keep their order at the end.
 */
fun List<AppEntity>.sortedByUsage(
    usage: Map<String, AppUsage>,
    now: Long,
    timeOfWeek: Float
): List<AppEntity> =
    map { app ->
        val appUsage = usage[app.key] ?: AppUsage.None
        Triple(app, appUsage.scoreAround(timeOfWeek, now), appUsage.scoreAt(now))
    }
        .sortedWith(compareByDescending<Triple<AppEntity, Double, Double>> { it.second }
            .thenByDescending { it.third })
        .map { it.first }
