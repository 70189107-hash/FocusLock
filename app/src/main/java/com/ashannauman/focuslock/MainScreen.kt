package com.ashannauman.focuslock

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.services.routines.RoutineSessionManager
import com.ashannauman.focuslock.timer.PomodoroPhase
import com.ashannauman.focuslock.timer.TimerSessionState
import com.ashannauman.focuslock.timer.TimerStateManager
import com.ashannauman.focuslock.timer.phaseLabel
import com.ashannauman.focuslock.timer.remainingShare
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.util.FocusStats
import com.ashannauman.focuslock.util.isAccessibilityServiceEnabledForBlocker
import com.ashannauman.focuslock.util.prefs
import com.ashannauman.focuslock.timer.DEFAULT_MINUTES
import com.ashannauman.focuslock.timer.LAST_MINUTES
import androidx.compose.animation.core.snap
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun HomeContent(
    onNavigateToTimer: () -> Unit,
    onStartSession: () -> Unit,
    onNavigateToUsage: () -> Unit,
    onNavigateToRoutines: () -> Unit,
    onNavigateToWhitelist: () -> Unit,
    onNavigateToWebsiteBlocklist: () -> Unit,
    onNavigateToIntro: () -> Unit,
    onRequestAccessibility: () -> Unit,
    currentTimeLeft: String,
    currentTimerState: String,
    whitelistedAppsCount: Int,
    usageMinutesToday: Long
) {
    val context = LocalContext.current
    val timerState by TimerStateManager.state.collectAsState()

    LaunchedEffect(Unit) {
        if (prefs.getBoolean("first_run", true)) onNavigateToIntro()
    }

    val background = MaterialTheme.colorScheme.background
    val statusBar = WindowInsets.statusBars
    EntranceScope {
        Column(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    val bar = statusBar.getTop(this).toFloat()
                    drawRect(
                        Brush.verticalGradient(0f to background, 0.7f to background.copy(alpha = 0.92f), 1f to background.copy(alpha = 0f), endY = bar * 1.35f),
                        size = Size(size.width, bar * 1.35f)
                    )
                }
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = ScreenMargin)
        ) {
            Header()

            Hero(
                state = timerState,
                timeLeft = currentTimeLeft,
                phase = currentTimerState,
                onOpenTimer = onNavigateToTimer,
                onLocked = {
                    if (context.isAccessibilityServiceEnabledForBlocker()) onStartSession()
                    else onRequestAccessibility()
                }
            )

            Spacer(Modifier.height(28.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max)
                    .riseIn(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val minutes by animatedLong(usageMinutesToday)
                Tile(
                    icon = Icons.Rounded.BarChart,
                    figure = usageText(context, minutes),
                    caption = stringResource(R.string.app_usage),
                    onClick = onNavigateToUsage,
                    modifier = Modifier.weight(1f)
                )
                Tile(
                    icon = Icons.Rounded.CheckCircle,
                    figure = whitelistedAppsCount.toString(),
                    caption = stringResource(R.string.whitelist_apps),
                    description = pluralStringResource(
                        R.plurals.whitelisted_apps, whitelistedAppsCount, whitelistedAppsCount.toString()
                    ),
                    onClick = onNavigateToWhitelist,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            val activeRoutines = remember { RoutineSessionManager.getActiveRoutineNames() }
            Panel(Modifier.riseIn(4)) {
                LinkRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = stringResource(R.string.routines),
                    subtitle = when (activeRoutines.size) {
                        0 -> stringResource(R.string.routines_desc)
                        1 -> stringResource(R.string.routine_active_single, activeRoutines.first())
                        else -> stringResource(R.string.active_routines_list, activeRoutines.joinToString(", "))
                    },
                    highlighted = activeRoutines.isNotEmpty(),
                    onClick = onNavigateToRoutines
                )
                HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
                LinkRow(
                    icon = Icons.Rounded.Public,
                    title = stringResource(R.string.website_blocklist),
                    subtitle = stringResource(R.string.website_blocklist_desc),
                    onClick = onNavigateToWebsiteBlocklist
                )
            }

            Spacer(Modifier.height(NavBarRoom))
        }
    }

}

fun usageText(context: Context, minutes: Long): String {
    val h = (minutes / 60).toInt()
    val m = (minutes % 60).toInt()
    return when {
        h > 0 && m > 0 -> context.getString(R.string.hour_min_short_suffix, h, m)
        h > 0 -> context.getString(R.string.hours_short_format, h)
        else -> context.getString(R.string.minutes_short_format, m)
    }
}

@Composable
private fun Header() {
    val date = remember { LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) }
    Column(
        Modifier
            .riseIn(0)
            .padding(start = 4.dp, top = 16.dp)
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Hero(
    state: TimerSessionState,
    timeLeft: String,
    phase: String,
    onOpenTimer: () -> Unit,
    onLocked: () -> Unit
) {
    val context = LocalContext.current
    val extras = LocalAppExtras.current
    val active = state.isRunning || state.isPaused
    val onBreak = state.pomodoroPhase == PomodoroPhase.SHORT_BREAK || state.pomodoroPhase == PomodoroPhase.LONG_BREAK
    var slide by remember { mutableFloatStateOf(0f) }
    val sessionLength = remember(active) { prefs.getInt(LAST_MINUTES, DEFAULT_MINUTES) }

    // Once the session runs, the poured-in liquid hands over to the countdown's own level.
    LaunchedEffect(active) { if (active) slide = 0f }
    val pour by animateFloatAsState(
        slide, if (active) tween(1200, easing = Glide) else snap(), label = "pour"
    )

    val sessions by FocusStats.sessions.collectAsState()
    val focusedToday = remember(sessions) { FocusStats.focusToday() / 60_000 }
    val focused by animatedLong(focusedToday, 1100)

    // Idle water sits a little under half. Sliding the lock fills the sphere.
    val base by animateFloatAsState(
        if (active) state.remainingShare() else 0.42f,
        tween(1200, easing = Glide),
        label = "level"
    )
    val opening = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { opening.animateTo(1f, tween(1500, easing = Glide)) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LiquidOrb(
            level = { base * opening.value + (0.99f - base) * pour },
            liquid = if ((active && !onBreak) || slide > 0.55f) extras.warm else extras.calm,
            turbulence = { slide * 0.8f + (1f - opening.value) },
            modifier = Modifier
                .riseIn(1)
                .widthIn(max = 330.dp)
                .fillMaxWidth(0.88f)
                .aspectRatio(1f)
                .press(androidx.compose.foundation.shape.CircleShape, depth = 0.98f, onClick = onOpenTimer)
        ) { color ->
            AnimatedContent(
                active,
                transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(200)) },
                contentAlignment = Alignment.Center,
                label = "heroText"
            ) { running ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (running) {
                        Text(
                            if (state.isPaused) stringResource(R.string.paused_status) else phaseLabel(phase),
                            style = MaterialTheme.typography.titleMedium, color = color
                        )
                        val size = if (timeLeft.length > 8) 0.68f else if (timeLeft.length > 5) 0.86f else 1f
                        val figures = MaterialTheme.typography.displayMedium
                        RollingText(
                            timeLeft, figures.copy(fontSize = figures.fontSize * size),
                            color = color, downwards = true
                        )
                    } else {
                        Text(
                            usageText(context, focused),
                            style = MaterialTheme.typography.displayMedium, color = color
                        )
                        Text(
                            stringResource(R.string.focused_today),
                            style = MaterialTheme.typography.titleMedium, color = color
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        AnimatedContent(
            active,
            Modifier.riseIn(2),
            transitionSpec = {
                (fadeIn(tween(300, 120)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(160))
            },
            label = "heroAction"
        ) { running ->
            if (running) {
                PrimaryButton(
                    text = stringResource(
                        if (state.isPaused) R.string.paused_focus_session else R.string.in_progress_focus_session,
                        timeLeft
                    ),
                    onClick = onOpenTimer,
                    icon = if (state.isPaused) Icons.Rounded.Pause else Icons.Rounded.Lock,
                    container = if (onBreak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    content = if (onBreak) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SlideToLock(
                        label = stringResource(R.string.slide) + " · " + sessionDuration(context, sessionLength),
                        description = stringResource(R.string.start_focus_session),
                        onProgress = { slide = it },
                        onLocked = onLocked
                    )
                    Text(
                        stringResource(R.string.slide_description).replace('\n', ' '),
                        Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun Tile(
    icon: ImageVector,
    figure: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    Column(
        modifier
            .fillMaxHeight()
            .press(RoundedCornerShape(26.dp), label = description, onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(20.dp)
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(26.dp))
        Text(
            figure,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                minFontSize = MaterialTheme.typography.titleLarge.fontSize,
                maxFontSize = MaterialTheme.typography.displaySmall.fontSize
            )
        )
        Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    titleColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier
            .fillMaxWidth()
            .press(RoundedCornerShape(0.dp), depth = 1f, onClick = onClick)
            .padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon,
            container = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            content = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(Modifier.width(16.dp))
        RowText(title, subtitle, Modifier.weight(1f), titleColor = titleColor)
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
            Modifier.padding(start = 8.dp), tint = MaterialTheme.colorScheme.outline
        )
    }
}
