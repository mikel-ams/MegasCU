package com.ams.megascu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPolicyTest {
    @Test fun loopsRunOnlyWhenNothingAsksForLessMotion() {
        assertTrue(MotionPolicy().loopsEnabled)
        assertFalse(MotionPolicy(reduceMotion = true).loopsEnabled)
        assertFalse(MotionPolicy(powerSaver = true).loopsEnabled)
        assertFalse(MotionPolicy(reduceMotion = true, powerSaver = true).loopsEnabled)
    }

    @Test fun defaultPolicyNeverRemovesMotion() {
        val policy = MotionPolicy()
        assertFalse(policy.reduceMotion)
        assertFalse(policy.powerSaver)
    }

    @Test fun pressScaleIsASingleUniformToken() {
        assertEquals(0.95f, MegasPress.Scale, 0f)
    }
}
