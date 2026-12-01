package com.ams.megascu.ui.components

internal fun edgeFadeFraction(distance: Float, threshold: Float): Float =
    (distance / threshold.coerceAtLeast(1f)).coerceIn(0f, 1f)
