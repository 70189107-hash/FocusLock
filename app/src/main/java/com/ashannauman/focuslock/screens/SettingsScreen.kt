package com.ashannauman.focuslock.screens

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import com.ashannauman.focuslock.ui.Appearance
import com.ashannauman.focuslock.ui.LocalAppExtras
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.ashannauman.focuslock.AboutActivity
import com.ashannauman.focuslock.LinkRow
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.util.prefs

private const val MAIN = 0
private const val POMODORO = 1
private const val NOTIFICATIONS = 2

@Composable
fun SettingsContent(onSoundPicker: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(MAIN) }
    AnimatedContent(
        page,
        transitionSpec = {
            val side = if (targetState != MAIN) 1 else -1
            (slideInHorizontally(tween(460, easing = Glide)) { it / 5 * side } + fadeIn(tween(300, 60))) togetherWith
                    (slideOutHorizontally(tween(460, easing = Glide)) { -it / 5 * side } + fadeOut(tween(160)))
        },
        label = "settings"
    ) { current ->
        when (current) {
            POMODORO -> PomodoroSettingsContent({ page = MAIN }, onSoundPicker)
            NOTIFICATIONS -> NotificationSettingsContent { page = MAIN }
            else -> MainSettings { page = it }
        }
    }
}

@Composable
private fun MainSettings(onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    AppScreen(title = stringResource(R.string.settings), bottomRoom = NavBarRoom) {
        item(key = "look") { AppearancePanel(Modifier.riseIn(1).padding(bottom = 12.dp)) }
        item(key = "dnd") {
            Panel(Modifier.riseIn(1)) {
                PrefToggle("enable_dnd", false, R.string.enable_dnd, R.string.dnd_description)
            }
        }
        item(key = "pages") {
            Panel(Modifier.riseIn(2).padding(top = 12.dp)) {
                LinkRow(
                    Icons.Rounded.Timer, stringResource(R.string.pomodoro), stringResource(R.string.pomodoro_subtitle),
                    { onOpen(POMODORO) }
                )
                Line()
                LinkRow(
                    Icons.Rounded.Notifications, stringResource(R.string.notifications),
                    stringResource(R.string.notifications_subtitle), { onOpen(NOTIFICATIONS) }
                )
                Line()
                LinkRow(
                    Icons.Rounded.Info, stringResource(R.string.about), stringResource(R.string.about_subtitle),
                    { context.startActivity(Intent(context, AboutActivity::class.java)) }
                )
            }
        }
    }
}

@Composable
private fun AppearancePanel(modifier: Modifier) {
    val context = LocalContext.current
    var choice by remember { mutableStateOf(Appearance.current) }
    Panel(modifier) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SunMoon(LocalAppExtras.current.isDark)
                Spacer(Modifier.width(16.dp))
                Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium)
            }
            Segmented(
                listOf(
                    stringResource(R.string.appearance_system), stringResource(R.string.appearance_light),
                    stringResource(R.string.appearance_dark)
                ),
                choice.ordinal,
                {
                    choice = Appearance.entries[it]
                    choice.apply(context)
                },
                Modifier.padding(top = 16.dp)
            )
        }
    }
}

/** The sun draws in its rays and a shadow slides across it, leaving a crescent. */
@Composable
private fun SunMoon(dark: Boolean) {
    val night by animateFloatAsState(if (dark) 1f else 0f, tween(700, easing = Glide), label = "night")
    val paper = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    Canvas(Modifier.size(44.dp)) {
        drawCircle(paper)
        val r = size.width * (0.13f + 0.07f * night)
        for (i in 0 until 8) {
            val a = (i * 45f + 60f * night) * PI.toFloat() / 180f
            val way = Offset(cos(a), sin(a))
            val reach = size.width * (0.29f - 0.12f * night)
            drawLine(
                ink, center + way * (size.width * 0.205f), center + way * maxOf(reach, size.width * 0.205f),
                size.width * 0.05f, StrokeCap.Round, alpha = (1f - night * 2f).coerceIn(0f, 1f)
            )
        }
        val sun = Path().apply { addOval(Rect(center, r)) }
        val shade = Path().apply {
            addOval(Rect(center + Offset(r * (2.6f - 2.05f * night), -r * (1.6f - 1.2f * night)), r * 0.92f))
        }
        drawPath(Path.combine(PathOperation.Difference, sun, shade), ink)
    }
}

@Composable
private fun Line() =
    HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)

/** A switch bound to one stored yes-or-no setting. */
@Composable
fun PrefToggle(
    key: String,
    default: Boolean,
    title: Int,
    subtitle: Int,
    onChanged: (Boolean) -> Unit = {}
) {
    var on by remember { mutableStateOf(prefs.getBoolean(key, default)) }
    ToggleRow(
        stringResource(title), stringResource(subtitle), on,
        {
            on = it
            prefs.edit { putBoolean(key, it) }
            onChanged(it)
        }
    )
}
