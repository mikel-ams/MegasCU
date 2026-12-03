package com.ams.megascu.ui.components

/** Pixel-space interpolation with clamped anchor and fixed full-screen endpoints. */
internal fun r16SearchBounds(left: Float, top: Float, right: Float, bottom: Float,
    width: Float, height: Float, progress: Float): FloatArray {
    val w = width.coerceAtLeast(0f)
    val h = height.coerceAtLeast(0f)
    val l = left.coerceIn(0f, w)
    val t = top.coerceIn(0f, h)
    val r = right.coerceIn(l, w)
    val b = bottom.coerceIn(t, h)
    val p = progress.coerceIn(0f, 1f)
    return floatArrayOf(l * (1f - p), t * (1f - p), r + (w - r) * p, b + (h - b) * p)
}
