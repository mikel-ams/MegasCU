package com.ams.megascu

import com.ams.megascu.data.ussd.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class UssdReliabilityTest {
    @Test fun retryIsOnlyForExplicitReadAllowlistAndTransientErrors() {
        val timeout = UssdResult.Error(UssdErrorType.TIMEOUT, "test", UssdFailureReason.TIMEOUT)
        val unavailable = UssdResult.Error(UssdErrorType.NETWORK_ERROR, "test", UssdFailureReason.SERVICE_UNAVAILABLE)
        val denied = UssdResult.Error(UssdErrorType.NETWORK_ERROR, "test", UssdFailureReason.PERMISSION)
        for (code in UssdBatchReport.STATUS_CODES) {
            assertTrue(UssdReliability.canRetry(code, timeout, 0))
            assertTrue(UssdReliability.canRetry(code, unavailable, 0))
            assertFalse(UssdReliability.canRetry(code, denied, 0))
            assertFalse(UssdReliability.canRetry(code, timeout, 1))
        }
        for (code in listOf("*133#", "*133*1*4*1#", "*234#", "*662#", "*222*468#", "*999#")) {
            assertFalse(UssdReliability.canRetry(code, timeout, 0))
            assertFalse(UssdReliability.canRetry(code, unavailable, 0))
        }
    }
    @Test fun sharedGateEnforcesNormalAndTimeoutCooldown() = runBlocking {
        var clock = 100L
        val pauses = mutableListOf<Long>()
        val gate = UssdRadioGate({ clock }) { pauses += it; clock += it }
        gate.acquireRead()
        assertFalse(gate.tryAcquireImmediate())
        gate.release(UssdReliability.INTERVAL_MS)
        assertFalse(gate.tryAcquireImmediate())
        gate.acquireRead()
        assertEquals(listOf(1200L), pauses)
        gate.release(UssdReliability.TIMEOUT_COOLDOWN_MS)
        gate.acquireRead()
        assertEquals(listOf(1200L, 3000L), pauses)
        gate.release(0)
        assertTrue(gate.tryAcquireImmediate())
        gate.release(0)
    }
    @Test fun cancellingDuringCooldownDoesNotLeakMutex() = runBlocking {
        val waiting = CompletableDeferred<Unit>()
        val gate = UssdRadioGate({ 0L }) { waiting.complete(Unit); awaitCancellation() }
        gate.acquireRead(); gate.release(3000)
        val job = launch { gate.acquireRead() }
        waiting.await(); job.cancelAndJoin()
        assertFalse(gate.busy)
        assertFalse(gate.tryAcquireImmediate())
    }
}
