package com.ams.megascu.ui.components

import org.junit.Assert.*
import org.junit.Test

class R28MotionMathTest {
    @Test fun connectedGroupExpandsPressedAndConservesTotalWidth() {
        val pair = elasticSegmentWeights(listOf(true, false), .15f)
        assertEquals(1.15f, pair[0], .001f)
        assertEquals(.85f, pair[1], .001f)
        val weights = elasticSegmentWeights(listOf(false, true, false), .15f)
        assertEquals(1.15f, weights[1], .001f)
        assertEquals(.925f, weights[0], .001f)
        assertEquals(3f, weights.sum(), .001f)
        assertEquals(listOf(1f, 1f), elasticSegmentWeights(listOf(false, false), .15f))
        assertEquals(listOf(1f, 1f), elasticSegmentWeights(listOf(true, true), .15f))
    }

    @Test fun reducedMotionAndMultitouchCannotCauseWidthOverflow() {
        assertEquals(listOf(1f, 1f), elasticSegmentWeights(listOf(true, false), 0f))
        val weights = elasticSegmentWeights(listOf(true, true, true, false), .15f)
        assertEquals(4f, weights.sum(), .001f)
        assertTrue(weights.all { it >= .649f && it <= 1.301f })
    }
}
