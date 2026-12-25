package com.ams.megascu.ui.components

/** Normalized bounds relative to the Activity content; survives size changes without pixel assumptions. */
internal data class R22Origin(val left: Float, val top: Float, val right: Float, val bottom: Float)

internal fun r22NormalizeBounds(left: Float, top: Float, right: Float, bottom: Float,
    rootLeft: Float, rootTop: Float, rootWidth: Float, rootHeight: Float): R22Origin? {
    if (!listOf(left, top, right, bottom, rootLeft, rootTop, rootWidth, rootHeight).all { it.isFinite() } ||
        rootWidth <= 0f || rootHeight <= 0f || right <= left || bottom <= top) return null
    val l = ((left - rootLeft) / rootWidth).coerceIn(0f, 1f)
    val t = ((top - rootTop) / rootHeight).coerceIn(0f, 1f)
    val r = ((right - rootLeft) / rootWidth).coerceIn(0f, 1f)
    val b = ((bottom - rootTop) / rootHeight).coerceIn(0f, 1f)
    return if (r > l && b > t) R22Origin(l, t, r, b) else null
}

internal fun r22Progress(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f
internal fun r22Pivot(anchorX: Float, left: Float, width: Float): Float? =
    if (anchorX.isFinite() && left.isFinite() && width.isFinite() && width > 0f)
        ((anchorX - left) / width).coerceIn(0f, 1f) else null
internal fun r22CalendarScale(progress: Float): Float = 0.88f + 0.12f * r22Progress(progress)
internal fun r22Mix(start: Float, end: Float, progress: Float): Float = start + (end - start) * r22Progress(progress)

internal fun r22DepthEnvelope(progress: Float): Float {
    val p = r22Progress(progress)
    return 4f * p * (1f - p)
}

internal fun r22AboutReveal(progress: Float): Float =
    ((r22Progress(progress) - 0.28f) / 0.72f).coerceIn(0f, 1f)

internal fun r26MaxRadius(x: Float, y: Float, width: Float, height: Float): Float {
    val dx = maxOf(x, width - x)
    val dy = maxOf(y, height - y)
    return kotlin.math.sqrt(dx * dx + dy * dy)
}

internal fun r26OrbitAlpha(progress: Float): Float {
    val t = (r22Progress(progress) / .30f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun r26LogoProgress(progress: Float): Float =
    ((r22Progress(progress) - .30f) / .70f).coerceIn(0f, 1f)

internal fun r26LogoScale(progress: Float): Float {
    val t = r26LogoProgress(progress)
    return if (t < .78f) r22Mix(.48f, 1.055f, t / .78f)
    else r22Mix(1.055f, 1f, (t - .78f) / .22f)
}
