package com.ams.megascu.utils

import android.content.SharedPreferences
import com.ams.megascu.BuildConfig

object DeveloperPreferences {
    val key: String get() = if (BuildConfig.INTERNAL_BUILD) "developer_mode_enabled_internal" else "developer_mode_enabled"
    fun enabled(prefs: SharedPreferences): Boolean = prefs.getBoolean(key, BuildConfig.INTERNAL_BUILD)
}
