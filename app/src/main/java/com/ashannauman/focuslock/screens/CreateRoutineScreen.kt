package com.ashannauman.focuslock.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.data.Routine
import com.ashannauman.focuslock.data.RoutineSchedule
import com.ashannauman.focuslock.routine.Routines
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.ui.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

private val LimitPresets = listOf(0, 5, 15, 30, 45, 60, 90)

@Composable
private fun limitText(minutes: Int): String =
    if (minutes == 0) stringResource(R.string.block_entirely) else shortDuration(LocalContext.current, minutes)

@Composable
fun CreateRoutineScreen(
    routineId: String?,
    onBackPressed: () -> Unit,
    onSaveComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val current = remember(routineId) { routineId?.let { Routines.get(it) } }
    var name by remember { mutableStateOf(current?.name ?: "") }
    var type by remember { mutableStateOf(current?.schedule?.type ?: RoutineSchedule.ScheduleType.WEEKLY) }
    var start by remember { mutableStateOf(current?.schedule?.time ?: LocalTime.of(9, 0)) }
    var end by remember { mutableStateOf(current?.schedule?.endTime ?: LocalTime.of(17, 0)) }
    var days by remember { mutableStateOf(current?.schedule?.daysOfWeek ?: emptySet()) }
    var limits by remember { mutableStateOf(current?.limits ?: emptyList()) }
    var groups by remember { mutableStateOf(current?.groups ?: emptyList()) }

    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var addingApp by remember { mutableStateOf(false) }
    var editingLimit by remember { mutableStateOf<Routine.AppLimit?>(null) }
    var groupSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<Routine.AppGroup?>(null) }
    var deleting by remember { mutableStateOf(false) }

    val order = listOf(
        RoutineSchedule.ScheduleType.MANUAL, RoutineSchedule.ScheduleType.DAILY, RoutineSchedule.ScheduleType.WEEKLY
    )

    AppScreen(
        title = stringResource(if (current != null) R.string.edit_routine else R.string.create_routine),
        onBack = onBackPressed,
        actions = {
            if (current != null) {
                RoundButton(
                    Icons.Rounded.DeleteOutline, stringResource(R.string.delete_routine), { deleting = true },
                    content = MaterialTheme.colorScheme.error
                )
            }
        },
        floating = {
            SnackbarHost(
                snackbar,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
            )
        }
    ) {
        item(key = "name") {
            PlainField(name, { name = it }, stringResource(R.string.routine_name), Modifier.riseIn(1).fillMaxWidth())
        }
        item(key = "schedule") {
            Column(Modifier.riseIn(2)) {
                SectionLabel(stringResource(R.string.schedule))
                Segmented(
                    listOf(
                        stringResource(R.string.manual), stringResource(R.string.daily), stringResource(R.string.weekly)
                    ),
                    order.indexOf(type), { type = order[it] }
                )
                AnimatedVisibility(
                    type != RoutineSchedule.ScheduleType.MANUAL,
                    enter = expandVertically(settle()) + fadeIn(), exit = shrinkVertically(settle()) + fadeOut()
                ) {
                    Panel(Modifier.padding(top = 14.dp)) {
                        Row(Modifier.padding(start = 10.dp, end = 10.dp, top = 10.dp)) {
                            TimeCell(stringResource(R.string.start_time), start, Modifier.weight(1f)) { pickingStart = true }
                            TimeCell(stringResource(R.string.end_time), end, Modifier.weight(1f)) { pickingEnd = true }
                        }
                        DayBand(start, end, true, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp))
                        AnimatedVisibility(type == RoutineSchedule.ScheduleType.WEEKLY) {
                            DayPicker(days, { days = it }, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 18.dp))
                        }
                    }
                }
            }
        }
        item(key = "appsHead") {
            SectionHead(
                stringResource(R.string.app_limits), stringResource(R.string.add_app), Modifier.riseIn(3)
            ) { addingApp = true }
        }
        if (limits.isEmpty()) {
            item(key = "noApps") {
                Hint(stringResource(R.string.no_app_limits_desc), Modifier.riseIn(3).animateItem())
            }
        }
        itemsIndexed(limits, key = { _, it -> "app_" + it.packageName }) { index, limit ->
            EditableRow(
                index, limits.size, rememberAppLabel(limit.packageName), limitText(limit.limitMinutes),
                stringResource(R.string.remove_app_limit),
                leading = { AppIcon(limit.packageName) },
                onClick = { editingLimit = limit },
                onRemove = { limits = limits.filter { it.packageName != limit.packageName } },
                modifier = Modifier.animateItem(tween(260), settle(), tween(160))
            )
        }
        item(key = "groupsHead") {
            SectionHead(
                stringResource(R.string.app_groups), stringResource(R.string.add_group), Modifier.riseIn(4)
            ) {
                editingGroup = null
                groupSheet = true
            }
        }
        if (groups.isEmpty()) {
            item(key = "noGroups") {
                Hint(stringResource(R.string.no_app_groups_desc), Modifier.riseIn(4).animateItem())
            }
        }
        itemsIndexed(groups, key = { _, it -> "group_" + it.id }) { index, group ->
            val shared = group.type == Routine.AppGroup.GroupType.SHARED
            val count = pluralStringResource(R.plurals.apps_count, group.packageNames.size, group.packageNames.size)
            EditableRow(
                index, groups.size, group.name,
                stringResource(if (shared) R.string.shared_type_label else R.string.individual_type_label) + " · " + count +
                        if (shared) stringResource(
                            R.string.shared_limit_suffix, shortDuration(context, group.sharedLimitMinutes)
                        ) else stringResource(R.string.individual_limits_suffix),
                stringResource(R.string.remove_group),
                leading = { IconBadge(Icons.Rounded.Layers) },
                onClick = {
                    editingGroup = group
                    groupSheet = true
                },
                onRemove = { groups = groups.filter { it.id != group.id } },
                modifier = Modifier.animateItem(tween(260), settle(), tween(160))
            )
        }
        item(key = "save") {
            PrimaryButton(
                stringResource(R.string.save_routine),
                {
                    val saved = saveRoutine(context, current, name, type, start, end, days, limits, groups) { message ->
                        scope.launch { snackbar.showSnackbar(message) }
                    }
                    if (saved) onSaveComplete()
                },
                Modifier.riseIn(5).padding(top = 28.dp)
            )
        }
    }

    if (pickingStart) TimeDialog(stringResource(R.string.start_time), start, { start = it }) { pickingStart = false }
    if (pickingEnd) TimeDialog(stringResource(R.string.end_time), end, { end = it }) { pickingEnd = false }

    if (addingApp) {
        AddAppSheet({ addingApp = false }) { packageName, minutes ->
            limits = limits.filter { it.packageName != packageName } + Routine.AppLimit(packageName, minutes)
            addingApp = false
        }
    }
    editingLimit?.let { limit ->
        AppSheet({ editingLimit = null }) {
            LimitForm(limit.packageName, limit.limitMinutes) { minutes ->
                limits = limits.map { if (it.packageName == limit.packageName) it.copy(limitMinutes = minutes) else it }
                editingLimit = null
            }
        }
    }
    if (groupSheet) {
        GroupSheet(editingGroup, { groupSheet = false }) { group ->
            groups = if (groups.any { it.id == group.id }) groups.map { if (it.id == group.id) group else it }
            else groups + group
            groupSheet = false
        }
    }
    if (deleting && current != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(stringResource(R.string.delete_routine)) },
            text = { Text(stringResource(R.string.delete_routine_confirmation, current.name)) },
            confirmButton = {
                TextButton({
                    Routines.delete(current.id, context)
                    onSaveComplete()
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun SectionHead(title: String, action: String, modifier: Modifier, onAdd: () -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(title, Modifier.weight(1f))
        QuietButton(action, onAdd, Modifier.padding(top = 10.dp), icon = Icons.Rounded.Add)
    }
}

@Composable
private fun Hint(text: String, modifier: Modifier) {
    Text(
        text,
        modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun EditableRow(
    index: Int,
    count: Int,
    title: String,
    subtitle: String,
    removeLabel: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
            .press(rowShape(index, count), onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(Modifier.width(16.dp))
        RowText(title, subtitle, Modifier.weight(1f))
        RoundButton(
            Icons.Rounded.Close, removeLabel, onRemove,
            container = Color.Transparent, content = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimeCell(label: String, time: LocalTime, modifier: Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier
            .press(RoundedCornerShape(18.dp), onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            label.trimEnd(':', '：', ' '),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(clockTime(time, context), style = MaterialTheme.typography.headlineSmall.tabular)
    }
}

@Composable
private fun DayPicker(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, modifier: Modifier) {
    val view = LocalView.current
    val hint = stringResource(R.string.select_days)
    Row(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = hint },
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        DayOfWeek.entries.forEach { day ->
            val on = day in days
            val lift by animateFloatAsState(if (on) 1f else 0.9f, playful(), label = "day")
            val fill by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh, label = "dayFill"
            )
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .padding(2.dp)
                    .graphicsLayer {
                        scaleX = lift
                        scaleY = lift
                    }
                    .clip(CircleShape)
                    .background(fill)
                    .toggleable(on, role = Role.Checkbox) {
                        view.tick()
                        onChange(if (on) days - day else days + day)
                    }
                    .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault()) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, time: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state = rememberTimePickerState(time.hour, time.minute, android.text.format.DateFormat.is24HourFormat(context))
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(title.trimEnd(':', '：', ' ')) },
        text = { TimePicker(state) },
        confirmButton = {
            TextButton({
                onPick(LocalTime.of(state.hour, state.minute))
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

// Choosing apps

@Composable
private fun rememberApps(): List<Pair<String, String>>? {
    val context = LocalContext.current
    val apps by produceState<List<Pair<String, String>>?>(null) {
        value = withContext(Dispatchers.IO) { loadAccessibleApps(context) }
    }
    return apps
}

/** With [selected], rows are ticked on and off; without it, one tap picks. */
@Composable
private fun AppPicker(apps: List<Pair<String, String>>?, selected: Set<String>?, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) { apps?.filter { it.second.contains(query.trim(), ignoreCase = true) } }
    SearchField(query, { query = it })
    Spacer(Modifier.height(12.dp))
    Box(Modifier.fillMaxWidth().fillMaxHeight(0.62f)) {
        when {
            shown == null -> LoadingRows(6)
            shown.isEmpty() -> EmptyState(
                Icons.Rounded.SearchOff,
                stringResource(if (query.isBlank()) R.string.no_apps_found else R.string.no_apps_match), null
            )

            else -> LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(shown, key = { _, it -> it.first }) { _, (packageName, label) ->
                    Row(
                        Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .press(RoundedCornerShape(18.dp)) { onPick(packageName) }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(packageName, size = 42.dp)
                        Spacer(Modifier.width(16.dp))
                        Text(
                            label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (selected != null) Tick(packageName in selected)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String, onBack: (() -> Unit)? = null) {
    Row(Modifier.padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
            Spacer(Modifier.width(12.dp))
        }
        Text(text, style = MaterialTheme.typography.headlineSmall)
    }
}

private fun <T : Comparable<T>> AnimatedContentTransitionScope<T>.step(): ContentTransform {
    val side = if (targetState > initialState) 1 else -1
    return (slideInHorizontally(tween(420, easing = Glide)) { it / 4 * side } + fadeIn(tween(260, 60))) togetherWith
            (slideOutHorizontally(tween(420, easing = Glide)) { -it / 4 * side } + fadeOut(tween(140)))
}

@Composable
private fun AddAppSheet(onDismiss: () -> Unit, onAdd: (String, Int) -> Unit) {
    val apps = rememberApps()
    var picked by remember { mutableStateOf<String?>(null) }
    var last by remember { mutableStateOf("") }
    AppSheet(onDismiss) {
        AnimatedContent(if (picked == null) 0 else 1, transitionSpec = { step() }, label = "addApp") { step ->
            Column {
                if (step == 0) {
                    SheetTitle(stringResource(R.string.select_app))
                    AppPicker(apps, null) {
                        last = it
                        picked = it
                    }
                } else LimitForm(last, 15, onBack = { picked = null }) { onAdd(last, it) }
            }
        }
    }
}

@Composable
private fun LimitForm(packageName: String, initial: Int, onBack: (() -> Unit)? = null, onConfirm: (Int) -> Unit) {
    var minutes by remember(packageName) { mutableIntStateOf(initial) }
    Column {
        Row(Modifier.padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
                Spacer(Modifier.width(12.dp))
            }
            AppIcon(packageName, size = 48.dp)
            Spacer(Modifier.width(16.dp))
            Text(
                stringResource(R.string.set_limit_for, rememberAppLabel(packageName)),
                style = MaterialTheme.typography.titleLarge
            )
        }
        LimitStepper(minutes, { minutes = it }, LimitPresets, stringResource(R.string.block_entirely))
        Spacer(Modifier.height(24.dp))
        PrimaryButton(stringResource(R.string.set_limit), { onConfirm(minutes) })
    }
}

// Groups: name and kind, then apps, then (for individual limits) a limit for each

@Composable
private fun GroupSheet(initial: Routine.AppGroup?, onDismiss: () -> Unit, onSave: (Routine.AppGroup) -> Unit) {
    val context = LocalContext.current
    val apps = rememberApps()
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: Routine.AppGroup.GroupType.SHARED) }
    var shared by remember { mutableIntStateOf(initial?.sharedLimitMinutes ?: 30) }
    var picked by remember { mutableStateOf(initial?.packageNames?.toSet() ?: emptySet()) }
    var each by remember { mutableStateOf(initial?.individualLimits ?: emptyMap()) }
    var editing by remember { mutableStateOf<String?>(null) }
    val isShared = type == Routine.AppGroup.GroupType.SHARED
    val finish = stringResource(if (initial == null) R.string.create_group else R.string.save)

    fun save() = onSave(
        Routine.AppGroup(
            id = initial?.id ?: UUID.randomUUID().toString(),
            name = name,
            type = type,
            packageNames = picked.toList(),
            sharedLimitMinutes = if (isShared) shared else 0,
            individualLimits = if (isShared) emptyMap() else each
        )
    )

    AppSheet(onDismiss) {
        AnimatedContent(step, transitionSpec = { step() }, label = "group") { page ->
            Column {
                when (page) {
                    0 -> {
                        SheetTitle(stringResource(if (initial == null) R.string.create_group else R.string.edit_group))
                        PlainField(name, { name = it }, stringResource(R.string.group_name), Modifier.fillMaxWidth())
                        Spacer(Modifier.height(16.dp))
                        Segmented(
                            listOf(stringResource(R.string.shared_limit), stringResource(R.string.individual_limits)),
                            if (isShared) 0 else 1,
                            {
                                type = if (it == 0) Routine.AppGroup.GroupType.SHARED
                                else Routine.AppGroup.GroupType.INDIVIDUAL
                            }
                        )
                        Text(
                            stringResource(if (isShared) R.string.shared_limit_desc else R.string.individual_limit_desc),
                            Modifier.padding(horizontal = 6.dp, vertical = 14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AnimatedVisibility(isShared) { LimitStepper(shared, { shared = it }, LimitPresets) }
                        Spacer(Modifier.height(24.dp))
                        PrimaryButton(stringResource(R.string.select_apps_label), { step = 1 }, enabled = name.isNotBlank())
                    }

                    1 -> {
                        SheetTitle(stringResource(R.string.select_apps_label)) { step = 0 }
                        AppPicker(apps, picked) { picked = if (it in picked) picked - it else picked + it }
                        Text(
                            pluralStringResource(R.plurals.apps_selected_count, picked.size, picked.size),
                            Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PrimaryButton(
                            if (isShared) finish else stringResource(R.string.set_limits_label),
                            {
                                if (isShared) save() else {
                                    each = picked.associateWith { each[it] ?: 30 }
                                    step = 2
                                }
                            },
                            enabled = picked.isNotEmpty()
                        )
                    }

                    else -> {
                        SheetTitle(stringResource(R.string.set_limits_label)) { step = 1 }
                        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.62f)) {
                            itemsIndexed(picked.toList(), key = { _, it -> it }) { _, packageName ->
                                val open = editing == packageName
                                Column(Modifier.animateItem()) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .press(RoundedCornerShape(18.dp)) { editing = if (open) null else packageName }
                                            .padding(horizontal = 6.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppIcon(packageName, size = 42.dp)
                                        Spacer(Modifier.width(16.dp))
                                        Text(
                                            rememberAppLabel(packageName), Modifier.weight(1f),
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            shortDuration(context, each[packageName] ?: 30),
                                            style = MaterialTheme.typography.titleMedium.tabular,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    AnimatedVisibility(open) {
                                        Box(Modifier.padding(bottom = 14.dp)) {
                                            LimitStepper(
                                                each[packageName] ?: 30, { each = each + (packageName to it) }, LimitPresets
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(finish, { save() })
                    }
                }
            }
        }
    }
}

private fun loadAccessibleApps(context: android.content.Context): List<Pair<String, String>> {
    val pm = context.packageManager

    val launcherPackages = pm.queryIntentActivities(
        android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER),
        0
    ).map { it.activityInfo.packageName }.toSet()

    val overlayPackages = pm.getInstalledPackages(android.content.pm.PackageManager.GET_PERMISSIONS)
        .filter { pkgInfo ->
            pkgInfo.requestedPermissions?.contains(android.Manifest.permission.SYSTEM_ALERT_WINDOW) == true
        }
        .map { it.packageName }
        .toSet()

    val accessible = launcherPackages + overlayPackages

    return pm.getInstalledApplications(0)
        .filter { it.packageName != context.packageName }
        .filter { it.packageName in accessible }
        .map { it.packageName to it.loadLabel(pm).toString() }
        .sortedBy { it.second.lowercase() }
}

private fun saveRoutine(
    context: android.content.Context,
    currentRoutine: Routine?,
    name: String,
    scheduleType: RoutineSchedule.ScheduleType,
    selectedTime: LocalTime,
    selectedEndTime: LocalTime,
    selectedDays: Set<DayOfWeek>,
    appLimits: List<Routine.AppLimit>,
    appGroups: List<Routine.AppGroup>,
    onError: (String) -> Unit
): Boolean {
    if (name.trim().isEmpty()) {
        onError(context.getString(R.string.enter_routine_name_error))
        return false
    }

    val schedule = RoutineSchedule(
        type = scheduleType,
        timeHour = if (scheduleType != RoutineSchedule.ScheduleType.MANUAL) selectedTime.hour else null,
        timeMinute = if (scheduleType != RoutineSchedule.ScheduleType.MANUAL) selectedTime.minute else null,
        endTimeHour = if (scheduleType != RoutineSchedule.ScheduleType.MANUAL) selectedEndTime.hour else null,
        endTimeMinute = if (scheduleType != RoutineSchedule.ScheduleType.MANUAL) selectedEndTime.minute else null,
        daysOfWeek = if (scheduleType == RoutineSchedule.ScheduleType.WEEKLY) selectedDays else emptySet()
    )

    if (scheduleType == RoutineSchedule.ScheduleType.WEEKLY && schedule.daysOfWeek.isEmpty()) {
        onError("Please select at least one day")
        return false
    }

    val routine = Routine(
        id = currentRoutine?.id ?: UUID.randomUUID().toString(),
        name = name.trim(),
        isEnabled = currentRoutine?.isEnabled ?: true,
        schedule = schedule,
        limits = appLimits,
        groups = appGroups
    )

    Routines.save(routine, context)
    return true
}
