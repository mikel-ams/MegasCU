package com.ams.megascu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R134JourneyMotionTest {
    @Test fun labelChangesDuringMotionNotAtSettlement() {
        assertEquals(0f, r134JourneyLabelBlend(0f), .0001f)
        assertEquals(0f, r134JourneyLabelBlend(.35f), .0001f)
        assertEquals(.5f, r134JourneyLabelBlend(.50f), .0001f)
        assertEquals(1f, r134JourneyLabelBlend(.65f), .0001f)
        assertEquals(1f, r134JourneyLabelBlend(1f), .0001f)
    }

    @Test fun labelProgressIsMonotonicAndClamped() {
        var previous = 0f
        for (step in -10..110) {
            val blend = r134JourneyLabelBlend(step / 100f)
            assertTrue(blend in 0f..1f)
            assertTrue(blend >= previous)
            previous = blend
        }
    }

    @Test fun reverseGestureRetracesLabelBlend() {
        val forward = (0..100).map { r134JourneyLabelBlend(it / 100f) }
        val backward = (100 downTo 0).map { r134JourneyLabelBlend(it / 100f) }
        assertEquals(forward, backward.reversed())
    }

    @Test fun finishAnchorFitsOnlyWithinViewport() {
        assertTrue(r134JourneyAnchorFits(60f, 640f, 560f, 56f))
        assertFalse(r134JourneyAnchorFits(60f, 640f, 50f, 56f))
        assertFalse(r134JourneyAnchorFits(60f, 640f, 620f, 56f))
        assertFalse(r134JourneyAnchorFits(60f, 90f, 60f, 56f))
        assertFalse(r134JourneyAnchorFits(0f, 0f, 0f, 0f))
    }
}
