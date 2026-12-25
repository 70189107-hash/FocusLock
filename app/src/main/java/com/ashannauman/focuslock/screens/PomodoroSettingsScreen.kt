package com.ashannauman.focuslock.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.ashannauman.focuslock.LinkRow
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.timer.CounterRow
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.util.prefs

@Composable
fun PomodoroSettingsContent(onBackPressed: () -> Unit, onSoundPicker: () -> Unit) {
    BackHandler { onBackPressed() }
    var sound by remember { mutableStateOf(prefs.getBoolean("pomodoro_sound_enabled", true)) }

    AppScreen(
        title = stringResource(R.string.pomodoro_settings_title),
        onBack = onBackPressed,
        bottomRoom = NavBarRoom
    ) {
        item(key = "durations") {
            Column(Modifier.riseIn(1)) {
                Panel {
                    Spacer(Modifier.height(8.dp))
                    PrefCounter("pomodoro_focus_minutes", 25, 1..120, R.string.focus_duration)
                    PrefCounter("pomodoro_short_break_minutes", 5, 1..30, R.string.short_break_duration)
                    PrefCounter("pomodoro_long_break_minutes", 15, 1..60, R.string.long_break_duration)
                    PrefCounter("pomodoro_cycles", 4, 1..10, R.string.cycles_before_long_break, isMinutes = false)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        item(key = "automation") {
            Column(Modifier.riseIn(2)) {
                SectionLabel(stringResource(R.string.automation))
                Panel {
                    PrefToggle(
                        "auto_start_breaks", false, R.string.auto_start_breaks, R.string.auto_start_breaks_description
                    )
                    PrefToggle(
                        "auto_start_pomodoro", true, R.string.auto_start_focus, R.string.auto_start_focus_description
                    )
                }
            }
        }
        item(key = "sound") {
            Column(Modifier.riseIn(3)) {
                SectionLabel(stringResource(R.string.sound))
                Panel {
                    PrefToggle(
                        "pomodoro_sound_enabled", true, R.string.transition_sound, R.string.transition_sound_description
                    ) { sound = it }
                    AnimatedVisibility(sound) {
                        LinkRow(
                            Icons.Rounded.MusicNote, stringResource(R.string.select_sound),
                            stringResource(R.string.select_sound_description), onSoundPicker
                        )
                    }
                    PrefToggle(
                        "pomodoro_vibration_enabled", true,
                        R.string.transition_vibration, R.string.transition_vibration_description
                    )
                }
            }
        }
    }
}

@Composable
private fun PrefCounter(key: String, default: Int, range: IntRange, label: Int, isMinutes: Boolean = true) {
    var value by remember { mutableIntStateOf(prefs.getInt(key, default)) }
    CounterRow(stringResource(label), value, range, isMinutes) {
        value = it
        prefs.edit { putInt(key, it) }
    }
}
