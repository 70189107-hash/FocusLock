package com.ashannauman.focuslock.accessibility

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_RECEIVER_FOREGROUND
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.ashannauman.focuslock.App
import com.ashannauman.focuslock.MainActivity
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.data.PhaseType
import com.ashannauman.focuslock.data.SessionType
import com.ashannauman.focuslock.guard.UninstallGuard
import com.ashannauman.focuslock.timer.PomodoroConfig
import com.ashannauman.focuslock.timer.PomodoroPhase
import com.ashannauman.focuslock.timer.TimerSessionState
import com.ashannauman.focuslock.timer.TimerStateManager
import com.ashannauman.focuslock.ui.kit.countdownText
import com.ashannauman.focuslock.ui.kit.minutesLeft
import com.ashannauman.focuslock.ui.kit.sessionDuration
import com.ashannauman.focuslock.util.*
import java.util.concurrent.TimeUnit

@SuppressLint("MissingPermission")
class FocusModeService: Service() {

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val BREAK_ALERT_NOTIFICATION_ID = 2
        private const val COMPLETE_NOTIFICATION_ID = 3
        const val ACTION_TIMER_FINISHED = "com.ashannauman.focuslock.TIMER_FINISHED"
        const val ACTION_START = "com.ashannauman.focuslock.START_TIMER"
        const val ACTION_PAUSE = "com.ashannauman.focuslock.PAUSE_TIMER"
        const val ACTION_RESUME = "com.ashannauman.focuslock.RESUME_TIMER"
        const val ACTION_RESTART = "com.ashannauman.focuslock.RESTART_TIMER"
        private const val ACTION_TIME_UP = "com.ashannauman.focuslock.TIME_UP"
        private const val MINUTE_MS = 60_000L
    }

    private val notificationManager by lazy { NotificationManagerCompat.from(this) }
    private val systemNotificationManager by lazy { getSystemService(NOTIFICATION_SERVICE) as NotificationManager }
    private val powerManager by lazy { getSystemService(POWER_SERVICE) as PowerManager }
    private val alarmManager by lazy { getSystemService(ALARM_SERVICE) as AlarmManager }
    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { onTick() }

    /** When the countdown ends, on the clock that keeps going while the phone sleeps. 0 when none runs. */
    private var endsAt = 0L
    private var shownMinute = -1L

    /** The screen coming on, or the alarm set for the end of the countdown. */
    private val wakeReceiver = object: BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onTick()
    }

    private var notificationBuilder: NotificationCompat.Builder? = null
    private var previousInterruptionFilter: Int? = null
    private var initialDuration: Long = 0
    private var notificationStyle: NotificationCompat.ProgressStyle? = null

    override fun onCreate() {
        super.onCreate()

        if (!isPrefsInitialized) {
            createDeviceProtectedStorageContext().also { safeContext ->
                prefs = safeContext.getSharedPreferences("prefs", MODE_PRIVATE)
            }
        }

        ContextCompat.registerReceiver(
            this,
            wakeReceiver,
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(ACTION_TIME_UP) },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        TimerStateManager.refresh = ::onTick
    }

    private fun promoteToForeground() {
        val state = TimerStateManager.state.value
        val timeToDisplay = if (state.timeRemaining > 0) state.timeRemaining else
            prefs.getLong("focus_time", TimeUnit.MINUTES.toMillis(10))

        val notification = createNotification(
            title = getNotificationTitle(),
            text = remainingText(timeToDisplay),
            showPauseButton = !state.isStrictMode && state.isRunning,
            timeLeft = timeToDisplay
        )

        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0

        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundType)
    }

    override fun onStartCommand(startIntent: Intent?, flags: Int, startId: Int): Int {
        val intent = UninstallGuard.resumeIntent(this, startIntent)
        if (intent?.action == null) {
            return START_NOT_STICKY
        }

        if (intent.action != ACTION_PAUSE) {
            promoteToForeground()
        }

        when (intent.action) {
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> resumeTimer()
            ACTION_RESTART -> restartCurrentPhase()
            ACTION_START -> startTimer()
        }

        return START_STICKY
    }

    private fun startTimer() {
        val focusTimeMillis = prefs.getLong("focus_time", TimeUnit.MINUTES.toMillis(10))
        val isStrictMode = prefs.getBoolean("strict_mode", false)
        val isPomodoroMode = prefs.getBoolean("pomodoro_mode", false)

        initialDuration = focusTimeMillis
        notificationStyle = null

        if (isPomodoroMode) {
            val config = PomodoroConfig(
                focusDuration = prefs.getLong("pomodoro_focus_duration", 25 * 60 * 1000L),
                shortBreakDuration = prefs.getLong("pomodoro_short_break_duration", 5 * 60 * 1000L),
                longBreakDuration = prefs.getLong("pomodoro_long_break_duration", 15 * 60 * 1000L),
                cyclesBeforeLongBreak = prefs.getInt("pomodoro_cycles_before_long_break", 4)
            )
            TimerStateManager.setPomodoroConfig(config)

            val currentCycle = prefs.getInt("pomodoro_current_cycle", 1)
            TimerStateManager.updateState {
                copy(
                    isRunning = true,
                    isPaused = false,
                    timeRemaining = focusTimeMillis,
                    pomodoroPhase = PomodoroPhase.FOCUS,
                    currentCycle = currentCycle,
                    totalCycles = config.cyclesBeforeLongBreak,
                    isPomodoroMode = true,
                    isStrictMode = isStrictMode
                )
            }
        } else {
            TimerStateManager.updateState {
                copy(
                    isRunning = true,
                    isPaused = false,
                    timeRemaining = focusTimeMillis,
                    isPomodoroMode = false,
                    isStrictMode = isStrictMode
                )
            }
        }

        FocusStats.startSession(if (isPomodoroMode) SessionType.POMODORO else SessionType.SIMPLE)
        FocusStats.startPhase(PhaseType.FOCUS, focusTimeMillis)

        prefs.edit { putBoolean("focus_mode", true) }

        enableDNDIfNeeded()

        updateNotification(
            title = getNotificationTitle(),
            text = remainingText(focusTimeMillis),
            showPauseButton = !isStrictMode,
            timeLeft = focusTimeMillis
        )
        startCountdown(focusTimeMillis)
    }

    private fun getNotificationTitle(): String {
        val state = TimerStateManager.state.value
        if (!state.isPomodoroMode) {
            return getString(R.string.focus_mode)
        }

        return when (state.pomodoroPhase) {
            PomodoroPhase.SHORT_BREAK -> getString(R.string.short_break_label)
            PomodoroPhase.LONG_BREAK -> getString(R.string.long_break_label)
            else -> getString(R.string.focus_mode)
        }
    }

    override fun onBind(intent: Intent): IBinder? = null

    private fun startCountdown(timeMillis: Long) {
        UninstallGuard.onCountdown(this, timeMillis)
        endsAt = SystemClock.elapsedRealtime() + timeMillis
        shownMinute = minutesLeft(timeMillis)
        // Wakes the phone once, so a session ends on time even in a pocket.
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP, endsAt, timeUpIntent()
        )
        scheduleTick(timeMillis)
    }

    private fun stopCountdown() {
        if (endsAt == 0L) return
        endsAt = 0L
        handler.removeCallbacks(tick)
        alarmManager.cancel(timeUpIntent())
    }

    private fun timeUpIntent(): PendingIntent = PendingIntent.getBroadcast(
        this,
        5,
        Intent(ACTION_TIME_UP).setPackage(packageName).addFlags(FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun onTick() {
        if (endsAt == 0L) return
        val left = endsAt - SystemClock.elapsedRealtime()
        if (left <= 0L) {
            stopCountdown()
            handleTimerComplete()
            return
        }

        TimerStateManager.updateState { copy(timeRemaining = left) }
        if (minutesLeft(left) != shownMinute) {
            shownMinute = minutesLeft(left)
            updateNotification(
                title = getNotificationTitle(),
                text = remainingText(left),
                showPauseButton = !TimerStateManager.state.value.isStrictMode,
                timeLeft = left
            )
        }
        scheduleTick(left)
    }

    /**
     * Every second while the app is open, every minute while the screen shows something else,
     * and not at all while it is off. The notification counts its own seconds.
     */
    private fun scheduleTick(left: Long) {
        handler.removeCallbacks(tick)
        val wait = when {
            !powerManager.isInteractive -> left
            TimerStateManager.isOnScreen -> left % 1000 + 1
            else -> left % MINUTE_MS + 1
        }
        handler.postDelayed(tick, minOf(wait, left))
    }

    private fun remainingText(millis: Long): String =
        getString(R.string.time_remaining, sessionDuration(this, minutesLeft(millis).toInt()))

    private fun pauseTimer() {
        if (TimerStateManager.state.value.isStrictMode) return

        onTick()
        if (endsAt == 0L) return // it has just finished
        stopCountdown()

        TimerStateManager.updateState {
            copy(isRunning = false, isPaused = true)
        }
        val state = TimerStateManager.state.value

        prefs.edit { putBoolean("focus_mode", false) }

        restoreDND()

        updateNotification(
            title = getNotificationTitle(),
            text = countdownText(this, state.timeRemaining),
            showPauseButton = false,
            timeLeft = state.timeRemaining
        )
    }

    private fun resumeTimer() {
        val state = TimerStateManager.state.value

        TimerStateManager.updateState {
            copy(isRunning = true, isPaused = false)
        }

        val isFocusPhase = state.isPomodoroMode && state.pomodoroPhase == PomodoroPhase.FOCUS
        prefs.edit { putBoolean("focus_mode", isFocusPhase || !state.isPomodoroMode) }

        if (isFocusPhase || !state.isPomodoroMode) {
            enableDNDIfNeeded()
        }

        updateNotification(
            title = getNotificationTitle(),
            text = remainingText(state.timeRemaining),
            showPauseButton = !state.isStrictMode,
            timeLeft = state.timeRemaining
        )
        startCountdown(state.timeRemaining)
    }

    private fun restartCurrentPhase() {
        stopCountdown()

        val currentPhaseType = when (TimerStateManager.state.value.pomodoroPhase) {
            PomodoroPhase.SHORT_BREAK -> PhaseType.SHORT_BREAK
            PomodoroPhase.LONG_BREAK -> PhaseType.LONG_BREAK
            else -> PhaseType.FOCUS
        }
        FocusStats.endPhase(isCompleted = false)
        FocusStats.startPhase(currentPhaseType, initialDuration)

        TimerStateManager.updateState {
            copy(
                timeRemaining = initialDuration,
                isPaused = false,
                isRunning = true
            )
        }

        prefs.edit { putBoolean("focus_mode", true) }

        updateNotification(
            title = getNotificationTitle(),
            text = remainingText(initialDuration),
            showPauseButton = !TimerStateManager.state.value.isStrictMode,
            timeLeft = initialDuration
        )
        startCountdown(initialDuration)
    }

    private fun handleTimerComplete() {
        val state = TimerStateManager.state.value

        if (!state.isPomodoroMode) {
            endSession()
        } else {
            transitionPomodoroPhase()
        }


    }

    private fun endSession() {
        TimerStateManager.updateState {
            copy(isRunning = false, isPaused = false)
        }

        prefs.edit { putBoolean("focus_mode", false) }

        FocusStats.endSession(isCompleted = true)

        broadcastTimeUp()
        TimerStateManager.reset()
        restoreDND()
        showFocusCompleteNotification()
        stopSelf()
    }

    private fun transitionPomodoroPhase() {
        val state = TimerStateManager.state.value
        val config = TimerStateManager.getPomodoroConfig() ?: return endSession()

        val nextPhase = calculateNextPhase(state, config)

        FocusStats.endPhase(isCompleted = true)

        if (nextPhase.isComplete) {
            prefs.edit {
                putBoolean("pomodoro_mode", false)
                remove("pomodoro_current_cycle")
            }
            endSession()
            return
        }

        val nextPhaseType = when (nextPhase.phase) {
            PomodoroPhase.SHORT_BREAK -> PhaseType.SHORT_BREAK
            PomodoroPhase.LONG_BREAK -> PhaseType.LONG_BREAK
            else -> PhaseType.FOCUS
        }

        val shouldAutoStart = when (nextPhase.phase) {
            PomodoroPhase.FOCUS -> prefs.getBoolean("auto_start_pomodoro", true)
            PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK -> prefs.getBoolean(
                "auto_start_breaks",
                false
            )

            else -> false
        }

        TimerStateManager.updateState {
            copy(
                pomodoroPhase = nextPhase.phase,
                currentCycle = nextPhase.currentCycle,
                timeRemaining = nextPhase.duration,
                isRunning = shouldAutoStart,
                isPaused = !shouldAutoStart
            )
        }

        prefs.edit {
            putInt("pomodoro_current_cycle", nextPhase.currentCycle)
            putBoolean("focus_mode", shouldAutoStart && nextPhase.phase == PomodoroPhase.FOCUS)
        }

        initialDuration = nextPhase.duration
        notificationStyle = null
        FocusStats.startPhase(nextPhaseType, nextPhase.duration)

        if (nextPhase.phase == PomodoroPhase.FOCUS) {
            if (shouldAutoStart) {
                enableDNDIfNeeded()
            }
            if (prefs.getBoolean("break_alerts", true)) {
                showBreakEndedNotification()
            }
        } else {
            restoreDND()
        }

        if (prefs.getBoolean("pomodoro_sound_enabled", true)) {
            playTransitionSound()
        }

        if (prefs.getBoolean("pomodoro_vibration_enabled", true)) {
            AndroidUtilities.vibrate(this, 1000)
        }

        val notificationText = if (shouldAutoStart) {
            remainingText(nextPhase.duration)
        } else {
            getString(R.string.tap_to_start_next_phase)
        }

        updateNotification(
            title = getNotificationTitle(),
            text = notificationText,
            showPauseButton = shouldAutoStart && !state.isStrictMode,
            timeLeft = nextPhase.duration
        )

        if (shouldAutoStart) {
            startCountdown(nextPhase.duration)
        }
    }

    private data class NextPhaseResult(
        val phase: PomodoroPhase,
        val duration: Long,
        val currentCycle: Int,
        val isComplete: Boolean
    )

    private fun calculateNextPhase(
        state: TimerSessionState,
        config: PomodoroConfig
    ): NextPhaseResult {
        return when (state.pomodoroPhase) {
            PomodoroPhase.FOCUS -> {
                if (state.currentCycle >= state.totalCycles) {
                    NextPhaseResult(
                        phase = PomodoroPhase.LONG_BREAK,
                        duration = config.longBreakDuration,
                        currentCycle = 0,
                        isComplete = false
                    )
                } else {
                    NextPhaseResult(
                        phase = PomodoroPhase.SHORT_BREAK,
                        duration = config.shortBreakDuration,
                        currentCycle = state.currentCycle + 1,
                        isComplete = false
                    )
                }
            }

            PomodoroPhase.LONG_BREAK -> {
                NextPhaseResult(
                    phase = PomodoroPhase.COMPLETE,
                    duration = 0,
                    currentCycle = 0,
                    isComplete = true
                )
            }

            else -> {
                NextPhaseResult(
                    phase = PomodoroPhase.FOCUS,
                    duration = config.focusDuration,
                    currentCycle = state.currentCycle,
                    isComplete = false
                )
            }
        }
    }

    private fun updateProgressSegments() {
        val state = TimerStateManager.state.value
        val config = TimerStateManager.getPomodoroConfig()

        notificationStyle = NotificationCompat.ProgressStyle().also { style ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && state.isPomodoroMode && config != null) {
                val primaryColor = App.colorScheme.primary.toArgb()
                val tertiaryColor = App.colorScheme.tertiaryContainer.toArgb()
                for (i in 0 until state.totalCycles * 2) {
                    when {
                        i % 2 == 0 -> style.addProgressSegment(
                            NotificationCompat.ProgressStyle.Segment(config.focusDuration.toInt())
                                .setColor(primaryColor)
                        )

                        i != state.totalCycles * 2 - 1 -> style.addProgressSegment(
                            NotificationCompat.ProgressStyle.Segment(config.shortBreakDuration.toInt())
                                .setColor(tertiaryColor)
                        )

                        else -> style.addProgressSegment(
                            NotificationCompat.ProgressStyle.Segment(config.longBreakDuration.toInt())
                                .setColor(tertiaryColor)
                        )
                    }
                }
            } else {
                style.addProgressSegment(
                    NotificationCompat.ProgressStyle.Segment(
                        initialDuration.toInt().coerceAtLeast(1)
                    )
                )
            }
        }
    }

    private fun calculateCumulativeProgress(timeLeft: Long): Int {
        val state = TimerStateManager.state.value
        val config = TimerStateManager.getPomodoroConfig()
        val elapsed = (initialDuration - timeLeft).coerceAtLeast(0L)

        if (!state.isPomodoroMode || config == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) {
            return elapsed.toInt()
        }

        val n = state.currentCycle
        val previousTime: Long = when (state.pomodoroPhase) {
            PomodoroPhase.FOCUS ->
                (n - 1).toLong() * (config.focusDuration + config.shortBreakDuration)

            PomodoroPhase.SHORT_BREAK ->
                (n - 1).toLong() * config.focusDuration + (n - 2).coerceAtLeast(0)
                    .toLong() * config.shortBreakDuration

            PomodoroPhase.LONG_BREAK ->
                state.totalCycles.toLong() * config.focusDuration + (state.totalCycles - 1).toLong() * config.shortBreakDuration

            else -> 0L
        }

        return (previousTime + elapsed).toInt()
    }

    private fun createNotification(
        title: String,
        text: String,
        showPauseButton: Boolean,
        timeLeft: Long = 0
    ): Notification {
        val isStrictMode = TimerStateManager.state.value.isStrictMode

        if (notificationBuilder == null) {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra("navigate_to_timer", true)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

            val pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            notificationBuilder = NotificationCompat.Builder(this, FOCUS_MODE_CHANNEL_ID)
                .setContentIntent(pendingIntent)
                .setSmallIcon(R.drawable.ic_stat_lock)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setRequestPromotedOngoing(true)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        }

        if (notificationStyle == null) updateProgressSegments()

        // The system draws the seconds itself, which costs far less than a new notification each time.
        val counting = TimerStateManager.state.value.isRunning

        return notificationBuilder!!.apply {
            setContentTitle(title)
            setContentText(text)
            setStyle(notificationStyle!!.setProgress(calculateCumulativeProgress(timeLeft)))
            setWhen(System.currentTimeMillis() + timeLeft)
            setShowWhen(counting)
            setUsesChronometer(counting)
            setChronometerCountDown(counting)
            // The status bar has room for about seven letters.
            setShortCriticalText(
                if (counting) null
                else sessionDuration(this@FocusModeService, minutesLeft(timeLeft).toInt()).takeIf { it.length <= 7 }
            )

            clearActions()

            val state = TimerStateManager.state.value
            val isBreak =
                state.pomodoroPhase == PomodoroPhase.SHORT_BREAK || state.pomodoroPhase == PomodoroPhase.LONG_BREAK

            if (!isStrictMode || (!showPauseButton && isBreak && state.isPaused)) {
                val action = if (showPauseButton) {
                    ACTION_PAUSE to getString(R.string.notification_pause)
                } else {
                    ACTION_RESUME to getString(R.string.notification_resume)
                }

                val actionIntent =
                    Intent(this@FocusModeService, FocusModeService::class.java).apply {
                        this.action = action.first
                    }

                val actionPendingIntent = PendingIntent.getService(
                    this@FocusModeService,
                    if (showPauseButton) 1 else 2,
                    actionIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

                addAction(
                    NotificationCompat.Action.Builder(0, action.second, actionPendingIntent).build()
                )
            }
        }.build()
    }

    private fun updateNotification(
        title: String,
        text: String,
        showPauseButton: Boolean,
        timeLeft: Long = 0
    ) {
        notificationManager.notify(
            NOTIFICATION_ID,
            createNotification(title, text, showPauseButton, timeLeft)
        )
    }

    private fun broadcastTimeUp() {
        sendBroadcast(Intent(ACTION_TIMER_FINISHED).setPackage(packageName).addFlags(FLAG_RECEIVER_FOREGROUND))
    }

    private fun playTransitionSound() {
        try {
            val soundUriString = prefs.getString("pomodoro_sound", null)
            val soundUri = if (soundUriString.isNullOrEmpty()) {
                android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            } else {
                soundUriString.toUri()
            }

            val ringtone = android.media.RingtoneManager.getRingtone(applicationContext, soundUri)

            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            ringtone?.play()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun enableDNDIfNeeded() {
        if (!prefs.getBoolean("enable_dnd", false)) return

        if (systemNotificationManager.isNotificationPolicyAccessGranted) {
            previousInterruptionFilter = systemNotificationManager.currentInterruptionFilter
            systemNotificationManager.setInterruptionFilter(
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            )
        }
    }

    private fun restoreDND() {
        if (previousInterruptionFilter != null) {
            if (systemNotificationManager.isNotificationPolicyAccessGranted) {
                systemNotificationManager.setInterruptionFilter(
                    previousInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
                )
                previousInterruptionFilter = null
            }
        }
    }

    private fun showBreakEndedNotification() {
        val notification = NotificationCompat.Builder(this, BLOCKER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(getString(R.string.break_ended_title))
            .setContentText(getString(R.string.break_ended_message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(BREAK_ALERT_NOTIFICATION_ID, notification)
    }

    private fun showFocusCompleteNotification() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val continueIntent = Intent(this, FocusModeService::class.java).apply {
            action = ACTION_START
        }
        val continuePendingIntent = PendingIntent.getService(
            this,
            4,
            continueIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val soundUri = try {
            val soundUriString = prefs.getString("pomodoro_sound", null)
            if (soundUriString.isNullOrEmpty()) {
                android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            } else {
                soundUriString.toUri()
            }
        } catch (_: Exception) {
            android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
        }

        val notification = NotificationCompat.Builder(this, FOCUS_MODE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(getString(R.string.focus_session_complete))
            .setContentText(getString(R.string.focus_session_complete_message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(
                NotificationCompat.Action.Builder(
                    0,
                    getString(R.string.notification_continue),
                    continuePendingIntent
                ).build()
            )
            .build()

        notificationManager.notify(COMPLETE_NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        stopCountdown()
        TimerStateManager.refresh = null
        unregisterReceiver(wakeReceiver)
        notificationManager.cancel(NOTIFICATION_ID)
        restoreDND()

        if (FocusStats.activeSession != null) {
            FocusStats.endSession(isCompleted = false)
        }

        prefs.edit { putBoolean("focus_mode", false) }
        TimerStateManager.reset()
    }
}
