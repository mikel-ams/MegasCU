package com.ams.megascu.utils

import org.junit.Assert.*
import org.junit.Test

class DiagnosticPolicyTest {
    @Test fun retentionNeverKeepsAnExpiredBoundaryDay() {
        val now = 20_000 * DiagnosticPolicy.DAY + 1234
        assertFalse(DiagnosticPolicy.keepDay(19_910, now))
        assertTrue(DiagnosticPolicy.keepDay(19_911, now))
        assertTrue(DiagnosticPolicy.keepDay(20_000, now))
        assertFalse(DiagnosticPolicy.keepDay(20_001, now))
        assertTrue(DiagnosticPolicy.keepDay(19_910, 20_000 * DiagnosticPolicy.DAY))
    }
    @Test fun periodsRejectOldFutureAndInvalidWindows() {
        val now = 20_000 * DiagnosticPolicy.DAY
        for (days in DiagnosticPolicy.periods) {
            assertTrue(DiagnosticPolicy.inPeriod(now - days * DiagnosticPolicy.DAY, now, days))
            assertFalse(DiagnosticPolicy.inPeriod(now - days * DiagnosticPolicy.DAY - 1, now, days))
            assertFalse(DiagnosticPolicy.inPeriod(now + 1, now, days))
        }
        assertTrue(runCatching { DiagnosticPolicy.inPeriod(now, now, 91) }.isFailure)
    }
    @Test fun fieldsAndIdentifiersAreRestricted() {
        val fields = DiagnosticPolicy.requiredFields
        assertTrue(DiagnosticPolicy.validFields(fields))
        assertTrue(DiagnosticPolicy.validFields(fields + DiagnosticPolicy.optionalFields))
        assertFalse(DiagnosticPolicy.validFields(fields + "phone"))
        assertFalse(DiagnosticPolicy.validFields(fields - "time"))
        assertTrue(DiagnosticPolicy.validId("12345678-1234-1234-1234-123456789abc"))
        assertFalse(DiagnosticPolicy.validId("phone-number"))
        assertTrue(DiagnosticPolicy.validVersion("0.11.0"))
        assertTrue(DiagnosticPolicy.validVersion("1.0.0-rc.1+270"))
        assertFalse(DiagnosticPolicy.validVersion("0.11.0 secret"))
        assertFalse(DiagnosticPolicy.validVersion("01.11.0"))
        assertTrue(DiagnosticPolicy.validBuild(267))
        assertFalse(DiagnosticPolicy.validBuild(0))
        assertFalse(DiagnosticPolicy.validBuild(2_100_000_001))
    }
}
