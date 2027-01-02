package com.gyanendrokh.alauncher.ui.component

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.text.util.LocalePreferences
import androidx.lifecycle.compose.LifecycleStartEffect
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.CalendarEvent
import com.gyanendrokh.alauncher.model.Weather
import com.gyanendrokh.alauncher.model.WeatherCondition
import com.gyanendrokh.alauncher.model.moonPhase
import com.gyanendrokh.alauncher.model.next
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import kotlin.math.roundToInt

private val PressShape = RoundedCornerShape(8.dp)

/** The current time, updated every minute while the screen is visible. */
@Composable
private fun rememberCurrentTime(): Long {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LifecycleStartEffect(context) {
        now = System.currentTimeMillis()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            // Also sent when the user switches between the 12 and 24 hour formats.
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )

        onStopOrDispose { context.unregisterReceiver(receiver) }
    }

    return now
}

@Composable
fun ClockWidget(
    weather: Weather?,
    onTimeClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val now = rememberCurrentTime()

    val time = remember(now, locale) { DateFormat.getTimeFormat(context).format(Date(now)) }
    val date = remember(now, locale) {
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
        SimpleDateFormat(pattern, locale).format(Date(now))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            // The rest of the 20 dp are part of the areas to press.
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                modifier = Modifier
                    .clip(PressShape)
                    .clickable(
                        onClickLabel = stringResource(R.string.open_clock),
                        onClick = onTimeClick
                    )
                    .padding(horizontal = 8.dp),
                text = time,
                style = MaterialTheme.typography.displaySmall
            )
            // The weather moves below the date when there is no room for both, as with large fonts.
            FlowRow {
                Text(
                    modifier = Modifier
                        .alignByBaseline()
                        .clip(PressShape)
                        .clickable(
                            onClickLabel = stringResource(R.string.open_calendar),
                            onClick = onDateClick
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    text = date,
                    style = MaterialTheme.typography.titleLarge
                )
                if (weather != null) {
                    WeatherText(
                        weather = weather,
                        onClick = onWeatherClick,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
        }

        val calendar = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
        Box {
            WeatherClock(
                hour = calendar.get(Calendar.HOUR),
                minute = calendar.get(Calendar.MINUTE),
                weather = weather,
                moonPhase = moonPhase(now),
                modifier = Modifier.padding(8.dp)
            )
            // On top of the clock instead of around it, as the shape would cut off the weather.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onTimeClick)
                    // Screen readers already have the time next to it.
                    .clearAndSetSemantics {}
            )
        }
    }
}

/** The temperature in the unit that the user prefers, and the weather in words. */
@Composable
private fun WeatherText(weather: Weather, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val temperature = when (LocalePreferences.getTemperatureUnit()) {
        LocalePreferences.TemperatureUnit.FAHRENHEIT -> weather.celsius * 9 / 5 + 32
        else -> weather.celsius
    }.roundToInt()

    val condition = stringResource(
        when (weather.condition) {
            WeatherCondition.Clear -> if (weather.isDay) R.string.sunny else R.string.clear_sky
            WeatherCondition.PartlyCloudy -> R.string.partly_cloudy
            WeatherCondition.Cloudy -> R.string.cloudy
            WeatherCondition.Fog -> R.string.fog
            WeatherCondition.Drizzle -> R.string.drizzle
            WeatherCondition.Rain -> R.string.rain
            WeatherCondition.Snow -> R.string.snow
            WeatherCondition.Thunderstorm -> R.string.thunderstorm
        }
    )

    Text(
        modifier = modifier
            .clip(PressShape)
            .clickable(onClickLabel = stringResource(R.string.open_weather), onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        text = stringResource(R.string.temperature_with_condition, temperature, condition),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** Shows the next one of [events], or nothing when there is none soon. */
@Composable
fun NextEvent(
    events: List<CalendarEvent>,
    onClick: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val now = rememberCurrentTime()
    val event = remember(events, now) { events.next(now) } ?: return

    val time = remember(event, now, LocalConfiguration.current) {
        val day = if (DateUtils.isToday(event.begin)) {
            0
        } else {
            DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY
        }
        DateUtils.formatDateTime(context, event.begin, DateUtils.FORMAT_SHOW_TIME or day)
    }

    Text(
        modifier = modifier
            .clip(PressShape)
            .clickable(
                onClickLabel = stringResource(R.string.open_event),
                onClick = { onClick(event) }
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        text = stringResource(
            R.string.event_with_time,
            time,
            event.title.ifBlank { stringResource(R.string.untitled_event) }
        ),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
