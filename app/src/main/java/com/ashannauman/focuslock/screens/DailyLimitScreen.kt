package com.ashannauman.focuslock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.timer.Presets
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.appusage.NoData
import com.ashannauman.focuslock.ui.appusage.PeriodStepper
import com.ashannauman.focuslock.ui.kit.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HourlyUsageData(
    val day: String,
    val usageMinutes: Double,
    val timestamp: Long
)

@Composable
fun DailyLimitScreen(
    appName: String,
    packageName: String,
    existingLimitMinutes: Int,
    dailyData: List<HourlyUsageData>,
    onSave: (Int) -> Unit,
    onRemove: () -> Unit,
    onBackPressed: () -> Unit,
    onWeekChange: (Int) -> Unit = {},
    weekOffset: Int = 0,
    canGoPrevious: Boolean = true
) {
    val context = LocalContext.current
    var minutes by rememberSaveable { mutableIntStateOf(existingLimitMinutes) }
    val average = dailyData.map { it.usageMinutes }.average().takeIf { !it.isNaN() } ?: 0.0
    val dayAndMonth = remember { DateTimeFormatter.ofPattern("d/M", Locale.getDefault()) }

    AppScreen(title = stringResource(R.string.daily_usage_limit), onBack = onBackPressed) {
        item(key = "app") {
            Row(
                Modifier
                    .riseIn(1)
                    .padding(start = 4.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(packageName, size = 60.dp)
                Spacer(Modifier.width(18.dp))
                Column {
                    Text(appName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.min_day_average, average.toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item(key = "chart") {
            Panel(Modifier.riseIn(2)) {
                Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                    PeriodStepper(
                        stringResource(if (weekOffset == 0) R.string.last_7_days else R.string.usage_history),
                        canGoPrevious, weekOffset < 0,
                        { onWeekChange(weekOffset - 1) }, { onWeekChange(weekOffset + 1) }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (dailyData.any { it.usageMinutes > 0 }) {
                        var picked by remember(weekOffset) { mutableStateOf<Int?>(null) }
                        MinuteBars(
                            values = dailyData.map { it.usageMinutes.toFloat() },
                            labels = dailyData.map {
                                if (weekOffset == 0) it.day.take(3)
                                else Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).format(dayAndMonth)
                            },
                            format = { shortDuration(context, it) },
                            selected = picked,
                            onSelect = { picked = if (picked == it) null else it },
                            line = if (minutes > 0) stringResource(R.string.daily_limit) to minutes.toFloat() else null,
                            height = 180.dp
                        )
                    } else NoData(150)
                }
            }
        }
        item(key = "dial") {
            Column(Modifier.riseIn(3), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.set_daily_usage_limit),
                    Modifier.padding(top = 30.dp, bottom = 14.dp),
                    style = MaterialTheme.typography.titleLarge
                )
                DurationDial(
                    minutes, { minutes = it }, Modifier.fillMaxWidth(), color = LocalAppExtras.current.chart
                )
                Spacer(Modifier.height(20.dp))
                Presets(listOf(15, 30, 60, 120), minutes) { minutes = it }
                Spacer(Modifier.height(24.dp))
                PrimaryButton(
                    stringResource(R.string.set_limit), { onSave(minutes) },
                    icon = Icons.Rounded.HourglassBottom, enabled = minutes > 0
                )
                if (existingLimitMinutes > 0) {
                    QuietButton(
                        stringResource(R.string.remove_limit), onRemove,
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
