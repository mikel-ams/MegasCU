package com.ams.megascu.ui.components

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

// Smooth the R133 dark/light branch during a theme animation. The original light and
// dark endpoint weights are preserved outside the transition band.
private fun r15SmoothTone(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private val ColorScheme.r15DarkWeight: Float
    get() = 1f - r15SmoothTone((surface.luminance() - 0.40f) / 0.20f)

internal val ColorScheme.r133Page: Color
    get() {
        val normal = lerp(lerp(surface, background, 0.55f), lerp(surface, primaryContainer, 0.12f), r15DarkWeight)
        // Fade into the existing AMOLED black endpoint instead of snapping on exact equality.
        val nonBlack = r15SmoothTone(minOf(background.luminance(), surface.luminance()) / 0.005f)
        return lerp(Color.Black, normal, nonBlack)
    }

internal val ColorScheme.r133Card: Color
    get() = lerp(r133Page, primaryContainer, 0.16f + 0.32f * r15DarkWeight)

internal val ColorScheme.r133Raised: Color
    get() = lerp(r133Page, primaryContainer, 0.27f + 0.45f * r15DarkWeight)

// R16: local accent roles derived from the animated scheme (no fixed violet RGB).
internal val ColorScheme.r16AboutApp: Color
    get() = lerp(r133Raised, primary, 0.18f)
internal val ColorScheme.r16AboutDeveloper: Color
    get() = lerp(r133Card, primary, 0.10f)
internal val ColorScheme.r16AboutAction: Color
    get() = lerp(primaryContainer, primary, 0.20f)
internal val ColorScheme.r16RecordsHeader: Color
    get() = lerp(r133Raised, primary, 0.09f)

/** Use the preferred theme foreground when it is readable; otherwise choose the stronger contrast. */
internal fun r133ReadableForeground(background: Color, preferred: Color): Color {
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    return if (contrast(background, preferred) >= 4.5f) preferred
    else listOf(Color.Black, Color.White).maxBy { contrast(background, it) }
}
