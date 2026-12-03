package com.ams.megascu.ui.components

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal enum class HomeCardStyle(val description: String) {
    Pure("Composición limpia con jerarquía tipográfica"),
    Focus("Superficie tonal para el recurso principal"),
    Bento("Recurso principal destacado y módulos para los indicadores");

    companion object {
        const val Preference = "pref_home_card_style"

        fun read(prefs: SharedPreferences): HomeCardStyle {
            val stored = prefs.getString(Preference, null)
            return entries.firstOrNull { it.name == stored } ?: Pure
        }
    }
}

internal val HomeOuterRadius = 28.dp
internal val HomeHighlightedInset = 14.dp
internal val HomeHeroRadius = (HomeOuterRadius - HomeHighlightedInset).coerceAtLeast(0.dp)
internal val HomeCellRadius = HomeHeroRadius

internal data class HomeMetricColors(val surface: Color, val foreground: Color)

private fun metricContrast(a: Color, b: Color): Float {
    val first = a.luminance()
    val second = b.luminance()
    return (maxOf(first, second) + 0.05f) / (minOf(first, second) + 0.05f)
}

/** Violet Signature: theme-relative, with readable foregrounds for dynamic palettes. */
@Composable
internal fun homeMetricColors(
    style: HomeCardStyle,
    featured: Boolean,
    container: Color,
    foreground: Color,
    fallbackTint: Color
): HomeMetricColors {
    val scheme = MaterialTheme.colorScheme
    if (style == HomeCardStyle.Pure || (!featured && style != HomeCardStyle.Bento)) {
        return HomeMetricColors(fallbackTint, foreground)
    }
    val dark = scheme.surface.luminance() < 0.5f
    // R7: preserve the saturated hero; give Bento's secondary modules a soft tonal surface.
    val surface = when {
        featured -> scheme.primary
        !dark && container == Color(0xFFBFA3FF) -> Color(0xFFDFD1FF)
        dark && container == Color(0xFF23006B) -> Color(0xFF39217A)
        dark -> lerp(container, scheme.onPrimaryContainer, 0.10f)
        else -> lerp(container, scheme.surface, 0.35f)
    }
    val preferred = if (featured) scheme.onPrimary else foreground
    val readable = if (metricContrast(surface, preferred) >= 4.5f) preferred else
        listOf(Color.Black, Color.White).maxBy { metricContrast(surface, it) }
    return HomeMetricColors(surface, readable)
}

@Composable
private fun r15CompactHome(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp <= 360 ||
    androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f

@Composable
internal fun r15HomeInset() = if (r15CompactHome()) 10.dp else HomeHighlightedInset

@Composable
internal fun r15HomeGap() = if (r15CompactHome()) 8.dp else 12.dp

@Composable
internal fun Modifier.homeMetricSurface(style: HomeCardStyle, featured: Boolean, tint: androidx.compose.ui.graphics.Color): Modifier {
    val highlighted = when {
        featured -> style != HomeCardStyle.Pure
        else -> style == HomeCardStyle.Bento
    }
    return if (highlighted) {
        val radius = (HomeOuterRadius - r15HomeInset()).coerceAtLeast(0.dp)
        val padding = if (r15CompactHome()) 8.dp else 10.dp
        background(tint, RoundedCornerShape(radius)).padding(padding)
    } else this
}

@Composable
internal fun HomeCardStylePreview(style: HomeCardStyle, compact: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val hero = homeMetricColors(style, true, colors.primaryContainer, colors.onPrimaryContainer, colors.onPrimaryContainer.copy(alpha = 0.25f))
    val cell = homeMetricColors(style, false, colors.primaryContainer, colors.onPrimaryContainer, colors.onPrimaryContainer.copy(alpha = 0.12f))
    val preview = if (compact) Modifier.widthIn(max = 66.dp).fillMaxWidth().aspectRatio(0.75f)
        else Modifier.widthIn(max = 104.dp).fillMaxWidth()
    Column(
        preview.background(colors.primaryContainer, RoundedCornerShape(12.dp)).padding(if (compact) 4.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(Modifier.fillMaxWidth().then(if (compact) Modifier.weight(1.4f) else Modifier.height(12.dp)).background(
            hero.surface,
            RoundedCornerShape(6.dp)
        ))
        repeat(2) {
            Row(modifier = if (compact) Modifier.weight(1f).fillMaxWidth() else Modifier,
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(2) {
                    Box(Modifier.weight(1f).then(if (compact) Modifier.fillMaxHeight() else Modifier.height(6.dp)).background(
                        cell.surface,
                        RoundedCornerShape(3.dp)
                    ))
                }
            }
        }
    }
}
