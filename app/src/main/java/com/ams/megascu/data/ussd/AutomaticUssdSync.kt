package com.ams.megascu.data.ussd

import android.content.Context
import android.os.PowerManager

/** Shared cadence for automatic refreshes. Explicit requests remain available. */
internal object AutomaticUssdSync {
    const val DEFAULT_HOURS = 1
    const val INTERVAL_KEY = "sync_interval_hours"
    private val intervals = setOf(0, 1, 2, 3, 6, 12, 24)

    fun normalize(hours: Int) = if (hours in intervals) hours else DEFAULT_HOURS

    private fun settings(context: Context) = context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE)

    fun interval(context: Context) = normalize(settings(context).getInt(INTERVAL_KEY, DEFAULT_HOURS))

    fun powerSaving(context: Context) =
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

    fun backgroundAllowed(context: Context) = interval(context) != 0 && !powerSaving(context)

    fun foregroundOnly(context: Context) = interval(context) == 0 || powerSaving(context)

    fun due(last: Long, now: Long, hours: Int, foreground: Boolean = false): Boolean {
        val minimumHours = if (foreground) hours.coerceAtLeast(2) else hours
        return last <= 0 || now < last || now - last >= minimumHours * 3_600_000L
    }

    @Synchronized
    fun claim(context: Context, slot: Int, foreground: Boolean): Boolean {
        if (foreground && !foregroundOnly(context)) return false
        if (!foreground && !backgroundAllowed(context)) return false
        val prefs = settings(context)
        val key = "auto_ussd_last_start_$slot"
        val now = System.currentTimeMillis()
        if (!due(prefs.getLong(key, 0), now, interval(context), foreground)) return false
        prefs.edit().putLong(key, now).apply()
        return true
    }

    @Synchronized
    fun noteManualRefresh(context: Context, slot: Int) {
        settings(context).edit().putLong("auto_ussd_last_start_$slot", System.currentTimeMillis()).apply()
    }
}
