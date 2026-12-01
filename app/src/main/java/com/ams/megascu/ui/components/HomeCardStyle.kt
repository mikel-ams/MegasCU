package com.ams.megascu.ui.components

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

internal fun Modifier.homeMetricSurface(style: HomeCardStyle, featured: Boolean, tint: androidx.compose.ui.graphics.Color): Modifier {
    val highlighted = when {
        featured -> style != HomeCardStyle.Pure
        else -> style == HomeCardStyle.Bento
    }
    return if (highlighted) {
        background(tint, RoundedCornerShape(if (featured) HomeHeroRadius else 14.dp))
            .padding(horizontal = 8.dp, vertical = if (style == HomeCardStyle.Focus && featured) 2.dp else 5.dp)
    } else this
}

@Composable
internal fun HomeCardStylePreview(style: HomeCardStyle) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.widthIn(max = 104.dp).fillMaxWidth().background(colors.primaryContainer, RoundedCornerShape(12.dp)).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(12.dp).background(
            if (style == HomeCardStyle.Pure) colors.onPrimaryContainer.copy(alpha = 0.25f) else colors.primary,
            RoundedCornerShape(6.dp)
        ))
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(2) {
                    Box(Modifier.weight(1f).height(6.dp).background(
                        colors.onPrimaryContainer.copy(alpha = if (style == HomeCardStyle.Bento) 0.25f else 0.12f),
                        RoundedCornerShape(3.dp)
                    ))
                }
            }
        }
    }
}
