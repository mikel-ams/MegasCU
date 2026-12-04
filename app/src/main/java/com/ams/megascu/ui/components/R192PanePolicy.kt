package com.ams.megascu.ui.components

/** Coordinates are local physical pixels. A zero-width separating fold is valid. */
internal object R192PanePolicy {
    enum class Axis { X, Y }
    data class Fold(val axis: Axis, val start: Int, val end: Int)
    data class Plan(val axis: Axis, val before: Int, val gap: Int, val after: Int, val split: Boolean)

    fun plan(width: Int, height: Int, fold: Fold?, minWidth: Int, minHeight: Int,
             expandedWidth: Int, virtualGap: Int, allowSplit: Boolean = true): Plan? {
        if (width <= 0 || height <= 0) return null
        if (fold != null) {
            val extent = if (fold.axis == Axis.X) width else height
            if (fold.end >= 0 && fold.start <= extent && fold.end >= fold.start) {
                val before = fold.start.coerceIn(0, extent)
                val end = fold.end.coerceIn(before, extent)
                val after = extent - end
                val minimum = if (fold.axis == Axis.X) minWidth else minHeight
                return Plan(fold.axis, before, end - before, after, allowSplit && before >= minimum && after >= minimum)
            }
        }
        if (allowSplit && width >= expandedWidth && width - virtualGap >= 2 * minWidth) {
            val before = (width - virtualGap) / 2
            return Plan(Axis.X, before, virtualGap, width - before - virtualGap, true)
        }
        return null
    }
}
