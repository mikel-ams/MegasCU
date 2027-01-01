package com.ams.megascu.ui.components

import android.content.SharedPreferences
import androidx.compose.runtime.*
import com.ams.megascu.data.db.PlanStatusEntity
import com.ams.megascu.utils.PurchaseAlertHelper
import com.ams.megascu.utils.PurchaseAlertState

@Composable
internal fun rememberPurchaseAlertState(plan: PlanStatusEntity?, prefs: SharedPreferences): PurchaseAlertState {
    var revision by remember(prefs) { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith("purchase_recharge_") ||
                key == "pref_recharge_alert_enabled" || key.startsWith("pref_dev_sim")) revision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(plan, prefs) { PurchaseAlertHelper.observeRechargeCycle(plan, prefs) }
    return remember(plan, prefs, revision) { PurchaseAlertHelper.calculateAlertState(plan, prefs) }
}
