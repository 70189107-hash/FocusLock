package com.ashannauman.focuslock.timer

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.navigation.Screen
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.ui.tabular
import com.ashannauman.focuslock.util.prefs
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

sealed interface TimerConfig {
    data class Simple(val minutes: Int, val strictMode: Boolean): TimerConfig
    data class Pomodoro(
        val focusMinutes: Int,
        val shortBreakMinutes: Int,
        val longBreakMinutes: Int,
        val cycles: Int,
        val strictMode: Boolean
    ): TimerConfig
}

@Composable
fun phaseLabel(phase: String): String = stringResource(
    when (phase) {
        "SHORT_BREAK" -> R.string.short_break_label
        "LONG_BREAK" -> R.string.long_break_label
        else -> R.string.focus_label
    }
)

/** How much of the current stretch is still ahead, from 1 down to 0. */
fun TimerSessionState.remainingShare(): Float {
    val config = TimerStateManager.getPomodoroConfig()
    val total = when {
        !isPomodoroMode || config == null -> prefs.getLong("focus_time", 0L)
        pomodoroPhase == PomodoroPhase.SHORT_BREAK -> config.shortBreakDuration
        pomodoroPhase == PomodoroPhase.LONG_BREAK -> config.longBreakDuration
        else -> config.focusDuration
    }
    if (total <= 0L) return 1f
    return (timeRemaining.toFloat() / total).coerceIn(0f, 1f)
}

private enum class Stage { SETUP, RUNNING, DONE }

@Composable
fun TimerContent(
    navController: NavController,
    isTimerRunning: Boolean,
    isPaused: Boolean,
    currentTimeLeft: String,
    currentTimerState: String,
    isStrictMode: Boolean,
    onStartTimer: (TimerConfig) -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    onRestartTimer: () -> Unit
) {
    val state by TimerStateManager.state.collectAsState()
    val active = isTimerRunning || isPaused
    var stage by remember { mutableStateOf(if (active) Stage.RUNNING else Stage.SETUP) }
    var cancelled by remember { mutableStateOf(false) }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val plan = rememberPlan()
    val list = rememberLazyListState()
    var confirming by remember { mutableStateOf(false) }

    if (confirming) LongStrictDialog(plan.minutes, { onStartTimer(plan.config(mode)) }) { confirming = false }

    LaunchedEffect(stage) { list.scrollToItem(0) }
    LaunchedEffect(active) {
        if (active) {
            cancelled = false
            stage = Stage.RUNNING
        } else if (stage == Stage.RUNNING) {
            // Reaching the end earns a moment; cancelling goes straight back.
            if (!cancelled && prefs.getBoolean("pomodoro_mode", false).not()) {
                stage = Stage.DONE
                delay(4200)
            }
            stage = Stage.SETUP
        }
    }

    AppScreen(
        title = stringResource(R.string.focus_mode_title),
        state = list,
        bottomRoom = if (stage == Stage.SETUP) NavBarRoom + 78.dp else NavBarRoom,
        floating = {
            AnimatedVisibility(
                stage == Stage.SETUP,
                Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(300, 200)) + slideInVertically(settle()) { it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(260)) { it / 2 }
            ) {
                val background = MaterialTheme.colorScheme.background
                PrimaryButton(
                    text = stringResource(if (mode == 0) R.string.start else R.string.start_pomodoro),
                    onClick = {
                        // A day or more without a way out deserves a second look.
                        if (mode == 0 && plan.strict && plan.minutes >= DAY_MINUTES) confirming = true
                        else onStartTimer(plan.config(mode))
                    },
                    modifier = Modifier
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.4f to background))
                        .navigationBarsPadding()
                        .padding(start = ScreenMargin, end = ScreenMargin, top = 26.dp, bottom = 92.dp)
                        .riseIn(5),
                    icon = Icons.Rounded.Lock,
                    enabled = mode == 1 || plan.minutes > 0
                )
            }
        },
        actions = {
            RoundButton(
                Icons.Rounded.Insights, "Focus Stats",
                { navController.navigate(Screen.FocusStats) }
            )
        }
    ) {
        item(key = "body") {
            AnimatedContent(
                stage,
                transitionSpec = {
                    (fadeIn(tween(420, 140)) + scaleIn(tween(620, 80, Glide), 0.92f)) togetherWith
                            (fadeOut(tween(200)) + scaleOut(tween(300), 1.05f)) using SizeTransform(false)
                },
                contentAlignment = Alignment.TopCenter,
                label = "stage"
            ) { now ->
                when (now) {
                    Stage.SETUP -> Setup(plan, mode) { mode = it }
                    Stage.RUNNING -> Running(
                        state = state,
                        timeLeft = currentTimeLeft,
                        phase = currentTimerState,
                        isPaused = isPaused,
                        isStrictMode = isStrictMode,
                        onPause = onPauseTimer,
                        onResume = onResumeTimer,
                        onCancel = {
                            cancelled = true
                            onCancelTimer()
                        },
                        onRestart = onRestartTimer
                    )

                    Stage.DONE -> Done()
                }
            }
        }
    }
}

// Setting a session up

/** Remembers how long the last plain session was, for the dial and for the slider on Home. */
const val LAST_MINUTES = "last_minutes"
const val DEFAULT_MINUTES = 30

private class Plan(
    minutes: MutableIntState, strict: MutableState<Boolean>, focus: MutableIntState,
    shortBreak: MutableIntState, longBreak: MutableIntState, cycles: MutableIntState
) {
    var minutes by minutes
    var strict by strict
    var focus by focus
    var shortBreak by shortBreak
    var longBreak by longBreak
    var cycles by cycles

    fun config(mode: Int): TimerConfig =
        if (mode == 0) TimerConfig.Simple(minutes, strict)
        else TimerConfig.Pomodoro(focus, shortBreak, longBreak, cycles, strict)
}

@Composable
private fun rememberPlan(): Plan {
    val minutes = rememberSaveable { mutableIntStateOf(prefs.getInt(LAST_MINUTES, DEFAULT_MINUTES)) }
    val strict = rememberSaveable { mutableStateOf(false) }
    val focus = rememberSaveable { mutableIntStateOf(prefs.getInt("pomodoro_focus_minutes", 25)) }
    val shortBreak = rememberSaveable { mutableIntStateOf(prefs.getInt("pomodoro_short_break_minutes", 5)) }
    val longBreak = rememberSaveable { mutableIntStateOf(prefs.getInt("pomodoro_long_break_minutes", 15)) }
    val cycles = rememberSaveable { mutableIntStateOf(prefs.getInt("pomodoro_cycles", 4)) }
    return remember { Plan(minutes, strict, focus, shortBreak, longBreak, cycles) }
}

@Composable
private fun Setup(plan: Plan, mode: Int, onMode: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Segmented(
            listOf(stringResource(R.string.timer_tab), stringResource(R.string.pomodoro_tab)),
            mode, onMode, Modifier.riseIn(1)
        )
        Spacer(Modifier.height(24.dp))
        AnimatedContent(
            mode,
            Modifier.riseIn(2),
            transitionSpec = {
                val side = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(460, easing = Glide)) { it / 5 * side } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(460, easing = Glide)) { -it / 5 * side } + fadeOut(tween(160))) using
                        SizeTransform(false)
            },
            label = "mode"
        ) { current ->
            if (current == 0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    var unit by rememberSaveable { mutableStateOf(DialUnit.MINUTES) }
                    DurationDial(
                        plan.minutes, { plan.minutes = it }, Modifier.fillMaxWidth(),
                        max = MAX_SESSION_MINUTES, unit = unit
                    )
                    Spacer(Modifier.height(20.dp))
                    Segmented(
                        listOf(
                            stringResource(R.string.minutes),
                            stringResource(R.string.hours),
                            stringResource(R.string.days)
                        ),
                        unit.ordinal, { unit = DialUnit.entries[it] }
                    )
                    Spacer(Modifier.height(16.dp))
                    Presets(
                        listOf(5, 15, 30, 60, 90, 120, 180, 360, 720, DAY_MINUTES, 3 * DAY_MINUTES, MAX_SESSION_MINUTES),
                        plan.minutes
                    ) { plan.minutes = it }
                }
            } else {
                Panel {
                    SessionStrip(plan.focus, plan.shortBreak, plan.longBreak, plan.cycles)
                    CounterRow(stringResource(R.string.focus_label), plan.focus, 1..120, true) { plan.focus = it }
                    CounterRow(stringResource(R.string.short_break_label), plan.shortBreak, 1..30, true) { plan.shortBreak = it }
                    CounterRow(stringResource(R.string.long_break_label), plan.longBreak, 1..60, true) { plan.longBreak = it }
                    CounterRow(stringResource(R.string.cycles_label), plan.cycles, 1..10, false) { plan.cycles = it }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        StrictRow(plan.strict, { plan.strict = it }, Modifier.riseIn(4))
    }
}

@Composable
private fun LongStrictDialog(minutes: Int, onStart: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.strict_long_title, sessionDuration(LocalContext.current, minutes))) },
        text = { Text(stringResource(R.string.strict_long_warning)) },
        confirmButton = {
            TextButton({
                onDismiss()
                onStart()
            }) { Text(stringResource(R.string.start)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun Presets(options: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier
            .clip(CircleShape)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            Choice(sessionDuration(context, option), selected == option, { onPick(option) })
        }
    }
}

@Composable
fun CounterRow(label: String, value: Int, range: IntRange, isMinutes: Boolean, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(value)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleMedium)
        StepButton(false, "$label: ${stringResource(R.string.decrease)}", value > range.first, {
            if (current > range.first) onChange(current - 1)
        })
        Box(Modifier.widthIn(min = 76.dp), contentAlignment = Alignment.Center) {
            RollingText(
                if (isMinutes) shortDuration(context, value) else value.toString(),
                MaterialTheme.typography.titleLarge
            )
        }
        StepButton(true, "$label: ${stringResource(R.string.increase)}", value < range.last, {
            if (current < range.last) onChange(current + 1)
        })
    }
}

/** The whole plan to scale: focus stretches with the breaks between them, and when it ends. */
@Composable
private fun SessionStrip(focus: Int, shortBreak: Int, longBreak: Int, cycles: Int) {
    val f by animateFloatAsState(focus.toFloat(), settle(), label = "f")
    val s by animateFloatAsState(shortBreak.toFloat(), settle(), label = "s")
    val l by animateFloatAsState(longBreak.toFloat(), settle(), label = "l")
    val c by animateFloatAsState(cycles.toFloat(), settle(), label = "c")
    val total = cycles * focus + (cycles - 1) * shortBreak + longBreak
    val warm = LocalAppExtras.current.warm.top
    val calm = MaterialTheme.colorScheme.primary
    val clock = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val now = remember(total) { LocalTime.now() }

    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            val whole = kotlin.math.ceil(c).toInt().coerceAtLeast(1)
            val gap = 2.dp.toPx()
            val sum = c * f + (c - 1f).coerceAtLeast(0f) * s + l
            val unit = (size.width - gap * (whole * 2 - 1)) / sum.coerceAtLeast(1f)
            var x = 0f
            fun block(minutes: Float, isFocus: Boolean) {
                val w = (minutes * unit).coerceAtLeast(2.dp.toPx())
                val h = if (isFocus) size.height else size.height * 0.5f
                drawRoundRect(
                    if (isFocus) warm else calm, Offset(x, size.height - h), Size(w, h),
                    CornerRadius(minOf(5.dp.toPx(), w / 2))
                )
                x += w + gap
            }
            for (i in 0 until whole) {
                val part = (c - i).coerceIn(0f, 1f)
                block(f * part, true)
                block(if (i == whole - 1) l else s * part, false)
            }
        }
        Row(Modifier.padding(top = 8.dp)) {
            Text(
                now.format(clock), Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                now.plusMinutes(total.toLong()).format(clock),
                style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StrictRow(strict: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val shut by animateFloatAsState(if (strict) 1f else 0f, playful(), label = "strict")
    val rest = MaterialTheme.colorScheme.primaryContainer
    val on = MaterialTheme.colorScheme.tertiaryContainer
    val restInk = MaterialTheme.colorScheme.onPrimaryContainer
    val onInk = MaterialTheme.colorScheme.onTertiaryContainer
    Panel(modifier) {
        ToggleRow(
            title = stringResource(if (strict) R.string.strict_mode else R.string.flexible_mode),
            subtitle = stringResource(if (strict) R.string.no_pausing_allowed else R.string.pause_resume_anytime),
            checked = strict,
            onChange = onChange,
            leading = {
                Canvas(Modifier.size(44.dp)) {
                    val p = shut.coerceIn(0f, 1f)
                    drawCircle(lerp(rest, on, p))
                    val unit = size.width / 24f * 0.56f
                    drawContext.canvas.save()
                    drawContext.canvas.translate(size.width / 2 - 12 * unit, size.height / 2 - 12 * unit)
                    padlock(unit, p, lerp(restInk, onInk, p))
                    drawContext.canvas.restore()
                }
            }
        )
    }
}

// While it runs

@Composable
private fun Running(
    state: TimerSessionState,
    timeLeft: String,
    phase: String,
    isPaused: Boolean,
    isStrictMode: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRestart: () -> Unit
) {
    val extras = LocalAppExtras.current
    val onBreak = phase == "SHORT_BREAK" || phase == "LONG_BREAK"
    val fill = remember { Animatable(0f) }
    val stir = remember { Animatable(1f) }
    val share = state.remainingShare()
    LaunchedEffect(share) {
        // Pour in on arrival, then follow the clock down.
        if (fill.value == 0f) fill.animateTo(share, tween(1700, easing = Glide))
        else fill.animateTo(share, tween(980, easing = LinearEasing))
    }
    LaunchedEffect(isPaused, phase) {
        stir.snapTo(1f)
        stir.animateTo(0f, tween(2600, easing = Glide))
    }

    // The sphere takes the height that the title, the buttons and the tab bar leave over.
    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val below = 360.dp + (if (state.isPomodoroMode) 30.dp else 0.dp) +
            (if (isStrictMode && (isPaused || state.isPomodoroMode) || onBreak) 36.dp else 0.dp)
    val orb by animateDpAsState((window - below).coerceIn(190.dp, 380.dp), settle(), label = "orb")
    val digits = (orb / 288.dp).coerceAtMost(1f)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LiquidOrb(
            level = { fill.value },
            liquid = if (onBreak) extras.calm else extras.warm,
            turbulence = { stir.value * 0.7f },
            modifier = Modifier
                .widthIn(max = orb)
                .fillMaxWidth()
                .aspectRatio(1f)
        ) { color ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(
                    if (isPaused) stringResource(R.string.paused_status) else phaseLabel(phase),
                    transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(160)) },
                    label = "phase"
                ) { Text(it, style = MaterialTheme.typography.titleLarge, color = color) }
                RollingText(
                    timeLeft,
                    MaterialTheme.typography.displayLarge.copy(
                        fontSize = (if (timeLeft.length > 8) 38.sp else if (timeLeft.length > 5) 54.sp else 70.sp) * digits,
                        lineHeight = 78.sp * digits
                    ),
                    color = color,
                    downwards = true
                )
            }
        }

        if (state.isPomodoroMode) {
            CycleDots(state.currentCycle, state.totalCycles, onBreak)
            Text(
                stringResource(R.string.cycle_count, state.currentCycle, state.totalCycles),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelMedium.tabular,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val note = when {
            onBreak && !isPaused -> stringResource(R.string.take_a_break_message)
            isStrictMode -> stringResource(R.string.strict_mode)
            else -> null
        }
        if (note != null) {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isStrictMode && !onBreak) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    note, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        if (!isStrictMode || isPaused) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                if (!isStrictMode) {
                    RoundButton(Icons.Rounded.Close, stringResource(R.string.cancel), onCancel, size = 60.dp)
                }
                PlayPause(isPaused, onBreak) { if (isPaused) onResume() else onPause() }
                if (!isStrictMode) {
                    RoundButton(Icons.Rounded.Replay, stringResource(R.string.reset), onRestart, size = 60.dp)
                }
            }
        } else {
            Text(
                stringResource(R.string.no_interruptions_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The two bars of "pause" fold into the triangle of "play". */
@Composable
private fun PlayPause(isPaused: Boolean, onBreak: Boolean, onClick: () -> Unit) {
    val view = LocalView.current
    val play by animateFloatAsState(if (isPaused) 1f else 0f, settle(), label = "play")
    val container by animateColorAsState(
        if (onBreak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary, label = "playColor"
    )
    val ink = if (onBreak) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary
    val label = stringResource(if (isPaused) R.string.resume else R.string.pause)
    val corner by animateDpAsState(if (isPaused) 28.dp else 44.dp, playful(), label = "corner")
    Canvas(
        Modifier
            .size(88.dp)
            .press(RoundedCornerShape(corner), depth = 0.9f, label = label) {
                view.confirm()
                onClick()
            }
            .background(container)
    ) {
        val p = play.coerceIn(0f, 1f)
        val w = size.width
        fun mix(a: Float, b: Float) = (a + (b - a) * p) * w
        // Left half, then right half, of a shape that is two bars at 0 and one triangle at 1.
        val left = androidx.compose.ui.graphics.Path().apply {
            moveTo(mix(0.36f, 0.39f), mix(0.34f, 0.32f))
            lineTo(mix(0.45f, 0.54f), mix(0.34f, 0.41f))
            lineTo(mix(0.45f, 0.54f), mix(0.66f, 0.59f))
            lineTo(mix(0.36f, 0.39f), mix(0.66f, 0.68f))
            close()
        }
        val right = androidx.compose.ui.graphics.Path().apply {
            moveTo(mix(0.55f, 0.535f), mix(0.34f, 0.407f))
            lineTo(mix(0.64f, 0.69f), mix(0.34f, 0.5f))
            lineTo(mix(0.64f, 0.69f), mix(0.66f, 0.5f))
            lineTo(mix(0.55f, 0.535f), mix(0.66f, 0.593f))
            close()
        }
        val round = strokeOf(4.dp.toPx())
        for (path in listOf(left, right)) {
            drawPath(path, ink)
            drawPath(path, ink, style = round)
        }
    }
}

@Composable
private fun CycleDots(current: Int, total: Int, onBreak: Boolean) {
    Row(
        Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..total) {
            val width by animateDpAsState(if (i == current) 28.dp else 8.dp, settle(), label = "dot")
            val color by animateColorAsState(
                when {
                    i < current || (i == current && onBreak) -> MaterialTheme.colorScheme.primary
                    i == current -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                }, label = "dotColor"
            )
            Box(
                Modifier
                    .size(width, 8.dp)
                    .background(color, CircleShape)
            )
        }
    }
}

// The end

@Composable
private fun Done() {
    val view = LocalView.current
    val extras = LocalAppExtras.current
    val ring = remember { Animatable(0f) }
    val fill = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        view.confirm()
        fill.animateTo(1f, tween(1300, easing = Glide))
    }
    LaunchedEffect(Unit) { ring.animateTo(1f, tween(2600, 200, LinearOutSlowInEasing)) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LiquidOrb(
            level = { fill.value },
            liquid = extras.calm,
            turbulence = { 1f - fill.value },
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .drawBehind {
                    for (i in 0..2) {
                        val p = ((ring.value * 1.5f) - i * 0.22f).coerceIn(0f, 1f)
                        if (p > 0f) drawCircle(
                            extras.calm.top, size.minDimension * (0.42f + 0.34f * p),
                            style = strokeOf((3f - 2f * p) * density), alpha = 0.55f * (1f - p)
                        )
                    }
                }
        ) { color ->
            Icon(
                Icons.Rounded.Check, null,
                Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        val s = ((fill.value - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        scaleX = s
                        scaleY = s
                    },
                tint = color
            )
        }
        Text(
            stringResource(R.string.focus_session_complete),
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.focus_session_complete_message),
            Modifier.padding(top = 6.dp, start = 24.dp, end = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
    }
}
