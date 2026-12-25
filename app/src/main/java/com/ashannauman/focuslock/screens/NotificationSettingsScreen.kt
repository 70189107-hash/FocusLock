package com.ashannauman.focuslock.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.receivers.DailySummaryScheduler
import com.ashannauman.focuslock.ui.kit.*

@Composable
fun NotificationSettingsContent(onBackPressed: () -> Unit) {
    BackHandler { onBackPressed() }
    val context = LocalContext.current
    AppScreen(
        title = stringResource(R.string.notifications_settings_title),
        onBack = onBackPressed,
        bottomRoom = NavBarRoom
    ) {
        item(key = "all") {
            Panel(Modifier.riseIn(1)) {
                PrefToggle("focus_reminders", true, R.string.focus_reminders, R.string.focus_reminders_description)
                PrefToggle("break_alerts", true, R.string.break_alerts, R.string.break_alerts_description)
                PrefToggle("daily_summary", false, R.string.daily_summary, R.string.daily_summary_description) {
                    if (it) DailySummaryScheduler.scheduleDailySummary(context)
                    else DailySummaryScheduler.cancelDailySummary(context)
                }
                PrefToggle("limit_warnings", true, R.string.limit_warnings, R.string.limit_warnings_description)
            }
        }
    }
}
