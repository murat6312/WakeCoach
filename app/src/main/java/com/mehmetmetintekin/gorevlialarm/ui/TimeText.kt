package com.mehmetmetintekin.gorevlialarm.ui

import android.content.Context
import android.text.format.DateFormat
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Alarm
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first

fun timeText(context: Context, at: Long): String = DateFormat.getTimeFormat(context).format(Date(at))

fun timeText(context: Context, hour: Int, minute: Int): String {
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

fun timeText(context: Context, alarm: Alarm): String = timeText(context, alarm.hour, alarm.minute)

/** The two largest units are enough: nobody plans the minutes of an alarm five days away. */
data class Span(val days: Int = 0, val hours: Int = 0, val minutes: Int = 0)

fun spanOf(minutes: Long): Span {
    val days = (minutes / (24 * 60)).toInt()
    val hours = (minutes / 60 % 24).toInt()
    return if (days > 0) Span(days, hours) else Span(hours = hours, minutes = (minutes % 60).toInt())
}

fun durationText(context: Context, minutes: Long): String {
    val span = spanOf(minutes)
    val parts = listOfNotNull(
        span.days.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.span_days, it, it) },
        span.hours.takeIf { it > 0 }?.let { context.getString(R.string.span_hours, it) },
        span.minutes.takeIf { it > 0 }?.let { context.getString(R.string.span_minutes, it) },
    )
    return if (parts.isEmpty()) context.getString(R.string.span_moment) else parts.joinToString(" ")
}

fun dayText(context: Context, day: LocalDate, today: LocalDate): String = when (day) {
    today -> context.getString(R.string.today)
    today.plusDays(1) -> context.getString(R.string.tomorrow)
    else -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
}

/** Monday first in Türkiye, Sunday first in the United States. */
fun weekDays(locale: Locale = Locale.getDefault()): List<DayOfWeek> {
    val first = WeekFields.of(locale).firstDayOfWeek
    return (0..6L).map(first::plus)
}

fun shortName(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())

val WORKDAYS = (1..5).toSet()
val WEEKEND = setOf(6, 7)

fun daysText(context: Context, alarm: Alarm): String = when {
    alarm.repeatDays.isEmpty() -> context.getString(R.string.one_time)
    alarm.repeatDays.size == 7 -> context.getString(R.string.every_day)
    alarm.repeatDays == WORKDAYS -> context.getString(R.string.weekdays)
    alarm.repeatDays == WEEKEND -> context.getString(R.string.weekend)
    else -> weekDays().filter { it.value in alarm.repeatDays }.joinToString(" ", transform = ::shortName)
}
