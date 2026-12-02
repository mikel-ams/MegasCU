package com.ams.megascu.ui.components

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

internal val ColorScheme.r133Page: Color
    get() = when {
        background == Color.Black || surface == Color.Black -> Color.Black
        surface.luminance() < 0.5f -> lerp(surface, primaryContainer, 0.12f)
        else -> lerp(surface, background, 0.55f)
    }

internal val ColorScheme.r133Card: Color
    get() = when {
        surface.luminance() < 0.5f -> lerp(r133Page, primaryContainer, 0.48f)
        else -> lerp(r133Page, primaryContainer, 0.16f)
    }

internal val ColorScheme.r133Raised: Color
    get() = when {
        surface.luminance() < 0.5f -> lerp(r133Page, primaryContainer, 0.72f)
        else -> lerp(r133Page, primaryContainer, 0.27f)
    }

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
