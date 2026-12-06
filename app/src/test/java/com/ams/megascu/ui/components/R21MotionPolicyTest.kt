package com.ams.megascu.ui.components

import org.junit.Assert.*
import org.junit.Test

class R21MotionPolicyTest {
    @Test fun cutoffIsSixteenPhysicalPixelsBeforeHidden() {
        assertEquals(1f, R21MotionPolicy.sheetFraction(60f, 60f, 1000f), 0.00001f)
        assertEquals(0.5f, R21MotionPolicy.sheetFraction(522f, 60f, 1000f), 0.00001f)
        assertTrue(R21MotionPolicy.sheetFraction(983f, 60f, 1000f) > 0f)
        for (offset in 984..1000) assertEquals(0f, R21MotionPolicy.sheetFraction(offset.toFloat(), 60f, 1000f), 0f)
    }
    @Test fun dragIsMonotonicAndReversible() {
        val values = (60..1000).map { R21MotionPolicy.sheetFraction(it.toFloat(), 60f, 1000f) }
        assertTrue(values.zipWithNext().all { (a,b) -> a >= b })
        assertEquals(values[400], R21MotionPolicy.sheetFraction(460f, 60f, 1000f), 0f)
        assertEquals(1f, R21MotionPolicy.sheetFraction(-20f, 60f, 1000f), 0f)
        assertEquals(0f, R21MotionPolicy.sheetFraction(1100f, 60f, 1000f), 0f)
    }
    @Test fun measuredAnchorsRespectInsetsAndSheetSize() {
        assertEquals(0f to 920f, R21MotionPolicy.measuredAnchors(1000, 1000, 920))
        assertEquals(420f to 920f, R21MotionPolicy.measuredAnchors(1000, 580, 500))
        assertEquals(500f to 1000f, R21MotionPolicy.measuredAnchors(1000, 500, 500))
        assertNull(R21MotionPolicy.measuredAnchors(0, 0, 0))
    }
    @Test fun invalidInputsAreClear() {
        assertEquals(0f, R21MotionPolicy.sheetFraction(Float.NaN, 0f, 100f), 0f)
        assertEquals(0f, R21MotionPolicy.sheetFraction(50f, 100f, 100f), 0f)
        assertEquals(0f, R21MotionPolicy.sheetFraction(50f, 0f, Float.POSITIVE_INFINITY), 0f)
    }
    @Test fun layersOnlyBlurTheirOwnBackground() {
        val layers = listOf(1f, 0.6f, 0.2f)
        assertEquals(1f, R21MotionPolicy.maxAbove(layers, -1), 0f)
        assertEquals(0.6f, R21MotionPolicy.maxAbove(layers, 0), 0f)
        assertEquals(0.2f, R21MotionPolicy.maxAbove(layers, 1), 0f)
        assertEquals(0f, R21MotionPolicy.maxAbove(layers, 2), 0f)
        assertEquals(0f, R21MotionPolicy.maxAbove(emptyList(), -1), 0f)
    }
}
