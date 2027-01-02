package com.gyanendrokh.alauncher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.abs

class WeatherTest {

    @Test
    fun `weather codes have a condition`() {
        assertEquals(WeatherCondition.Clear, weatherCondition(0))
        assertEquals(WeatherCondition.PartlyCloudy, weatherCondition(2))
        assertEquals(WeatherCondition.Cloudy, weatherCondition(3))
        assertEquals(WeatherCondition.Fog, weatherCondition(48))
        assertEquals(WeatherCondition.Drizzle, weatherCondition(51))
        assertEquals(WeatherCondition.Rain, weatherCondition(65))
        assertEquals(WeatherCondition.Snow, weatherCondition(75))
        assertEquals(WeatherCondition.Rain, weatherCondition(80))
        assertEquals(WeatherCondition.Snow, weatherCondition(86))
        assertEquals(WeatherCondition.Thunderstorm, weatherCondition(95))
        assertNull(weatherCondition(42))
    }

    @Test
    fun `the moon has the phase of known dates`() {
        // 25 January 2024, 17:54 UTC and 8 April 2024, 18:21 UTC, a solar eclipse
        assertEquals(0.5f, moonPhase(1_706_205_240_000), 0.03f)

        val newMoon = moonPhase(1_712_600_460_000)
        assertEquals(0f, abs(newMoon - Math.round(newMoon)), 0.03f)
    }
}
