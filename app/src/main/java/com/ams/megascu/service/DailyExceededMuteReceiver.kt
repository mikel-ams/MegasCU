package com.ams.megascu.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Explicit, non-exported notification action. Only the exceeded threshold is disabled. */
class DailyExceededMuteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DailyLimitAlertManager.ACTION_MUTE_EXCEEDED) return
        context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean(DailyLimitAlertManager.EXCEEDED_ENABLED, false).apply()
        val id = intent.getIntExtra(DailyLimitAlertManager.EXTRA_NOTIFICATION_ID, -1)
        if (id >= 0) context.getSystemService(NotificationManager::class.java)?.cancel(id)
    }
}
