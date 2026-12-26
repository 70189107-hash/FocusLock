package com.ashannauman.focuslock.ui.kit

import android.content.Context
import com.ashannauman.focuslock.R
import java.util.Locale

const val DAY_MINUTES = 24 * 60

/** The longest focus session: seven days. */
const val MAX_SESSION_MINUTES = 7 * DAY_MINUTES

/** Hours and minutes, for screen time and daily limits. */
fun shortDuration(context: Context, minutes: Int): String = when {
    minutes < 60 -> context.getString(R.string.minutes_short_format, minutes)
    minutes % 60 == 0 -> context.getString(R.string.hours_short_format, minutes / 60)
    else -> context.getString(R.string.hour_min_short_suffix, minutes / 60, minutes % 60)
}

/** Like [shortDuration], but counts whole days too. For focus sessions, which can last a week. */
fun sessionDuration(context: Context, minutes: Int): String {
    if (minutes < DAY_MINUTES) return shortDuration(context, minutes)
    val days = context.getString(R.string.days_short_format, minutes / DAY_MINUTES)
    val rest = minutes % DAY_MINUTES
    return if (rest == 0) days else "$days ${shortDuration(context, rest)}"
}

/** Whole minutes left, rounded up, so a countdown only reaches 0 when it is over. */
fun minutesLeft(millis: Long): Long = (millis + 59_999) / 60_000

/** The time left on a session: "6d 3h 20m", then "3:20:15", then "20:15". */
fun countdownText(context: Context, millis: Long): String =
    if (millis > DAY_MINUTES * 60_000L) sessionDuration(context, minutesLeft(millis).toInt())
    else clockText(millis)

fun clockText(millis: Long): String {
    val seconds = millis / 1000
    val hours = seconds / 3600
    return if (hours > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", hours, seconds / 60 % 60, seconds % 60)
    else String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
}

/**
 * What one turn of the dial and one press of its buttons mean.
 * [marks] is how many ticks the ring shows; every [major]th one is longer.
 */
enum class DialUnit(val turn: Int, val step: Int, val marks: Int, val major: Int) {
    MINUTES(60, 1, 60, 5),
    HOURS(DAY_MINUTES, 60, 24, 6),
    DAYS(MAX_SESSION_MINUTES, DAY_MINUTES, 7, 1);

    /**
     * Moves [steps] whole steps from [start]. One day after "1d 5h" is "2d 5h", but one day after
     * "30m" is a clean "1d": less than a step is where the dial happened to stand, not a choice.
     */
    fun move(start: Int, steps: Int, max: Int): Int = when {
        steps == 0 -> start
        start < step -> (steps * step).coerceIn(0, max)
        else -> (start + steps * step).coerceIn(0, max)
    }

    /** Where a drag that began at [start] and has reached [exact] puts the dial. */
    fun snap(start: Int, exact: Float, max: Int): Int = move(start, Math.round((exact - start) / step), max)
}
