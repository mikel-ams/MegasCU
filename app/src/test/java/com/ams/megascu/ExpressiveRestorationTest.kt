package com.ams.megascu

import com.ams.megascu.ui.components.edgeFadeFraction
import com.ams.megascu.widget.WidgetRestorePolicy
import org.junit.Assert.*
import org.junit.Test

class ExpressiveRestorationTest {
    @Test fun edgesAreClampedAndProgressive() {
        assertEquals(0f, edgeFadeFraction(0f, 32f), 0.0001f)
        assertEquals(0.5f, edgeFadeFraction(16f, 32f), 0.0001f)
        assertEquals(1f, edgeFadeFraction(100f, 32f), 0.0001f)
        assertEquals(0f, edgeFadeFraction(-20f, 32f), 0.0001f)
        assertEquals(1f, edgeFadeFraction(1f, 0f), 0.0001f)
    }

    @Test fun snapshotsRequireVerifiedSubscriptionAndTimestamp() {
        assertTrue(WidgetRestorePolicy.canUseSnapshot(42, 42, 100L))
        assertFalse(WidgetRestorePolicy.canUseSnapshot(null, 42, 100L))
        assertFalse(WidgetRestorePolicy.canUseSnapshot(null, null, 100L))
        assertFalse(WidgetRestorePolicy.canUseSnapshot(42, 43, 100L))
        assertFalse(WidgetRestorePolicy.canUseSnapshot(42, 42, 0L))
        assertFalse(WidgetRestorePolicy.canUseSnapshot(-1, -1, 100L))
    }
}
