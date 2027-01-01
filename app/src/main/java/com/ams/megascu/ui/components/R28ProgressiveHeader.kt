package com.ams.megascu.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer

internal val LocalR28HeaderScroll = compositionLocalOf<ScrollState?> { null }

/** Read scroll in draw rather than recomposing the header for each frame. */
@Composable
internal fun Modifier.r28ProgressiveHeader(scroll: ScrollState?): Modifier {
    if (scroll == null) return this
    val distance = with(LocalDensity.current) { 56.dp.toPx() }.coerceAtLeast(1f)
    val tone = MaterialTheme.colorScheme.surfaceContainerHigh
    return drawBehind {
        val fraction = (scroll.value / distance).coerceIn(0f, 1f)
        if (fraction > 0f) drawRect(Brush.verticalGradient(
            listOf(tone.copy(alpha = .88f * fraction), tone.copy(alpha = .48f * fraction), Color.Transparent)
        ))
    }
}

/** Sheet's real progress is reused; groups are staggered within that motion, not on timers. */
@Composable
internal fun Modifier.r28SettingsReveal(progress: () -> Float, index: Int): Modifier {
    if (!LocalMotionPolicy.current.loopsEnabled) return this
    val offset = with(LocalDensity.current) { 12.dp.toPx() }
    return graphicsLayer {
        val threshold = (index * .07f).coerceAtMost(.30f)
        val p = ((progress() - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        // Keep labels visible and never delay input.
        alpha = .6f + .4f * p
        translationY = offset * (1f - p)
    }
}


@Composable
internal fun Modifier.r28ProgressiveHeader(list: LazyListState): Modifier {
    val distance = with(LocalDensity.current) { 56.dp.toPx() }.coerceAtLeast(1f)
    val tone = MaterialTheme.colorScheme.surfaceContainerHigh
    return drawBehind {
        val fraction = if (list.firstVisibleItemIndex > 0) 1f
            else (list.firstVisibleItemScrollOffset / distance).coerceIn(0f, 1f)
        if (fraction > 0f) drawRect(Brush.verticalGradient(
            listOf(tone.copy(alpha = .88f * fraction), tone.copy(alpha = .48f * fraction), Color.Transparent)
        ))
    }
}
