package com.gyanendrokh.alauncher.ui.component

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.CalendarEvent
import com.gyanendrokh.alauncher.model.next
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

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
    onTimeClick: () -> Unit,
    onDateClick: () -> Unit,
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
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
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
            Text(
                modifier = Modifier
                    .clip(PressShape)
                    .clickable(
                        onClickLabel = stringResource(R.string.open_calendar),
                        onClick = onDateClick
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                text = date,
                style = MaterialTheme.typography.titleLarge
            )
        }

        val calendar = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
        AnalogClock(
            hour = calendar.get(Calendar.HOUR),
            minute = calendar.get(Calendar.MINUTE),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onTimeClick)
                // Screen readers already have the time next to it.
                .clearAndSetSemantics {}
                .padding(8.dp)
                .size(45.dp)
        )
    }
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

@Composable
private fun AnalogClock(hour: Int, minute: Int, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current

    Canvas(modifier = modifier) {
        val strokeWidth = 2.dp.toPx()
        val radius = min(size.width, size.height) / 2 - strokeWidth / 2

        // turn is the part of a full circle, clockwise from the top
        fun drawHand(turn: Float, length: Float) {
            val angle = turn * 2 * PI.toFloat() - PI.toFloat() / 2
            drawLine(
                color = color,
                start = center,
                end = center + Offset(cos(angle), sin(angle)) * length,
                strokeWidth = strokeWidth
            )
        }

        drawCircle(color = color, radius = radius, style = Stroke(strokeWidth))
        drawHand(turn = minute / 60f, length = radius - 3.dp.toPx())
        drawHand(turn = (hour + minute / 60f) / 12f, length = radius - 8.dp.toPx())
    }
}
