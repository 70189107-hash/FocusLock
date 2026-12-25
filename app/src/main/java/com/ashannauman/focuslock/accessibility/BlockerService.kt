package com.ashannauman.focuslock.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ashannauman.focuslock.R
import com.ashannauman.focuslock.guard.UninstallGuard
import com.ashannauman.focuslock.scheduleWatcher
import com.ashannauman.focuslock.services.routines.RoutineSessionManager
import com.ashannauman.focuslock.util.*
import com.ashannauman.focuslock.util.NotificationHelper.BLOCKER_GROUP_KEY
import com.ashannauman.focuslock.util.NotificationHelper.createNotificationChannel
import com.ashannauman.focuslock.util.NotificationHelper.syncRoutineNotification

@SuppressLint("AccessibilityPolicy")
class BlockerService: AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var keyguardManager: KeyguardManager? = null
    private val notificationManager by lazy { NotificationManagerCompat.from(this) }

    private var activeBrowserPackage: String? = null

    private val screenReceiver = object: BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    WebsiteUsageTracker.stopTracking()
                    handler.removeCallbacks(websiteLimitPollRunnable)
                    handler.removeCallbacks(routinePollRunnable)
                }

                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                    // Start tracking again if we are already in a browser with a domain
                    // but we will let onAccessibilityEvent handle the current domain state
                    startRoutinePoll()
                    UninstallGuard.onScreenOn()
                }
            }
        }
    }

    private val websiteLimitPollRunnable = object: Runnable {
        override fun run() {
            try {
                val currentDomain = WebsiteUsageTracker.getCurrentTrackingDomain()
                if (currentDomain != null && WebsiteLimits.hasLimit(
                        currentDomain
                    )
                ) {
                    val limit = WebsiteLimits.getLimit(currentDomain)
                    val usage = WebsiteUsageTracker.getDailyUsage(currentDomain)
                    if (usage < limit) {
                        // Look again when the limit could be reached, not every few seconds.
                        handler.postDelayed(
                            this, (limit - usage).coerceIn(1_000L, WEBSITE_POLL_MAX_MS)
                        )
                    } else {
                        WebsiteUsageTracker.stopTracking()
                        val config = activeBrowserPackage?.let { browserConfigs[it] }
                        if (config != null) {
                            performRedirect(config)
                            showBlockedNotification(
                                currentDomain,
                                UsageTracker.BlockReason.DAILY_LIMIT,
                                isWebsite = true
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("BlockerService", "Website limit poll error", e)
            }
        }
    }

    private val routinePollRunnable = object: Runnable {
        override fun run() {
            try {
                RoutineSessionManager.evaluateAndSync(this@BlockerService)
                syncRoutineNotification(this@BlockerService)
            } catch (e: Exception) {
                Log.e("BlockerService", "Routine poll error", e)
            }
            handler.postDelayed(this, ROUTINE_POLL_INTERVAL_MS)
        }
    }

    /** The alarms start and end routines on time; this only catches what they missed. */
    private fun startRoutinePoll() {
        handler.removeCallbacks(routinePollRunnable)
        handler.post(routinePollRunnable)
    }

    private fun startWebsitePoll() {
        handler.removeCallbacks(websiteLimitPollRunnable)
        handler.post(websiteLimitPollRunnable)
    }

    private var hearsContent = true

    /**
     * Android can report every change on the screen of every app, many times a second. That is only
     * needed while there is something to block; otherwise the service just hears of app switches.
     * Returns true when it has just started listening for more.
     */
    private fun listenAsNeeded(): Boolean {
        val needed = prefs.getBoolean("focus_mode", false) || !AppLimits.isEmpty() ||
                !WebsiteLimits.isEmpty() || !WebsiteBlocklist.isEmpty() ||
                RoutineSessionManager.getActiveSessions().isNotEmpty()
        if (needed == hearsContent) return false
        hearsContent = needed
        configureService()
        return needed
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "focus_mode" || key == "active_routine_sessions") {
            UsageTracker.recheckAll()
            handler.post(::listenAsNeeded)
        }
    }

    private data class BrowserConfig(
        val urlBarId: String,
        val suggestionBoxId: String,
        val isSuggestionBoxEqualToGo: Boolean = false,
        val suggestionBoxChildIndex: Int = 0
    )

    private val browserConfigs = mapOf(
        "com.android.chrome" to BrowserConfig(
            urlBarId = "com.android.chrome:id/url_bar",
            suggestionBoxId = "com.android.chrome:id/omnibox_suggestions_dropdown"
        ),
        "com.brave.browser" to BrowserConfig(
            urlBarId = "com.brave.browser:id/url_bar",
            suggestionBoxId = "com.brave.browser:id/omnibox_suggestions_dropdown"
        ),
        "org.mozilla.firefox" to BrowserConfig(
            urlBarId = "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            suggestionBoxId = "org.mozilla.firefox:id/sfcnt"
        ),
        "com.opera.browser" to BrowserConfig(
            urlBarId = "com.opera.browser:id/url_field",
            suggestionBoxId = "com.opera.browser:id/right_state_button",
            isSuggestionBoxEqualToGo = true
        )
    )

    private val redirectUrl = "about:blank"

    override fun onServiceConnected() {
        super.onServiceConnected()
        configureService()
        createNotificationChannel()
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager

        WebsiteUsageTracker.init(this)
        WebsiteLimits.init(this)

        if (!isPrefsInitialized) {
            val deviceContext = createDeviceProtectedStorageContext()
            prefs = deviceContext.getSharedPreferences("prefs", MODE_PRIVATE)
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, filter)

        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        listenAsNeeded()

        scheduleWatcher(this)
        startRoutinePoll()
    }

    private fun configureService() {
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    (if (hearsContent) AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED else 0)
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            notificationTimeout = 100
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val justStarted =
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && listenAsNeeded()
        if (UninstallGuard.handle(this, event)) return
        if (keyguardManager?.isKeyguardLocked == true) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) {
            UsageTracker.recheckAll()
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (!browserConfigs.containsKey(pkg)) {
                WebsiteUsageTracker.stopTracking()
                activeBrowserPackage = null
            } else {
                activeBrowserPackage = pkg
            }
        }

        val config = browserConfigs[pkg]
        if (config != null && !(WebsiteBlocklist.isEmpty() && WebsiteLimits.isEmpty())) {
            val root = rootInActiveWindow ?: event.source ?: return
            val urlBarNode = findUrlBarNode(root, config.urlBarId)
            if (urlBarNode != null) {
                val url = extractUrlFromNode(urlBarNode)
                if (url != null) {
                    val domain = domainOf(url)

                    if (WebsiteBlocklist.isBlocked(domain)) {
                        WebsiteUsageTracker.stopTracking()
                        performRedirect(config)
                        showBlockedNotification(
                            domain,
                            UsageTracker.BlockReason.DAILY_LIMIT,
                            isWebsite = true
                        )
                        return
                    }

                    if (WebsiteLimits.hasLimit(domain)) {
                        if (WebsiteUsageTracker.getCurrentTrackingDomain() != domain) {
                            WebsiteUsageTracker.startTracking(domain)
                            startWebsitePoll()
                        }
                        val limit = WebsiteLimits.getLimit(domain)
                        val usage = WebsiteUsageTracker.getDailyUsage(domain)
                        if (usage >= limit) {
                            WebsiteUsageTracker.stopTracking()
                            performRedirect(config)
                            showBlockedNotification(
                                domain,
                                UsageTracker.BlockReason.DAILY_LIMIT,
                                isWebsite = true
                            )
                            return
                        }
                    } else {
                        WebsiteUsageTracker.stopTracking()
                    }
                } else {
                    WebsiteUsageTracker.stopTracking()
                }
            }
        }

        if (justStarted || event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.contentChangeTypes != AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION
        ) {
            handleAppBlockCheck(pkg)
        }
    }

    private fun findUrlBarNode(
        root: AccessibilityNodeInfo,
        fullId: String
    ): AccessibilityNodeInfo? {
        val nodes = root.findAccessibilityNodeInfosByViewId(fullId)
        return if (!nodes.isNullOrEmpty()) nodes[0] else null
    }

    private fun extractUrlFromNode(node: AccessibilityNodeInfo): String? {
        if (node.isFocused) return null
        val text = node.text?.toString() ?: return null
        if (text.isBlank() || !text.contains('.') || text.contains(' ')) return null
        return text
    }

    private fun performRedirect(config: BrowserConfig) {
        val initialRoot = rootInActiveWindow ?: return
        val urlBar = findUrlBarNode(initialRoot, config.urlBarId) ?: return
        urlBar.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        handler.postDelayed({
            val editRoot = rootInActiveWindow ?: return@postDelayed
            val editText = findUrlBarNode(editRoot, config.urlBarId) ?: return@postDelayed
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    redirectUrl
                )
            }
            editText.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

            handler.postDelayed({
                val finalRoot = rootInActiveWindow ?: return@postDelayed
                performGoAction(finalRoot, config)
            }, 300)
        }, 300)
    }

    private fun performGoAction(root: AccessibilityNodeInfo, config: BrowserConfig) {
        val nodes = root.findAccessibilityNodeInfosByViewId(config.suggestionBoxId) ?: return
        val box = nodes.firstOrNull() ?: return
        if (config.isSuggestionBoxEqualToGo) {
            box.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            val child = box.getChild(config.suggestionBoxChildIndex)
            if (child != null) {
                child.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
    }

    private fun handleAppBlockCheck(pkg: String) {
        if (prefs.getBoolean("focus_mode", false)) {
            if (Whitelist.isWhitelisted(pkg)) return

            FocusStats.recordBlockEvent(pkg, "focus_mode")
            performGlobalAction(GLOBAL_ACTION_HOME)
            showFocusModeNotification(pkg)
            return
        }

        val blockReason = UsageTracker.checkBlockReason(this, pkg)
        if (blockReason != UsageTracker.BlockReason.NONE) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            showBlockedNotification(pkg, blockReason)
        }
    }

    @SuppressLint("MissingPermission")
    private fun showBlockedNotification(
        pkgOrUrl: String,
        reason: UsageTracker.BlockReason,
        isWebsite: Boolean = false
    ) {
        if (!notificationManager.areNotificationsEnabled()) return
        val appName = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkgOrUrl, 0))
        } catch (_: PackageManager.NameNotFoundException) {
            pkgOrUrl
        }
        val contentText = when (reason) {
            UsageTracker.BlockReason.ROUTINE_LIMIT -> if (isWebsite) getString(R.string.website_blocked_by_routine) else getString(
                R.string.blocked_by_routine,
                appName
            )

            else -> if (isWebsite) getString(
                R.string.website_reached_limit,
                appName
            ) else getString(R.string.reached_limit, appName)
        }

        val titleText =
            if (isWebsite) getString(R.string.website_blocked) else getString(R.string.app_blocked)

        val notification = NotificationCompat.Builder(this, BLOCKER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(titleText)
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(BLOCKER_GROUP_KEY)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(pkgOrUrl.hashCode(), notification)

        val summary = NotificationCompat.Builder(this, BLOCKER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setGroup(BLOCKER_GROUP_KEY)
            .setGroupSummary(true)
            .build()
        notificationManager.notify(NotificationHelper.BLOCKER_SUMMARY_ID, summary)
    }

    @SuppressLint("MissingPermission")
    private fun showFocusModeNotification(pkg: String) {
        if (!notificationManager.areNotificationsEnabled()) return
        if (!prefs.getBoolean("focus_reminders", true)) return
        val appName = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0))
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
        val notification = NotificationCompat.Builder(this, BLOCKER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(getString(R.string.distraction_blocked))
            .setContentText(getString(R.string.you_were_using, appName))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        notificationManager.notify("focus_$pkg".hashCode(), notification)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(screenReceiver)
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        handler.removeCallbacks(websiteLimitPollRunnable)
        handler.removeCallbacks(routinePollRunnable)
    }

    companion object {
        private const val ROUTINE_POLL_INTERVAL_MS = 5 * 60_000L
        private const val WEBSITE_POLL_MAX_MS = 30_000L
    }
}
