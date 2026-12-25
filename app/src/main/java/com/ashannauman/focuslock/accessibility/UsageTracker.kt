package com.ashannauman.focuslock.accessibility

import android.os.SystemClock
import android.app.usage.UsageStatsManager
import android.content.Context
import com.ashannauman.focuslock.services.routines.RoutineSessionManager
import com.ashannauman.focuslock.util.*
import java.util.Calendar

object UsageTracker {

    private const val RECHECK_MIN_MS = 1_000L
    private const val RECHECK_MAX_MS = 15_000L

    private val systemAppCache = mutableMapOf<String, Boolean>()

    /** Until when each app is known to be within its limits: use cannot grow faster than the clock. */
    private val clearUntil = mutableMapOf<String, Long>()

    /** Forgets what was worked out so far, for when limits may have been changed. */
    fun recheckAll() = clearUntil.clear()

    enum class BlockReason {
        NONE,
        DAILY_LIMIT,
        ROUTINE_LIMIT
    }

    fun shouldBlock(context: Context, packageName: String): Boolean {
        return checkBlockReason(context, packageName) != BlockReason.NONE
    }

    fun checkBlockReason(context: Context, packageName: String): BlockReason {
        if (shouldSkipPackage(context, packageName)) return BlockReason.NONE

        val uptime = SystemClock.elapsedRealtime()
        if (uptime < (clearUntil[packageName] ?: 0L)) return BlockReason.NONE
        var untilNext = RECHECK_MAX_MS

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val limitWarningsEnabled = prefs.getBoolean("limit_warnings", true)

        // Routine limits are always enforced — whitelist does not bypass them
        RoutineSessionManager.getLimitMs(packageName)?.let { limitMs ->
            val usageMs = RoutineSessionManager.getUsageMs(context, packageName)

            if (limitWarningsEnabled && usageMs >= (limitMs * 0.85) && usageMs < limitMs) {
                val timeRemaining = limitMs - usageMs
                NotificationHelper.showReminderNotification(context, packageName, timeRemaining)
            }

            if (usageMs >= limitMs) {
                android.util.Log.d("UsageTracker", "BLOCKING $packageName due to routine limit")
                return BlockReason.ROUTINE_LIMIT
            }
            untilNext = minOf(untilNext, untilNextStep(usageMs, limitMs))
        }

        // Daily limits apply to whitelisted apps too: the whitelist only affects focus mode
        if (AppLimits.hasLimit(packageName)) {
            val dailyUsage = getDailyUsage(packageName, usm)
            val limit = AppLimits.getLimit(packageName)

            if (limitWarningsEnabled && dailyUsage >= (limit * 0.85) && dailyUsage < limit) {
                if (!AppLimits.reminderSentToday(packageName)) {
                    val timeRemaining = limit - dailyUsage
                    NotificationHelper.showReminderNotification(context, packageName, timeRemaining)
                    AppLimits.markReminder(packageName)
                }
            }

            if (dailyUsage >= limit) {
                return BlockReason.DAILY_LIMIT
            }
            untilNext = minOf(untilNext, untilNextStep(dailyUsage, limit))
        }

        clearUntil[packageName] = uptime + untilNext
        return BlockReason.NONE
    }

    /** Time until the warning or the limit could be reached. Halved, as apps in a group add up. */
    private fun untilNextStep(usage: Long, limit: Long): Long {
        val warning = (limit * 0.85).toLong()
        val next = if (usage < warning) warning else limit
        return ((next - usage) / 2).coerceIn(RECHECK_MIN_MS, RECHECK_MAX_MS)
    }

    private fun getDailyUsage(packageName: String, usm: UsageStatsManager): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        val now = System.currentTimeMillis()

        return ScreenUsageHelper.fetchUsageInMs(
            usm,
            startOfDay,
            now,
            packageName
        )[packageName] ?: 0L
    }

    private fun shouldSkipPackage(context: Context, packageName: String): Boolean {
        if (systemAppCache.containsKey(packageName)) {
            return systemAppCache[packageName]!!
        }

        val shouldSkip = try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            val isSystem = (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0

            if (isSystem) {
                pm.getLaunchIntentForPackage(packageName) == null
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

        systemAppCache[packageName] = shouldSkip
        return shouldSkip
    }
}
