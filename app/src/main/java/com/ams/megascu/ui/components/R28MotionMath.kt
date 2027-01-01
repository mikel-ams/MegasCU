package com.ams.megascu.ui.components

/** Fixed width elastic group: a pressed member gains [ratio], evenly borrowed from idle members. */
internal fun elasticSegmentWeights(pressed: List<Boolean>, ratio: Float): List<Float> {
    if (pressed.size < 2 || pressed.all { it } || pressed.none { it }) return pressed.map { 1f }
    val count = pressed.count { it }
    val idle = pressed.size - count
    val expansion = ratio.coerceIn(0f, 0.3f).coerceAtMost(idle * 0.35f / count)
    return pressed.map { if (it) 1f + expansion else 1f - expansion * count / idle }
}
