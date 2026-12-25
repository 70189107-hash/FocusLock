package com.ashannauman.focuslock.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import com.ashannauman.focuslock.accessibility.BlockerService
import com.ashannauman.focuslock.accessibility.FocusModeService
import com.ashannauman.focuslock.services.routines.RoutineAlarmScheduler
import com.ashannauman.focuslock.services.routines.RoutineSessionManager
import com.ashannauman.focuslock.util.NotificationHelper
import com.ashannauman.focuslock.util.isAccessibilityServiceEnabledForBlocker
import com.ashannauman.focuslock.util.isPrefsInitialized
import com.ashannauman.focuslock.util.prefs

class BootReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val safeContext =
            context.createDeviceProtectedStorageContext()

        if (!isPrefsInitialized) {
            prefs = safeContext.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        }

        Log.d("BootReceiver", "Action received: ${intent.action}")

        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_PRESENT -> {
                refreshServices(safeContext)

                RoutineSessionManager.evaluateAndSync(safeContext)
                NotificationHelper.syncRoutineNotification(safeContext)
                RoutineAlarmScheduler.scheduleAll(
                    safeContext,
                    com.ashannauman.focuslock.routine.Routines.getAll()
                )

                if (prefs.getBoolean("daily_summary", false)) {
                    DailySummaryScheduler.scheduleDailySummary(safeContext)
                }
            }
        }
    }

    private fun refreshServices(context: Context) {
        if (context.isAccessibilityServiceEnabledForBlocker()) {
            val accessibilityIntent = Intent(context, BlockerService::class.java)
            try {
                context.startService(accessibilityIntent)
            } catch (e: Exception) {
                Log.e("BootReceiver", "Could not nudge BlockerService", e)
            }
        }

        if (prefs.getBoolean("focus_mode", false)) {
            val serviceIntent = Intent(context, FocusModeService::class.java)
            context.startForegroundService(serviceIntent)
        }
    }
}
