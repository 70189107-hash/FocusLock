package com.ashannauman.focuslock.intro

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.routine.Routines
import com.ashannauman.focuslock.ui.LocalAppExtras
import com.ashannauman.focuslock.ui.AppTheme
import com.ashannauman.focuslock.ui.drawEdgeToEdge
import com.ashannauman.focuslock.ui.kit.*
import com.ashannauman.focuslock.util.*

class AppIntroActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawEdgeToEdge()
        setContent { AppTheme { IntroScreen(this) } }
    }
}

private class IntroStep(
    val title: Int,
    val text: Int,
    val icon: ImageVector?,
    val isGranted: () -> Boolean = { true },
    val request: () -> Unit = {},
    val onDone: () -> Unit = {}
)

@SuppressLint("BatteryLife")
@Composable
private fun IntroScreen(activity: ComponentActivity) {
    var checks by remember { mutableIntStateOf(0) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { checks++ }
    LifecycleResumeEffect(Unit) {
        checks++
        onPauseOrDispose { }
    }

    val steps = remember {
        listOfNotNull(
            IntroStep(R.string.app_name, R.string.app_description, null),
            IntroStep(
                R.string.accessibility_service, R.string.accessibility_service_description,
                Icons.Rounded.AccessibilityNew,
                { activity.isAccessibilityServiceEnabledForBlocker() },
                { activity.showAccessibilityDialog() }
            ),
            IntroStep(
                R.string.app_usage_statistics, R.string.app_usage_statistics_description,
                Icons.Rounded.QueryStats,
                { activity.hasUsageStatsPermission() },
                {
                    activity.showUsageAccessDialog {
                        activity.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                }
            ),
            IntroStep(
                R.string.notification_permission, R.string.notification_permission_description,
                Icons.Rounded.NotificationsActive,
                { activity.hasNotificationPermission() },
                { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
            ),
            IntroStep(
                R.string.battery_optimization_exception, R.string.battery_optimization_exception_description,
                Icons.Rounded.BatteryChargingFull,
                { activity.isBatteryOptimizationDisabled() },
                {
                    activity.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            "package:${activity.packageName}".toUri()
                        )
                    )
                },
                {
                    Routines.saveAll(Routines.createDefaults(), activity)
                    prefs.edit { putBoolean("first_run", false) }
                }
            ),
            if (activity.hasDndPermission()) null else IntroStep(
                R.string.do_not_disturb_permission, R.string.do_not_disturb_permission_description,
                Icons.Rounded.DoNotDisturbOn,
                { activity.hasDndPermission() },
                { activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            )
        )
    }

    var page by rememberSaveable { mutableIntStateOf(0) }
    val index = page.coerceIn(steps.indices)
    val step = steps[index]
    val granted = remember(checks, index) { step.isGranted() }
    val view = LocalView.current

    BackHandler { if (index > 0) page = index - 1 else activity.moveTaskToBack(true) }

    val target = (index + if (granted) 1f else 0.45f) / (steps.size + 0.6f)
    val level by animateFloatAsState(target, tween(1500, easing = Glide), label = "level")
    val stir = remember { Animatable(1f) }
    LaunchedEffect(index, granted) {
        stir.snapTo(1f)
        stir.animateTo(0f, tween(2400, easing = Glide))
    }

    EntranceScope {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BoxWithConstraints(Modifier.weight(1f)) {
            // Short screens get a smaller sphere, so the text always fits.
            val orb = minOf(maxWidth, maxHeight * 0.54f, 360.dp)
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                LiquidOrb(
                    level = { level },
                    liquid = LocalAppExtras.current.calm,
                    turbulence = { stir.value * 0.8f },
                    modifier = Modifier
                        .riseIn(0)
                        .size(orb)
                ) { color ->
                    AnimatedContent(
                        index,
                        transitionSpec = {
                            (scaleIn(tween(620, 120, Glide), 0.5f) + fadeIn(tween(300, 120))) togetherWith
                                    (scaleOut(tween(260), 1.3f) + fadeOut(tween(180)))
                        },
                        contentAlignment = Alignment.Center,
                        label = "icon"
                    ) { shown ->
                        val icon = steps[shown].icon
                        if (icon != null) {
                            Icon(icon, null, Modifier.size(orb * 0.28f), tint = color)
                        } else {
                            val shut = remember { Animatable(0f) }
                            LaunchedEffect(Unit) { shut.animateTo(1f, tween(900, 700, Glide)) }
                            Canvas(Modifier.size(orb * 0.32f)) { padlock(size.width / 24f, shut.value, color) }
                        }
                    }
                }
                AnimatedContent(
                    index,
                    Modifier.riseIn(2),
                    transitionSpec = {
                        val side = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(560, 60, Glide)) { it / 4 * side } + fadeIn(tween(320, 80))) togetherWith
                                (slideOutHorizontally(tween(460, easing = Glide)) { -it / 4 * side } + fadeOut(tween(160)))
                    },
                    label = "text"
                ) { shown ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(steps[shown].title),
                            Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center
                        )
                        Text(
                            stringResource(steps[shown].text),
                            Modifier.padding(top = 12.dp, start = 8.dp, end = 8.dp),
                            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            }

            Row(
                Modifier.padding(vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                steps.indices.forEach { i ->
                    val width by animateDpAsState(if (i == index) 28.dp else 8.dp, settle(), label = "dot")
                    val color by animateColorAsState(
                        if (i <= index) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHighest, label = "dotColor"
                    )
                    Box(
                        Modifier
                            .size(width, 8.dp)
                            .background(color, CircleShape)
                    )
                }
            }

            PrimaryButton(
                text = stringResource(
                    when {
                        !granted -> R.string.grant
                        index == steps.lastIndex -> R.string.get_started
                        else -> R.string.next
                    }
                ),
                onClick = {
                    checks++
                    if (!step.isGranted()) step.request() else {
                        view.confirm()
                        step.onDone()
                        if (index < steps.lastIndex) page = index + 1 else {
                            prefs.edit { putBoolean("first_run", false) }
                            activity.finish()
                        }
                    }
                },
                modifier = Modifier.riseIn(4).padding(bottom = 16.dp)
            )
        }
    }
}
