package com.ams.megascu.ui.components

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class R16SearchMathTest {
    @Test fun endpoints() {
        assertArrayEquals(floatArrayOf(20f, 80f, 340f, 136f), r16SearchBounds(20f, 80f, 340f, 136f, 360f, 720f, 0f), 0.001f)
        assertArrayEquals(floatArrayOf(0f, 0f, 360f, 720f), r16SearchBounds(20f, 80f, 340f, 136f, 360f, 720f, 1f), 0.001f)
    }
    @Test fun midpointAndReverse() {
        val half = r16SearchBounds(20f, 80f, 340f, 136f, 360f, 720f, .5f)
        assertArrayEquals(floatArrayOf(10f, 40f, 350f, 428f), half, 0.001f)
        assertTrue(half[2] - half[0] > 320f)
    }
    @Test fun clampWhenViewportShrinks() {
        val result = r16SearchBounds(-10f, 500f, 999f, 600f, 320f, 400f, .5f)
        assertArrayEquals(floatArrayOf(0f, 200f, 320f, 400f), result, 0.001f)
    }
}
