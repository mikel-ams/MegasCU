package com.ams.megascu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class R22AboutDepthTest {
    @Test fun depthDisappearsAtBothEnds() {
        assertEquals(0f, r22DepthEnvelope(0f), 0f)
        assertEquals(0f, r22DepthEnvelope(1f), 0f)
        assertEquals(1f, r22DepthEnvelope(0.5f), 0f)
        assertEquals(r22DepthEnvelope(0.25f), r22DepthEnvelope(0.75f), 0f)
    }
    @Test fun revealIsDelayedAndBounded() {
        assertEquals(0f, r22AboutReveal(0.28f), 0f)
        assertEquals(1f, r22AboutReveal(1f), 0.0001f)
        assertEquals(0f, r22AboutReveal(-1f), 0f)
        assertEquals(1f, r22AboutReveal(Float.NaN), 0.0001f)
    }
}
