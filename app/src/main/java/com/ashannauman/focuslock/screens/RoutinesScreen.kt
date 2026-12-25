package com.ashannauman.focuslock.screens

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.data.Routine
import com.ashannauman.focuslock.data.RoutineSchedule
import com.ashannauman.focuslock.routine.Routines
import com.ashannauman.focuslock.ui.kit.*
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun RoutinesScreen(
    onBackPress: () -> Unit,
    onCreateRoutine: () -> Unit,
    onEditRoutine: (Routine) -> Unit
) {
    val context = LocalContext.current
    var routines by remember { mutableStateOf(Routines.getAll()) }
    LifecycleResumeEffect(Unit) {
        routines = Routines.getAll()
        onPauseOrDispose { }
    }

    AppScreen(
        title = stringResource(R.string.routines),
        onBack = onBackPress,
        bottomRoom = 108.dp,
        floating = { FloatingAction(stringResource(R.string.create_routine), Icons.Rounded.Add, onCreateRoutine) }
    ) {
        item(key = "about") {
            Text(
                stringResource(R.string.routine_card_desc),
                Modifier
                    .riseIn(1)
                    .padding(start = 4.dp, bottom = 20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (routines.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    Icons.Rounded.CalendarMonth, stringResource(R.string.no_routines_yet),
                    stringResource(R.string.create_routine_text), Modifier.riseIn(2)
                )
            }
        }
        itemsIndexed(routines, key = { _, it -> it.id }) { index, routine ->
            RoutineCard(
                routine,
                onClick = { onEditRoutine(routine) },
                onToggle = {
                    Routines.toggle(routine.id, context)
                    routines = Routines.getAll()
                },
                modifier = Modifier
                    .animateItem(tween(260), settle(), tween(160))
                    .riseIn(2 + index)
            )
        }
    }
}

@Composable
private fun RoutineCard(routine: Routine, onClick: () -> Unit, onToggle: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .press(RoundedCornerShape(26.dp), onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowText(routine.name, formatSchedule(routine.schedule, context), Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .clip(CircleShape)
                    .toggleable(routine.isEnabled, role = Role.Switch) {
                        view.tick()
                        onToggle()
                    }
                    .semantics { contentDescription = routine.name }
                    .padding(6.dp)
            ) { Toggle(routine.isEnabled) }
        }
        val start = routine.schedule.time
        val end = routine.schedule.endTime
        if (routine.schedule.type != RoutineSchedule.ScheduleType.MANUAL && start != null && end != null) {
            DayBand(start, end, routine.isEnabled, Modifier.padding(top = 14.dp, end = 4.dp))
        }
    }
}

private val Workdays = setOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
)

private fun formatSchedule(schedule: RoutineSchedule, context: Context): String {
    val start = schedule.time
    val end = schedule.endTime
    val hours = when {
        start != null && end != null ->
            context.getString(R.string.schedule_from_to, clockTime(start, context), clockTime(end, context))

        start != null -> context.getString(R.string.schedule_at, clockTime(start, context))
        else -> ""
    }
    return when (schedule.type) {
        RoutineSchedule.ScheduleType.MANUAL -> context.getString(R.string.manual_activation)
        RoutineSchedule.ScheduleType.DAILY -> context.getString(R.string.daily) + hours
        RoutineSchedule.ScheduleType.WEEKLY -> when (schedule.daysOfWeek) {
            DayOfWeek.entries.toSet() -> context.getString(R.string.every_day)
            Workdays -> context.getString(R.string.weekdays)
            setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> context.getString(R.string.weekends)
            else -> schedule.daysOfWeek.sortedBy { it.value }
                .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
        } + hours
    }
}

/** A clock time in the form the phone is set to. */
fun clockTime(time: LocalTime, context: Context): String =
    time.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"))
