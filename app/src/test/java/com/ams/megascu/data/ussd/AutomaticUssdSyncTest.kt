package com.ams.megascu.data.ussd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticUssdSyncTest {
    @Test fun respectsSavedIntervalsAndRejectsUnknownValues() {
        for (hours in listOf(0, 1, 2, 3, 6, 12, 24)) {
            assertEquals(hours, AutomaticUssdSync.normalize(hours))
        }
        assertEquals(1, AutomaticUssdSync.normalize(-1))
    }

    @Test fun nearbyStartsDoNotDuplicateRound() {
        val last = 100_000_000L
        assertFalse(AutomaticUssdSync.due(last, last + 9_000L, 1))
        assertTrue(AutomaticUssdSync.due(last, last + 3_600_000L, 1))
        assertFalse(AutomaticUssdSync.due(last, last + 3_600_000L, 0, foreground = true))
        assertTrue(AutomaticUssdSync.due(last, last + 7_200_000L, 0, foreground = true))
        assertFalse(AutomaticUssdSync.due(last, last + 3_600_000L, 1, foreground = true))
        assertTrue(AutomaticUssdSync.due(last, last - 1, 2))
    }
}
