package com.gyanendrokh.alauncher.model

enum class WeatherCondition { Clear, PartlyCloudy, Cloudy, Fog, Drizzle, Rain, Snow, Thunderstorm }

data class Weather(
    val condition: WeatherCondition,
    val celsius: Double,
    val isDay: Boolean,
    /** The moon is seen the other way around there. */
    val isSouthern: Boolean = false
)

/** From the WMO weather interpretation [code]. Null when it is not one that forecasts use. */
fun weatherCondition(code: Int): WeatherCondition? = when (code) {
    0, 1 -> WeatherCondition.Clear
    2 -> WeatherCondition.PartlyCloudy
    3 -> WeatherCondition.Cloudy
    45, 48 -> WeatherCondition.Fog
    in 51..57 -> WeatherCondition.Drizzle
    in 61..67, in 80..82 -> WeatherCondition.Rain
    in 71..77, 85, 86 -> WeatherCondition.Snow
    in 95..99 -> WeatherCondition.Thunderstorm
    else -> null
}

// 6 January 2000, 18:14 UTC
private const val NEW_MOON_MILLIS = 947_182_440_000L
private const val MOON_CYCLE_MILLIS = 29.530588853 * 24 * 60 * 60 * 1000

/** 0 at new moon, 0.5 at full moon, and up to 1. Accurate to less than a day. */
fun moonPhase(now: Long): Float =
    ((now - NEW_MOON_MILLIS) / MOON_CYCLE_MILLIS).mod(1.0).toFloat()
