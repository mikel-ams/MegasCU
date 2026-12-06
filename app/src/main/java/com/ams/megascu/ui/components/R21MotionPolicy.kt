package com.ams.megascu.ui.components

/** Pixel units here are physical pixels, not dp. Only the blur radius is in dp. */
internal object R21MotionPolicy {
    const val MaxBlurDp = 24f
    const val ClearBeforeHiddenPx = 16f
    const val ModalDurationMs = 220
    const val PressSinkPx = 3f

    /** No remembered drag position is ever used as an expanded anchor. */
    fun sheetFraction(offsetPx: Float, expandedPx: Float, hiddenPx: Float): Float {
        if (!offsetPx.isFinite() || !expandedPx.isFinite() || !hiddenPx.isFinite() || hiddenPx <= expandedPx) return 0f
        val cutoff = hiddenPx - ClearBeforeHiddenPx
        if (cutoff <= expandedPx) return if (offsetPx <= expandedPx) 1f else 0f
        return ((cutoff - offsetPx) / (cutoff - expandedPx)).coerceIn(0f, 1f)
    }

    /** The outer modifier can consume vertical space before Material measures its anchors. */
    fun measuredAnchors(windowHeightPx: Int, outerSheetHeightPx: Int, innerSheetHeightPx: Int): Pair<Float, Float>? {
        if (windowHeightPx <= 0 || outerSheetHeightPx <= 0 || innerSheetHeightPx <= 0 || outerSheetHeightPx < innerSheetHeightPx) return null
        val hidden = (windowHeightPx - (outerSheetHeightPx - innerSheetHeightPx)).toFloat()
        if (hidden <= 0f) return null
        return (hidden - innerSheetHeightPx).coerceAtLeast(0f) to hidden
    }

    fun maxAbove(fractions: List<Float>, layerIndex: Int): Float =
        fractions.drop((layerIndex + 1).coerceIn(0, fractions.size)).maxOrNull()?.coerceIn(0f, 1f) ?: 0f
}
