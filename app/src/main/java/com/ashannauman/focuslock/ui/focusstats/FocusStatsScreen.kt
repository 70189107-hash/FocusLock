package com.ashannauman.focuslock.ui.focusstats

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.data.FocusSession
import com.ashannauman.focuslock.data.SessionType
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.ui.tabular
import com.ashannauman.focuslock.util.FocusStats
import java.time.*
import java.time.format.DateTimeFormatter

enum class FocusRange { DAILY, WEEKLY, MONTHLY }

internal fun formatFocusDuration(millis: Long): String {
    val h = millis / 3_600_000
    val m = (millis % 3_600_000) / 60_000
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

private fun dayBounds(first: LocalDate, last: LocalDate): LongRange {
    val zone = ZoneId.systemDefault()
    return first.atStartOfDay(zone).toInstant().toEpochMilli()..
            last.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
}

@Composable
fun FocusStatsScreen(
    onBackPressed: () -> Unit,
    onSessionClick: (String) -> Unit
) {
    var range by rememberSaveable { mutableStateOf(FocusRange.WEEKLY) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val today = remember { LocalDate.now() }
    val allSessions by FocusStats.sessions.collectAsState()

    val chart = remember(range, offset, allSessions) {
        when (range) {
            FocusRange.WEEKLY -> FocusStats.weeklyChartData(offset)
            FocusRange.MONTHLY -> FocusStats.monthlyChartData(offset)
            FocusRange.DAILY -> emptyList()
        }
    }

    val sessions = remember(range, offset, selected, allSessions, today) {
        val pick = selected
        when {
            range == FocusRange.DAILY -> FocusStats.sessionsForDay(offset)
            pick == null && range == FocusRange.WEEKLY -> FocusStats.sessionsForWeek(offset)
            pick == null -> FocusStats.sessionsForMonth(offset)
            range == FocusRange.WEEKLY -> {
                val day = today.plusWeeks(offset.toLong()).with(DayOfWeek.MONDAY).plusDays(pick.toLong())
                val bounds = dayBounds(day, day)
                allSessions.filter { it.startTimestamp in bounds }
            }

            else -> {
                val month = YearMonth.from(today).plusMonths(offset.toLong())
                val first = month.atDay(1).plusDays(pick * 7L)
                val bounds = dayBounds(first, minOf(first.plusDays(6), month.atEndOfMonth()))
                allSessions.filter { it.startTimestamp in bounds }
            }
        }
    }

    val totalFocus = remember(sessions) { sessions.sumOf { it.totalFocusTime } }
    val totalBlocks = remember(sessions) { sessions.sumOf { it.totalBlockEvents } }

    val period = when {
        range == FocusRange.DAILY -> when (offset) {
            0 -> "Today"
            -1 -> "Yesterday"
            else -> today.plusDays(offset.toLong()).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
        }

        range == FocusRange.MONTHLY -> YearMonth.from(today).plusMonths(offset.toLong())
            .format(DateTimeFormatter.ofPattern("MMMM yyyy"))

        offset == 0 -> "This Week"
        offset == -1 -> "Last Week"
        else -> "Week of ${
            today.plusWeeks(offset.toLong()).with(DayOfWeek.MONDAY).format(DateTimeFormatter.ofPattern("MMM d"))
        }"
    }

    AppScreen(title = "Focus Stats", onBack = onBackPressed) {
        item(key = "range") {
            Segmented(
                listOf("Daily", "Weekly", "Monthly"), range.ordinal,
                {
                    range = FocusRange.entries[it]
                    offset = 0
                    selected = null
                },
                Modifier.riseIn(1)
            )
        }

        item(key = "total") {
            val total by animatedLong(totalFocus)
            Column(
                Modifier
                    .riseIn(2)
                    .padding(start = 4.dp, top = 24.dp, bottom = 18.dp)
            ) {
                Text(
                    selected?.let { chart.getOrNull(it)?.first } ?: period,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(formatFocusDuration(total), style = MaterialTheme.typography.displayLarge)
                Text(
                    buildString {
                        append(if (sessions.size == 1) "1 session" else "${sessions.size} sessions")
                        if (totalBlocks > 0) append(" · $totalBlocks blocked")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "chart") {
            Panel(Modifier.riseIn(3)) {
                Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = if (range == FocusRange.DAILY) 12.dp else 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(period, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        RoundButton(
                            Icons.Rounded.ChevronLeft, "Previous", { offset--; selected = null },
                            container = Color.Transparent
                        )
                        RoundButton(
                            Icons.Rounded.ChevronRight, "Next", { offset++; selected = null },
                            enabled = offset < 0, container = Color.Transparent
                        )
                    }
                    AnimatedVisibility(range != FocusRange.DAILY) {
                        if (chart.any { it.second > 0f }) {
                            MinuteBars(
                                values = chart.map { it.second },
                                labels = chart.map { it.first.take(6) },
                                format = { formatFocusDuration(it * 60_000L) },
                                modifier = Modifier.padding(top = 8.dp),
                                selected = selected,
                                onSelect = { selected = if (selected == it) null else it }
                            )
                        } else {
                            Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    if (range == FocusRange.MONTHLY) "No sessions this month" else "No sessions this week",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "gap") { Spacer(Modifier.height(20.dp)) }

        if (sessions.isEmpty()) {
            item(key = "empty") {
                EmptyState(Icons.Rounded.SelfImprovement, "No focus sessions yet", "Start a timer to begin tracking")
            }
        }
        itemsIndexed(sessions, key = { _, s -> s.id }) { index, session ->
            SessionRow(
                session, index, sessions.size, { onSessionClick(session.id) },
                Modifier
                    .animateItem(tween(300), settle(), tween(160))
                    .riseIn(4 + index)
            )
        }
    }
}

@Composable
private fun SessionRow(session: FocusSession, index: Int, count: Int, onClick: () -> Unit, modifier: Modifier) {
    val started = remember(session.startTimestamp) {
        Instant.ofEpochMilli(session.startTimestamp).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm · MMM d"))
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
            .press(rowShape(index, count), onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SessionRing(session, 48.dp)
        Spacer(Modifier.width(16.dp))
        RowText(
            started,
            buildString {
                append(formatFocusDuration(session.totalFocusTime) + " focused")
                if (session.sessionType == SessionType.POMODORO) append(" · ${session.completedCycles} cycles")
                if (session.totalBlockEvents > 0) append(" · ${session.totalBlockEvents}× blocked")
            },
            Modifier.weight(1f)
        )
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

/** How much of the planned time was kept. A full ring with a tick means finished. */
@Composable
fun SessionRing(session: FocusSession, size: Dp, modifier: Modifier = Modifier) {
    val ratio = remember(session) {
        val planned = session.phases.sumOf { it.plannedDuration }.takeIf { it > 0 } ?: 1L
        if (session.isCompleted) 1f else (session.totalFocusTime.toFloat() / planned).coerceIn(0f, 1f)
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val sweep by animateFloatAsState(if (shown) ratio else 0f, tween(1000, 160, Glide), label = "ring")
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val color = if (session.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width * 0.085f
            val box = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(w / 2, w / 2), box, style = strokeOf(w))
            if (sweep > 0f) drawArc(color, -90f, 360f * sweep, false, Offset(w / 2, w / 2), box, style = strokeOf(w))
        }
        Icon(
            if (session.isCompleted) Icons.Rounded.Check else Icons.Rounded.SelfImprovement,
            null, Modifier.size(size * 0.46f), tint = color
        )
    }
}
