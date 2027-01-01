package com.ams.megascu

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.ams.megascu.service.DailyExceededMuteReceiver
import com.ams.megascu.service.DailyLimitAlertManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DailyExceededMuteReceiverTest {
    @Test fun explicitMuteDisablesOnlyExceededNotifications() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE)
        val key = DailyLimitAlertManager.EXCEEDED_ENABLED
        val previous = prefs.all[key]
        val previousMaster = prefs.all["daily_limit_alerts_enabled"]
        try {
            prefs.edit().putBoolean(key, true).putBoolean("daily_limit_alerts_enabled", true).commit()
            val receiver = DailyExceededMuteReceiver()
            receiver.onReceive(context, Intent("unrelated"))
            assertTrue(prefs.getBoolean(key, true))
            receiver.onReceive(context, Intent(DailyLimitAlertManager.ACTION_MUTE_EXCEEDED))
            assertFalse(prefs.getBoolean(key, true))
            assertTrue(prefs.getBoolean("daily_limit_alerts_enabled", false))
        } finally {
            val editor = prefs.edit()
            if (previous is Boolean) editor.putBoolean(key, previous) else editor.remove(key)
            if (previousMaster is Boolean) editor.putBoolean("daily_limit_alerts_enabled", previousMaster)
            else editor.remove("daily_limit_alerts_enabled")
            editor.commit()
        }
    }
}
