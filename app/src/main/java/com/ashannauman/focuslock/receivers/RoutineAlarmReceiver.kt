package com.ashannauman.focuslock.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ashannauman.focuslock.services.routines.RoutineSessionManager
import com.ashannauman.focuslock.util.NotificationHelper
import com.ashannauman.focuslock.util.isPrefsInitialized
import com.ashannauman.focuslock.util.prefs

class RoutineAlarmReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val safeContext = context.createDeviceProtectedStorageContext()
        if (!isPrefsInitialized) {
            prefs = safeContext.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        }
        RoutineSessionManager.evaluateAndSync(safeContext)
        NotificationHelper.syncRoutineNotification(safeContext)
    }
}
