package com.ashannauman.focuslock

import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ashannauman.focuslock.accessibility.FocusModeService
import com.ashannauman.focuslock.guard.UninstallGuard
import com.ashannauman.focuslock.intro.AppIntroActivity
import com.ashannauman.focuslock.navigation.Screen
import com.ashannauman.focuslock.screens.*
import com.ashannauman.focuslock.timer.DEFAULT_MINUTES
import com.ashannauman.focuslock.timer.LAST_MINUTES
import com.ashannauman.focuslock.timer.TimerConfig
import com.ashannauman.focuslock.timer.TimerContent
import com.ashannauman.focuslock.timer.TimerSessionState
import com.ashannauman.focuslock.timer.TimerStateManager
import com.ashannauman.focuslock.ui.AppTheme
import com.ashannauman.focuslock.ui.drawEdgeToEdge
import com.ashannauman.focuslock.ui.blocklist.WebsiteBlocklistScreen
import com.ashannauman.focuslock.ui.focusstats.FocusSessionDetailScreen
import com.ashannauman.focuslock.ui.focusstats.FocusStatsScreen
import com.ashannauman.focuslock.ui.kit.Glide
import com.ashannauman.focuslock.ui.kit.NavItem
import com.ashannauman.focuslock.ui.kit.NavPill
import com.ashannauman.focuslock.ui.kit.countdownText
import com.ashannauman.focuslock.ui.kit.settle
import com.ashannauman.focuslock.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity: ComponentActivity() {
    private var pendingFocusModeStart = false
    private var hasCheckedPermissions = false
    private var shouldNavigateToTimer = false

    private val timerReceiver = object: BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!prefs.getBoolean("pomodoro_mode", false)) {
                AndroidUtilities.vibrate(context, 500)
            }
        }
    }

    private val soundPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(
                    android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    android.net.Uri::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            uri?.let { prefs.edit { putString("pomodoro_sound", it.toString()) } }
        }
    }

    private var resumes by mutableIntStateOf(0)

    private val usageStatsManager by lazy { getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager }
    private val launcherApps by lazy { getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawEdgeToEdge()
        addExceptions()

        shouldNavigateToTimer = intent?.getBooleanExtra("navigate_to_timer", false) == true
        val shouldNavigateToRoutines =
            intent?.getBooleanExtra("navigate_to_routines", false) == true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                timerReceiver,
                IntentFilter(FocusModeService.ACTION_TIMER_FINISHED),
                RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(timerReceiver, IntentFilter(FocusModeService.ACTION_TIMER_FINISHED))
        }

        setContent {
            val navController = rememberNavController()
            val timerState by TimerStateManager.state.collectAsState()
            val entry by navController.currentBackStackEntryAsState()
            val tab = entry?.destination.tab()

            val whitelistedCount = remember(entry, resumes) { Whitelist.getWhitelistedLaunchableCount(launcherApps) }
            val usageMinutes by produceState(0L, resumes) {
                value = withContext(Dispatchers.IO) {
                    // The same apps as on Stats, which this number leads to.
                    ScreenUsageHelper.fetchAppUsageTodayTillNow(usageStatsManager)
                        .filterKeys { it != packageName && !Whitelist.isWhitelisted(it) }
                        .values.sum() / 60
                }
            }

            LaunchedEffect(shouldNavigateToTimer, shouldNavigateToRoutines) {
                if (shouldNavigateToTimer) {
                    navController.navigate(Screen.Timer) { launchSingleTop = true }
                    this@MainActivity.shouldNavigateToTimer = false
                } else if (shouldNavigateToRoutines) {
                    navController.navigate(Screen.Routines) { launchSingleTop = true }
                }
            }

            AppTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Routes(navController, timerState, whitelistedCount, usageMinutes)
                    AnimatedVisibility(
                        visible = tab >= 0,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        enter = fadeIn(tween(300)) + slideInVertically(settle()) { it },
                        exit = fadeOut(tween(200)) + slideOutVertically(tween(260)) { it }
                    ) {
                        NavPill(
                            items = listOf(
                                NavItem(Icons.Rounded.Home, stringResource(R.string.nav_home)),
                                NavItem(Icons.Rounded.BarChart, stringResource(R.string.nav_stats)),
                                NavItem(Icons.Rounded.Lock, stringResource(R.string.nav_focus)),
                                NavItem(Icons.Rounded.Settings, stringResource(R.string.nav_settings))
                            ),
                            selected = tab,
                            onSelect = { navController.openTab(it) }
                        )
                    }
                }
            }
        }
    }

    private fun NavController.openTab(index: Int) {
        val route: Screen = when (index) {
            0 -> Screen.Home
            1 -> Screen.Usage
            2 -> Screen.Timer
            else -> Screen.Settings
        }
        navigate(route) {
            popUpTo(graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = index != 0
        }
    }

    @Composable
    private fun Routes(
        navController: NavHostController,
        timerState: TimerSessionState,
        whitelistedCount: Int,
        usageMinutes: Long
    ) {
        val back: () -> Unit = { navController.popBackStack() }
        NavHost(
            navController = navController,
            startDestination = Screen.Home,
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                if (betweenTabs()) fadeIn(tween(360, 90)) + scaleIn(tween(520, 60, Glide), 0.97f)
                else fadeIn(tween(260, 60)) + slideInHorizontally(tween(480, easing = Glide)) { it / 6 }
            },
            exitTransition = {
                if (betweenTabs()) fadeOut(tween(120))
                else fadeOut(tween(200)) + slideOutHorizontally(tween(480, easing = Glide)) { -it / 10 }
            },
            popEnterTransition = {
                if (betweenTabs()) fadeIn(tween(360, 90)) + scaleIn(tween(520, 60, Glide), 0.97f)
                else fadeIn(tween(260, 60)) + slideInHorizontally(tween(480, easing = Glide)) { -it / 10 }
            },
            popExitTransition = {
                if (betweenTabs()) fadeOut(tween(120))
                else fadeOut(tween(200)) + slideOutHorizontally(tween(480, easing = Glide)) { it / 6 }
            }
        ) {
            composable<Screen.Home> {
                HomeContent(
                    onNavigateToTimer = { navController.openTab(2) },
                    onStartSession = { startLastSession() },
                    onNavigateToUsage = { navController.openTab(1) },
                    onNavigateToRoutines = { navController.navigate(Screen.Routines) },
                    onNavigateToWhitelist = { navController.navigate(Screen.Whitelist) },
                    onNavigateToWebsiteBlocklist = { navController.navigate(Screen.WebsiteBlocklist) },
                    onNavigateToIntro = { startActivity(Intent(this@MainActivity, AppIntroActivity::class.java)) },
                    onRequestAccessibility = {
                        pendingFocusModeStart = true
                        showAccessibilityDialog()
                    },
                    currentTimeLeft = countdownText(this@MainActivity, timerState.timeRemaining),
                    currentTimerState = timerState.pomodoroPhase.name,
                    whitelistedAppsCount = whitelistedCount,
                    usageMinutesToday = usageMinutes
                )
            }

            composable<Screen.Timer> {
                TimerContent(
                    navController = navController,
                    isTimerRunning = timerState.isRunning,
                    isPaused = timerState.isPaused,
                    currentTimeLeft = countdownText(this@MainActivity, timerState.timeRemaining),
                    currentTimerState = timerState.pomodoroPhase.name,
                    isStrictMode = timerState.isStrictMode,
                    onStartTimer = { config -> startFocusMode(config) },
                    onPauseTimer = { pauseFocusMode() },
                    onResumeTimer = { resumeFocusMode() },
                    onCancelTimer = { cancelFocusMode() },
                    onRestartTimer = { restartFocusMode() }
                )
            }

            composable<Screen.Usage> {
                UsageScreenWrapper(
                    context = this@MainActivity,
                    usageStatsManager = usageStatsManager,
                    launcherApps = launcherApps,
                    packageManager = packageManager,
                    currentPackageName = packageName,
                    onAppClick = { navController.navigate(Screen.DailyLimit(it.applicationInfo.packageName)) }
                )
            }

            composable<Screen.DailyLimit> { backStackEntry ->
                val pkgName = backStackEntry.toRoute<Screen.DailyLimit>().packageName
                val appName = remember(pkgName) {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkgName, 0)).toString()
                }
                val existingLimitMinutes = remember(pkgName) { (AppLimits.getLimit(pkgName) / 60000).toInt() }
                var weekOffset by remember { mutableIntStateOf(0) }
                val dailyData = remember(pkgName, weekOffset) {
                    getDailyUsageForLastWeek(pkgName, usageStatsManager, weekOffset)
                }
                DailyLimitScreen(
                    appName = appName,
                    packageName = pkgName,
                    existingLimitMinutes = existingLimitMinutes,
                    dailyData = dailyData,
                    onSave = { minutes ->
                        AppLimits.setLimit(pkgName, minutes)
                        AppLimits.save()
                        back()
                    },
                    onRemove = {
                        AppLimits.removeLimit(pkgName)
                        AppLimits.save()
                        back()
                    },
                    onBackPressed = back,
                    weekOffset = weekOffset,
                    onWeekChange = { weekOffset = it },
                    canGoPrevious = weekOffset > -4
                )
            }

            composable<Screen.Routines> {
                RoutinesScreen(
                    onBackPress = back,
                    onCreateRoutine = { navController.navigate(Screen.CreateRoutine(null)) },
                    onEditRoutine = { navController.navigate(Screen.CreateRoutine(it.id)) }
                )
            }

            composable<Screen.CreateRoutine> {
                CreateRoutineScreen(it.toRoute<Screen.CreateRoutine>().routineId, back, back)
            }

            composable<Screen.Whitelist> {
                WhitelistScreenWrapper(navController, launcherApps, packageManager, packageName)
            }

            composable<Screen.Settings> { SettingsContent(onSoundPicker = { launchSoundPicker() }) }

            composable<Screen.FocusStats> {
                FocusStatsScreen(back) { id -> navController.navigate(Screen.FocusSessionDetail(id)) }
            }

            composable<Screen.FocusSessionDetail> {
                FocusSessionDetailScreen(it.toRoute<Screen.FocusSessionDetail>().sessionId, back)
            }

            composable<Screen.WebsiteBlocklist> { WebsiteBlocklistScreen(back) }
        }
    }

    private fun launchSoundPicker() {
        val intent = Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(
                android.media.RingtoneManager.EXTRA_RINGTONE_TYPE,
                android.media.RingtoneManager.TYPE_NOTIFICATION
            )
            putExtra(
                android.media.RingtoneManager.EXTRA_RINGTONE_TITLE,
                getString(R.string.select_transition_sound)
            )
            val currentSound = prefs.getString("pomodoro_sound", null)
            if (!currentSound.isNullOrEmpty()) {
                putExtra(
                    android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                    currentSound.toUri()
                )
            }
        }
        soundPickerLauncher.launch(intent)
    }

    private fun startFocusMode(config: TimerConfig) {
        when (config) {
            is TimerConfig.Simple -> prefs.edit {
                putBoolean("focus_mode", true)
                putBoolean("pomodoro_mode", false)
                putLong("focus_time", config.minutes * 60 * 1000L)
                putBoolean("strict_mode", config.strictMode)
                putInt(LAST_MINUTES, config.minutes)
            }

            is TimerConfig.Pomodoro -> prefs.edit {
                putBoolean("focus_mode", true)
                putBoolean("pomodoro_mode", true)
                putLong("focus_time", config.focusMinutes * 60 * 1000L)
                putLong("pomodoro_focus_duration", config.focusMinutes * 60 * 1000L)
                putLong("pomodoro_short_break_duration", config.shortBreakMinutes * 60 * 1000L)
                putLong("pomodoro_long_break_duration", config.longBreakMinutes * 60 * 1000L)
                putInt("pomodoro_cycles_before_long_break", config.cycles)
                putInt("pomodoro_current_cycle", 1)
                putString("pomodoro_state", "FOCUS")
                putBoolean("strict_mode", config.strictMode)
            }
        }
        startForegroundService(Intent(this, FocusModeService::class.java).apply {
            action = FocusModeService.ACTION_START
        })
    }

    /** The slider on Home: a session as long as the last one, which can be paused or cancelled. */
    private fun startLastSession() {
        val state = TimerStateManager.state.value
        if (state.isRunning || state.isPaused) return
        startFocusMode(TimerConfig.Simple(prefs.getInt(LAST_MINUTES, DEFAULT_MINUTES), strictMode = false))
    }

    private fun pauseFocusMode() {
        startService(Intent(this, FocusModeService::class.java).apply {
            action = FocusModeService.ACTION_PAUSE
        })
    }

    private fun resumeFocusMode() {
        startService(Intent(this, FocusModeService::class.java).apply {
            action = FocusModeService.ACTION_RESUME
        })
    }

    private fun restartFocusMode() {
        startService(Intent(this, FocusModeService::class.java).apply {
            action = FocusModeService.ACTION_RESTART
        })
    }

    private fun cancelFocusMode() {
        stopService(Intent(this, FocusModeService::class.java))
        prefs.edit {
            putBoolean("focus_mode", false)
            remove("strict_mode")
        }
    }

    override fun onStart() {
        super.onStart()
        TimerStateManager.isOnScreen = true
    }

    override fun onStop() {
        super.onStop()
        TimerStateManager.isOnScreen = false
    }

    override fun onResume() {
        super.onResume()
        if (!hasCheckedPermissions && !prefs.getBoolean("first_run", true)) {
            hasCheckedPermissions = true
            checkAndRequestMissingPermissions()
        }
        if (pendingFocusModeStart) {
            // Back from granting the permission that the slide asked for: carry on with it.
            pendingFocusModeStart = false
            if (isAccessibilityServiceEnabledForBlocker()) startLastSession()
        }
        UninstallGuard.askForAdmin(this)
        resumes++
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(timerReceiver)
        } catch (_: Exception) {
        }
        val timerState = TimerStateManager.state.value
        // After Android restarts the app, the countdown can still be pending without running here yet.
        if (!timerState.isRunning && !timerState.isPaused && !UninstallGuard.isFocusOn(this)) {
            prefs.edit {
                putBoolean("focus_mode", false)
                remove("strict_mode")
            }
        }
    }

    private fun addExceptions() {
        if (TimerStateManager.isStrictSession(this)) {
            // Nothing new gets onto the whitelist now, except the home screen that is really in use.
            Whitelist.defaultHome(this)?.let(Whitelist::whitelist)
            return
        }
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_HOME) }
        packageManager.queryIntentActivities(intent, 0).forEach {
            val packageName = it.activityInfo.packageName
            if (!Whitelist.isWhitelisted(packageName)) Whitelist.whitelist(packageName)
        }
    }
}

/** Which of the four bottom tabs this is, or -1 for a page opened from one of them. */
private fun NavDestination?.tab(): Int = when {
    this == null -> -1
    hasRoute<Screen.Home>() -> 0
    hasRoute<Screen.Usage>() -> 1
    hasRoute<Screen.Timer>() -> 2
    hasRoute<Screen.Settings>() -> 3
    else -> -1
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    initialState.destination.tab() >= 0 && targetState.destination.tab() >= 0
