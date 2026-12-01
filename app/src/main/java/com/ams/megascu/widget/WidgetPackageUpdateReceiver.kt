package com.ams.megascu.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ams.megascu.service.WidgetRestoreWorker

/** Restore launcher RemoteViews after an in-place APK upgrade; never runs USSD. */
class WidgetPackageUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        try {
            WidgetRestoreWorker.enqueue(context.applicationContext)
        } catch (error: Exception) {
            Log.e("WidgetRestore", "Could not schedule widget restoration", error)
        }
    }
}
