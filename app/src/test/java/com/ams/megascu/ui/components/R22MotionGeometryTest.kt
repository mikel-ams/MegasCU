package com.ams.megascu.ui.components

import org.junit.Assert.*
import org.junit.Test

class R22MotionGeometryTest {
    @Test fun originUsesActualRootOffset() {
        assertEquals(R22Origin(0.75f, 0.125f, 0.875f, 0.25f),
            r22NormalizeBounds(320f, 120f, 370f, 220f, 20f, 20f, 400f, 800f))
    }
    @Test fun missingOrOffscreenBoundsDoNotInventAnchor() {
        assertNull(r22NormalizeBounds(0f, 0f, 20f, 20f, 0f, 0f, 0f, 100f))
        assertNull(r22NormalizeBounds(200f, 0f, 220f, 20f, 0f, 0f, 100f, 100f))
        assertNull(r22NormalizeBounds(Float.NaN, 0f, 20f, 20f, 0f, 0f, 100f, 100f))
    }
    @Test fun calendarPivotClampsToSheet() {
        assertEquals(0.75f, r22Pivot(350f, 50f, 400f)!!, 0.0001f)
        assertEquals(0f, r22Pivot(-10f, 50f, 400f)!!, 0f)
        assertEquals(1f, r22Pivot(900f, 50f, 400f)!!, 0f)
        assertNull(r22Pivot(100f, Float.NaN, 400f))
    }
    @Test fun scaleRestoresExactlyAndClamps() {
        assertEquals(0.88f, r22CalendarScale(-1f), 0.0001f)
        assertEquals(1f, r22CalendarScale(1f), 0.0001f)
        assertEquals(1f, r22CalendarScale(Float.NaN), 0.0001f)
        assertEquals(20f, r22Mix(0f, 40f, 0.5f), 0f)
    }
}
