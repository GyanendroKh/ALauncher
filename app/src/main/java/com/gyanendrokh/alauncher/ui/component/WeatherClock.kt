package com.gyanendrokh.alauncher.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.gyanendrokh.alauncher.model.Weather
import com.gyanendrokh.alauncher.model.WeatherCondition
import com.gyanendrokh.alauncher.theme.LauncherTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val TURN = 2 * PI.toFloat()

// Everything below is in dp, from the center of the clock.
private const val STROKE = 2f
private const val RADIUS = 21.5f

/** A star, raindrop or snowflake. */
private class Particle(val x: Float, val y: Float, val size: Float = 0f)

private val Stars = listOf(
    Particle(-27f, -25f, size = 5f),
    Particle(29f, -19f, size = 3.5f),
    Particle(25f, 27f, size = 4.5f),
    Particle(-33f, -4f, size = 2.5f)
)

/** Where the drops below a cloud are between its bottom and the end of their fall. */
private val Drops = listOf(
    Particle(-15f, 0.2f), Particle(-8f, 0.7f), Particle(-1f, 0.1f), Particle(6f, 0.55f), Particle(13f, 0.3f)
)
private val FewDrops = listOf(Particle(-11f, 0.2f), Particle(0f, 0.6f), Particle(10f, 0.3f))

/** About 30 wide and 19 high. */
private val Cloud = Path().apply {
    addOval(Rect(center = Offset(-8f, 1f), radius = 6f))
    for (part in listOf(
        Path().apply { addOval(Rect(center = Offset(-1f, -4f), radius = 8f)) },
        Path().apply { addOval(Rect(center = Offset(8f, 0f), radius = 7f)) },
        Path().apply { addRect(Rect(-8f, 0f, 8f, 7f)) }
    )) op(this, part, PathOperation.Union)
}

private val Bolt = Path().apply {
    moveTo(1f, 0f)
    lineTo(-5f, 9f)
    lineTo(-1f, 9f)
    lineTo(-3f, 16f)
    lineTo(5f, 6f)
    lineTo(1f, 6f)
    lineTo(4f, 0f)
    close()
}

/**
 * A clock that turns into the sun during the day, with a ray for every hour, and into the moon in
 * its current phase at night. Clouds and whatever falls out of them gather around it.
 *
 * The weather is drawn outside of the bounds of the clock, which stays the same without it.
 */
@Composable
fun WeatherClock(
    hour: Int,
    minute: Int,
    weather: Weather?,
    moonPhase: Float,
    modifier: Modifier = Modifier
) {
    val color = LocalContentColor.current
    val motion = rememberMotion(weather)

    Box(modifier = modifier.size(45.dp), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .requiredSize(84.dp)
                // Clouds erase what is behind them, which must not include the wallpaper.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            val dp = 1.dp.toPx()

            withTransform({
                translate(center.x, center.y)
                scale(dp, dp, pivot = Offset.Zero)
            }) {
                if (weather != null) drawSky(weather, moonPhase, motion.value, color)
                drawCircle(color, RADIUS, Offset.Zero, style = Stroke(STROKE))
                if (weather != null) drawWeather(weather.condition, motion.value, color)

                // In front of the clouds, so that the time can always be read.
                drawHand(color, turn = minute / 60f, length = RADIUS - 3f)
                drawHand(color, turn = (hour + minute / 60f) / 12f, length = RADIUS - 8f)
            }
        }
    }
}

/**
 * Goes from 0 to 1 when the home screen is shown or the weather changes, and slows down until it
 * rests. Moving all the time would distract, and need power.
 */
@Composable
private fun rememberMotion(weather: Weather?): Animatable<Float, *> {
    val motion = remember { Animatable(1f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle, weather?.condition, weather?.isDay) {
        if (weather == null) return@LaunchedEffect

        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            motion.snapTo(0f)
            motion.animateTo(1f, tween(8_000, easing = CubicBezierEasing(0.3f, 0.5f, 0.4f, 1f)))
        }
    }

    return motion
}

/** [turn] is the part of a full circle, clockwise from the top. */
private fun direction(turn: Float): Offset {
    val angle = (turn - 0.25f) * TURN
    return Offset(cos(angle), sin(angle))
}

private fun DrawScope.drawHand(color: Color, turn: Float, length: Float) =
    drawLine(color, Offset.Zero, direction(turn) * length, STROKE)

/** What is behind the clock. */
private fun DrawScope.drawSky(weather: Weather, moonPhase: Float, motion: Float, color: Color) {
    val isVisible = weather.condition == WeatherCondition.Clear ||
            weather.condition == WeatherCondition.PartlyCloudy
    if (!isVisible) return

    if (weather.isDay) {
        drawRays(motion, color)
    } else {
        drawMoon(moonPhase, weather.isSouthern, color)
        drawStars(motion, color)
    }
}

/** A ray for every hour. A wave goes around them. */
private fun DrawScope.drawRays(motion: Float, color: Color) {
    for (hour in 0 until 12) {
        val turn = hour / 12f
        val wave = ((1 + cos((turn - motion * 4) * TURN)) / 2).pow(4) * sin(motion * PI.toFloat())
        val length = (if (hour % 3 == 0) 7f else 4.5f) + 3 * wave

        drawLine(
            color = color,
            start = direction(turn) * 27f,
            end = direction(turn) * (27f + length),
            strokeWidth = STROKE,
            cap = StrokeCap.Round
        )
    }
}

/** The part that is lit, from the right to the left in the northern hemisphere. */
private fun DrawScope.drawMoon(phase: Float, isSouthern: Boolean, color: Color) {
    val disc = Rect(Offset.Zero, RADIUS)
    val shadow = cos(phase * TURN)
    val lit = Path().apply {
        arcTo(disc, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = true)
        // The border of the shadow is half an ellipse, on the side of less light before half moon.
        val width = abs(shadow) * RADIUS
        arcTo(
            rect = Rect(-width, -RADIUS, width, RADIUS),
            startAngleDegrees = 90f,
            sweepAngleDegrees = if (shadow > 0) -180f else 180f,
            forceMoveTo = false
        )
        close()
    }

    val isWaning = phase > 0.5f
    withTransform({ scale(if (isWaning != isSouthern) -1f else 1f, 1f, pivot = Offset.Zero) }) {
        // The hands have to be visible on top of it.
        drawPath(lit, color, alpha = 0.35f)
    }
}

private fun DrawScope.drawStars(motion: Float, color: Color) {
    Stars.forEachIndexed { index, star ->
        val twinkle = sin((motion * 5 + index / 4f) * TURN) * sin(motion * PI.toFloat())
        val size = star.size * (1 + 0.3f * twinkle)
        val path = Path().apply {
            moveTo(star.x, star.y - size)
            quadraticTo(star.x, star.y, star.x + size, star.y)
            quadraticTo(star.x, star.y, star.x, star.y + size)
            quadraticTo(star.x, star.y, star.x - size, star.y)
            quadraticTo(star.x, star.y, star.x, star.y - size)
        }

        drawPath(path, color, alpha = 0.8f + 0.2f * twinkle)
    }
}

/** What is in front of the clock, except for its hands. */
private fun DrawScope.drawWeather(condition: WeatherCondition, motion: Float, color: Color) {
    // Back and forth, and back at the start in the end.
    val drift = 2.5f * sin(motion * 2 * TURN)

    when (condition) {
        WeatherCondition.Clear -> {}

        WeatherCondition.PartlyCloudy -> drawCloud(Offset(-17f + drift, 19f), 1f, color)

        WeatherCondition.Cloudy -> {
            drawCloud(Offset(21f - drift, -18f), 0.8f, color)
            drawCloud(Offset(-13f + drift, 20f), 1.2f, color)
        }

        WeatherCondition.Fog -> drawFog(drift, color)

        WeatherCondition.Drizzle -> {
            drawRain(FewDrops, motion, falls = 8, length = 3f, color)
            drawCloud(Offset(0f, 20f), 1.1f, color)
        }

        WeatherCondition.Rain -> {
            drawRain(Drops, motion, falls = 14, length = 5f, color)
            drawCloud(Offset(0f, 20f), 1.1f, color)
        }

        WeatherCondition.Snow -> {
            drawSnow(motion, color)
            drawCloud(Offset(0f, 20f), 1.1f, color)
        }

        WeatherCondition.Thunderstorm -> {
            drawRain(listOf(Drops.first(), Drops[1], Drops.last()), motion, falls = 14, length = 5f, color)
            drawCloud(Offset(0f, 18f), 1.1f, color)
            drawBolt(motion, color)
        }
    }
}

private fun DrawScope.drawCloud(position: Offset, size: Float, color: Color) {
    withTransform({
        translate(position.x, position.y)
        scale(size, size, pivot = Offset.Zero)
    }) {
        // Leaves a gap to what is behind it.
        drawPath(
            Cloud, Color.Black, style = Stroke((STROKE + 4f) / size), blendMode = BlendMode.Clear
        )
        drawPath(Cloud, Color.Black, blendMode = BlendMode.Clear)
        drawPath(Cloud, color, style = Stroke(STROKE / size, join = StrokeJoin.Round))
    }
}

/** Calls [draw] with the progress of each fall and how visible it is, and is back in the end. */
private inline fun fall(
    particles: List<Particle>,
    motion: Float,
    falls: Int,
    draw: (Particle, progress: Float, alpha: Float) -> Unit
) {
    for (particle in particles) {
        val progress = (particle.y + motion * falls).mod(1f)
        // Fades out at the end of the fall. Starts behind the cloud.
        draw(particle, progress, ((1 - progress) * 4).coerceAtMost(1f))
    }
}

private fun DrawScope.drawRain(
    drops: List<Particle>, motion: Float, falls: Int, length: Float, color: Color
) = fall(drops, motion, falls) { drop, progress, alpha ->
    val start = Offset(drop.x - 2f * progress, 28f + 9f * progress)

    drawLine(
        color = color,
        start = start,
        end = start + Offset(-0.25f, 1f) * length,
        strokeWidth = 1.5f,
        cap = StrokeCap.Round,
        alpha = alpha
    )
}

private fun DrawScope.drawSnow(motion: Float, color: Color) =
    fall(Drops, motion, falls = 4) { flake, progress, alpha ->
        val sway = 1.5f * sin(progress * TURN)
        drawCircle(
            color = color,
            radius = 1.5f,
            center = Offset(flake.x + sway, 29f + 11f * progress),
            alpha = alpha
        )
    }

private fun DrawScope.drawFog(drift: Float, color: Color) {
    fun line(y: Float, start: Float, end: Float, offset: Float) {
        val from = Offset(start + offset, y)
        val to = Offset(end + offset, y)

        drawLine(Color.Black, from, to, STROKE + 5f, StrokeCap.Round, blendMode = BlendMode.Clear)
        drawLine(color, from, to, STROKE, StrokeCap.Round)
    }

    line(y = 8f, start = -32f, end = -8f, offset = drift)
    line(y = 14f, start = -24f, end = 30f, offset = -drift)
    line(y = 20f, start = -34f, end = 18f, offset = drift)
    line(y = 26f, start = -16f, end = 26f, offset = -drift)
}

private fun DrawScope.drawBolt(motion: Float, color: Color) {
    // Three flashes of two each.
    val cycle = (motion * 3).mod(1f)
    val isDark = motion < 1f && (cycle in 0.1f..0.2f || cycle in 0.3f..0.4f)

    withTransform({ translate(1f, 23f) }) {
        drawPath(Bolt, Color.Black, style = Stroke(4f), blendMode = BlendMode.Clear)
        drawPath(Bolt, color, alpha = if (isDark) 0.2f else 1f)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF303030)
@Composable
private fun WeatherClockPreview() {
    LauncherTheme {
        Column {
            for (isDay in listOf(true, false)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (condition in WeatherCondition.entries) {
                        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                            WeatherClock(
                                hour = 10,
                                minute = 9,
                                weather = Weather(condition, celsius = 20.0, isDay = isDay),
                                moonPhase = 0.2f
                            )
                        }
                    }
                }
            }
        }
    }
}
