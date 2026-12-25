package com.ashannauman.focuslock.ui.appusage

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.ui.tabular

internal fun usageTime(context: android.content.Context, millis: Long): String {
    val minutes = (millis / 60_000).toInt()
    return if (minutes > 0) shortDuration(context, minutes) else context.getString(R.string.less_than_one_minute)
}

@Composable
fun AppUsageScreen(
    viewModel: AppUsageViewModel,
    onAppClick: (AppUsageStats) -> Unit
) {
    val context = LocalContext.current
    val apps by viewModel.appUsageStats
    val week by viewModel.weeklyData
    val totalUsage by viewModel.totalUsage
    val isLoading by viewModel.isLoading
    val range = viewModel.selectedRange
    val showAll by viewModel.isShowingAllApps
    val selectedDay by viewModel.selectedDayIndex
    val weekOffset by viewModel.weekOffset
    val canGoPrevious by viewModel.canGoPrevious
    val shown = if (showAll) apps else apps.take(30)

    AppScreen(
        title = stringResource(R.string.app_usage),
        bottomRoom = NavBarRoom,
        actions = { SortMenu(viewModel) }
    ) {
        item(key = "range") {
            Segmented(
                listOf(stringResource(R.string.today), stringResource(R.string.last_7_days_option)),
                if (range == UsageRange.TODAY) 0 else 1,
                { viewModel.setRange(if (it == 0) UsageRange.TODAY else UsageRange.LAST_7_DAYS) },
                Modifier.riseIn(1)
            )
        }

        item(key = "total") {
            val total by animatedLong(if (isLoading) 0L else apps.sumOf { it.totalTime })
            Column(
                Modifier
                    .riseIn(2)
                    .padding(start = 4.dp, top = 24.dp, bottom = 18.dp)
            ) {
                Text(
                    selectedDay?.let { week.getOrNull(it)?.dayOfWeek }
                        ?: stringResource(if (range == UsageRange.TODAY) R.string.today else R.string.last_7_days),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(shortDuration(context, (total / 60_000).toInt()), style = MaterialTheme.typography.displayLarge)
            }
        }

        item(key = "chart") {
            Panel(Modifier.riseIn(3)) {
                Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                    PeriodStepper(
                        stringResource(if (weekOffset == 0) R.string.weekly_overview else R.string.usage_history),
                        canGoPrevious, weekOffset < 0,
                        viewModel::previousWeek, viewModel::nextWeek
                    )
                    Spacer(Modifier.height(8.dp))
                    val used = week.map { it.totalUsageHours * 60f }
                    when {
                        week.isEmpty() -> Box(Modifier.fillMaxWidth().height(210.dp))
                        used.none { it > 0f } -> NoData(210)
                        else -> MinuteBars(
                            values = used,
                            labels = week.map { it.dayOfWeek.take(3) },
                            format = { shortDuration(context, it) },
                            selected = selectedDay,
                            onSelect = {
                                if (selectedDay == it) viewModel.clearDaySelection()
                                else viewModel.selectDayByIndex(it, week)
                            },
                            line = if (selectedDay == null)
                                stringResource(R.string.avg_daily) to used.filter { it > 0f }.average().toFloat()
                            else null
                        )
                    }
                }
            }
        }

        item(key = "gap") { Spacer(Modifier.height(20.dp)) }

        if (isLoading) {
            item(key = "loading") { LoadingRows() }
        } else if (apps.isEmpty() && week.any { it.totalUsageHours > 0f }) {
            item(key = "empty") {
                EmptyState(Icons.Rounded.HourglassEmpty, stringResource(R.string.no_usage_data), null)
            }
        }

        itemsIndexed(shown, key = { _, app -> app.applicationInfo.packageName }) { index, app ->
            UsageRow(
                app, (app.totalTime / totalUsage.toFloat()).coerceIn(0f, 1f), index, shown.size,
                { onAppClick(app) },
                Modifier
                    .animateItem(fadeInSpec = tween(300), placementSpec = settle(), fadeOutSpec = tween(160))
                    .riseIn(4 + index)
            )
        }

        if (!showAll && apps.size > 30) {
            item(key = "all") {
                QuietButton(
                    stringResource(R.string.show_all_apps, apps.size), viewModel::showAllApps,
                    Modifier.fillMaxWidth().padding(top = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun SortMenu(viewModel: AppUsageViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        RoundButton(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.sort), { open = true })
        DropdownMenu(
            open, { open = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            listOf(
                UsageSortOrder.TIME_DESC to R.string.sort_by_time,
                UsageSortOrder.NAME_ASC to R.string.sort_az
            ).forEach { (order, label) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label), style = MaterialTheme.typography.bodyLarge) },
                    trailingIcon = { if (viewModel.selectedSort == order) Icon(Icons.Rounded.Check, null) },
                    onClick = {
                        viewModel.setSort(order)
                        open = false
                    }
                )
            }
        }
    }
}

@Composable
fun PeriodStepper(
    label: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            label, Modifier.weight(1f),
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) },
            label = "period"
        ) { Text(it, style = MaterialTheme.typography.titleMedium) }
        RoundButton(
            Icons.Rounded.ChevronLeft, stringResource(R.string.previous_week), onBack,
            enabled = canGoBack, container = androidx.compose.ui.graphics.Color.Transparent
        )
        RoundButton(
            Icons.Rounded.ChevronRight, stringResource(R.string.next_week), onForward,
            enabled = canGoForward, container = androidx.compose.ui.graphics.Color.Transparent
        )
    }
}

@Composable
fun NoData(height: Int) {
    Box(Modifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.no_usage_data),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UsageRow(
    app: AppUsageStats,
    share: Float,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val grown by animateFloatAsState(
        if (shown) share else 0f, tween(900, index.coerceAtMost(10) * 40, Glide), label = "share"
    )
    val fill = LocalAppExtras.current.chart
    val track = MaterialTheme.colorScheme.surfaceContainerHigh

    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
            .press(rowShape(index, count), onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.applicationInfo.packageName)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.label, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(12.dp))
                Text(usageTime(context, app.totalTime), style = MaterialTheme.typography.titleSmall.tabular)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .drawBehind {
                            val r = CornerRadius(size.height / 2)
                            drawRoundRect(track, cornerRadius = r)
                            if (grown > 0f) drawRoundRect(
                                fill, size = Size(maxOf(size.width * grown, size.height), size.height), cornerRadius = r
                            )
                        }
                )
                Text(
                    stringResource(R.string.percentage_format, (share * 100).toInt()),
                    Modifier.width(48.dp),
                    style = MaterialTheme.typography.labelSmall.tabular,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
        }
    }
}
