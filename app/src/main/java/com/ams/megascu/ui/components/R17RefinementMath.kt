package com.ams.megascu.ui.components

import kotlin.math.PI
import kotlin.math.sin

internal const val R17EtecsaPreference = "pref_show_etecsa_apps"
internal fun r17EtecsaVisible(readPreference: (String, Boolean) -> Boolean): Boolean =
    readPreference(R17EtecsaPreference, true)

/** Five 500 ms pulses, then a 350 ms fade. No size changes or repeated layout. */
internal fun r17HighlightAlpha(elapsedMs: Float): Float {
    val t = elapsedMs.coerceAtLeast(0f)
    if (t >= 2500f) return (0.25f * (1f - (t - 2500f) / 350f)).coerceIn(0f, 0.25f)
    val wave = sin(PI * t / 500.0)
    return (0.25f + 0.75f * (wave * wave).toFloat()).coerceIn(0f, 1f)
}

internal const val R17EtecsaIconPreference = "pref_etecsa_icon_style"
internal enum class R17EtecsaIconStyle(val storedValue: String) {
    Color("color"), Vector("xml")
}
internal fun r17EtecsaIconStyle(value: String?): R17EtecsaIconStyle =
    R17EtecsaIconStyle.entries.firstOrNull { it.storedValue == value } ?: R17EtecsaIconStyle.Color
