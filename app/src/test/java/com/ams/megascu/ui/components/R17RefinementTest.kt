package com.ams.megascu.ui.components

import org.junit.Assert.*
import org.junit.Test

class R17RefinementTest {
    @Test fun catalogueDefaultsToEnabledAndRespectsExplicitPreferences() {
        val preferences = mutableMapOf<String, Boolean>()
        fun enabled() = r17EtecsaVisible { key, default -> preferences[key] ?: default }
        assertTrue(enabled())
        preferences["developer_mode_enabled"] = false
        assertTrue(enabled())
        preferences[R17EtecsaPreference] = false
        assertFalse(enabled())
        preferences["developer_mode_enabled"] = true
        assertFalse(enabled())
        preferences[R17EtecsaPreference] = true
        assertTrue(enabled())
        preferences.remove(R17EtecsaPreference)
        assertTrue(enabled())
    }
    @Test fun fivePulsesThenFade() {
        repeat(5) { i ->
            assertEquals(1f, r17HighlightAlpha(i * 500f + 250f), 0.001f)
            assertEquals(0.25f, r17HighlightAlpha(i * 500f), 0.001f)
        }
        assertEquals(0.25f, r17HighlightAlpha(2500f), 0.001f)
        assertEquals(0.125f, r17HighlightAlpha(2675f), 0.001f)
        assertEquals(0f, r17HighlightAlpha(2850f), 0.001f)
        assertEquals(0f, r17HighlightAlpha(9000f), 0.001f)
    }
    @Test fun iconStyleDefaultsToColorAndAcceptsOnlyKnownValues() {
        assertEquals(R17EtecsaIconStyle.Color, r17EtecsaIconStyle(null))
        assertEquals(R17EtecsaIconStyle.Color, r17EtecsaIconStyle("color"))
        assertEquals(R17EtecsaIconStyle.Vector, r17EtecsaIconStyle("xml"))
        assertEquals(R17EtecsaIconStyle.Color, r17EtecsaIconStyle("invalid"))
    }
}
