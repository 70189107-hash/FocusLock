package com.ashannauman.focuslock.ui.focusstats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.data.*
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.ui.tabular
import com.ashannauman.focuslock.util.FocusStats
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun fmt(timestamp: Long, pattern: String = "HH:mm"): String =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern))

private fun fmtDuration(millis: Long): String {
    val s = (millis % 60_000) / 1_000
    return when {
        millis >= 60_000 -> formatFocusDuration(millis)
        s > 0 -> "${s}s"
        else -> "< 1s"
    }
}

@Composable
fun FocusSessionDetailScreen(sessionId: String, onBackPressed: () -> Unit) {
    val session = remember(sessionId) { FocusStats.sessionById(sessionId) }
    if (session == null) {
        LaunchedEffect(Unit) { onBackPressed() }
        return
    }

    AppScreen(title = "Session Detail", onBack = onBackPressed) {
        item(key = "overview") { Overview(session) }
        itemsIndexed(session.phases, key = { i, _ -> i }) { index, phase ->
            Phase(phase, first = index == 0, last = index == session.phases.lastIndex, Modifier.riseIn(3 + index))
        }
    }
}

@Composable
private fun Overview(session: FocusSession) {
    Column {
        Row(Modifier.riseIn(1).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SessionRing(session, 84.dp)
            Spacer(Modifier.width(20.dp))
            Column {
                Text(formatFocusDuration(session.totalFocusTime), style = MaterialTheme.typography.displayMedium)
                Text(
                    (if (session.sessionType == SessionType.POMODORO) "Pomodoro" else "Simple") + " · " +
                            if (session.isCompleted) "Completed" else "Incomplete",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Panel(Modifier.riseIn(2).padding(top = 24.dp, bottom = 24.dp)) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Fact(fmt(session.startTimestamp, "MMM d"), fmt(session.startTimestamp), Modifier.weight(1f))
                if (session.endTimestamp > 0L) Fact("Ended", fmt(session.endTimestamp), Modifier.weight(1f))
                if (session.sessionType == SessionType.POMODORO)
                    Fact("Cycles", "${session.completedCycles}", Modifier.weight(1f))
                Fact("Blocked", "${session.totalBlockEvents}×", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge.tabular)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One stretch of the session, strung on a line that runs down through all of them. */
@Composable
private fun Phase(phase: PhaseEntry, first: Boolean, last: Boolean, modifier: Modifier) {
    val focus = phase.type == PhaseType.FOCUS
    val color = if (focus) LocalAppExtras.current.warm.top else MaterialTheme.colorScheme.primary
    val rail = MaterialTheme.colorScheme.outlineVariant
    Row(modifier.height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(30.dp)
                .fillMaxHeight()
                .drawBehind {
                    val x = 12.dp.toPx()
                    val y = 14.dp.toPx()
                    drawLine(
                        rail, Offset(x, if (first) y else 0f), Offset(x, if (last) y else size.height), 2.dp.toPx()
                    )
                    drawCircle(color, 7.dp.toPx(), Offset(x, y))
                }
        )
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (phase.type) {
                        PhaseType.FOCUS -> "Focus"
                        PhaseType.SHORT_BREAK -> "Short Break"
                        PhaseType.LONG_BREAK -> "Long Break"
                    },
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge
                )
                Text(fmtDuration(phase.actualDuration), style = MaterialTheme.typography.titleLarge.tabular)
            }
            Text(
                buildString {
                    append(fmt(phase.startTimestamp))
                    if (phase.endTimestamp > 0L) append(" – ${fmt(phase.endTimestamp)}")
                    append(" · Planned ${fmtDuration(phase.plannedDuration)}")
                    if (!phase.isCompleted) append(" · Incomplete")
                },
                style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (phase.blockEvents.isNotEmpty()) {
                val grouped = remember(phase.blockEvents) {
                    phase.blockEvents.groupBy { it.packageName }
                        .map { (pkg, events) -> pkg to events.sortedBy { it.timestamp } }
                        .sortedByDescending { it.second.size }
                }
                Panel(Modifier.padding(top = 12.dp)) {
                    grouped.forEach { (pkg, events) -> BlockedApp(pkg, events, phase) }
                }
            }
        }
    }
}

@Composable
private fun BlockedApp(packageName: String, events: List<BlockEvent>, phase: PhaseEntry) {
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 90f else 0f, settle(), label = "chevron")
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val mark = LocalAppExtras.current.warm.top
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .press(androidx.compose.foundation.shape.RoundedCornerShape(0.dp), depth = 1f) { open = !open }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName, size = 38.dp)
            Spacer(Modifier.width(14.dp))
            RowText(
                rememberAppLabel(packageName),
                if (events.size == 1) "1 attempt" else "${events.size} attempts",
                Modifier.weight(1f)
            )
            Icon(
                Icons.Rounded.ChevronRight, null,
                Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.outline
            )
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                // When, within this stretch, the app was reached for.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .drawBehind {
                            val h = 6.dp.toPx()
                            drawRoundRect(track, Offset(0f, (size.height - h) / 2), Size(size.width, h), CornerRadius(h))
                            val span = phase.actualDuration.coerceAtLeast(1L).toFloat()
                            events.forEach {
                                val at = ((it.timestamp - phase.startTimestamp) / span).coerceIn(0f, 1f)
                                drawRoundRect(
                                    mark, Offset((size.width - 4.dp.toPx()) * at, 0f),
                                    Size(4.dp.toPx(), size.height), CornerRadius(2.dp.toPx())
                                )
                            }
                        }
                )
                Text(
                    events.joinToString("   ") { fmt(it.timestamp, "HH:mm:ss") },
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall.tabular,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
