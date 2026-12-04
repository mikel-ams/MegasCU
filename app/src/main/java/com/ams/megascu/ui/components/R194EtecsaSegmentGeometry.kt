package com.ams.megascu.ui.components

/** Pixel geometry, independent of density and Compose, for the three connected rows. */
internal data class R194EtecsaSegmentGeometry(val height: Int, val gap: Int, val count: Int) {
    val totalHeight: Int get() = count * height + (count - 1).coerceAtLeast(0) * gap
    fun top(index: Int): Int = index * (height + gap)
    fun contentTop(index: Int, naturalHeight: Int): Int = top(index) + (height - naturalHeight) / 2
}

internal fun r194SegmentGeometry(minHeight: Int, gap: Int, naturalHeights: List<Int>): R194EtecsaSegmentGeometry =
    R194EtecsaSegmentGeometry(maxOf(minHeight, naturalHeights.maxOrNull() ?: 0), gap, naturalHeights.size)

/** Preserve the existing narrow-pane and enlarged-font fallback. */
internal fun r194StackActions(innerWidthDp: Float, fontScale: Float): Boolean =
    innerWidthDp < 260f || fontScale > 1.3f
