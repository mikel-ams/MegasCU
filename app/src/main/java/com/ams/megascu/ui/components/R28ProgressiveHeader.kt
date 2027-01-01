package com.ams.megascu.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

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
