package com.ams.megascu.ui.components

import com.ams.megascu.ui.viewmodel.UssdUiState
import com.ams.megascu.ui.viewmodel.UssdPresentationOrigin
import org.junit.Assert.*
import org.junit.Test

class FeedbackMotionTest {
    @Test fun queriesWithSameCodeAreDistinguishedByTitle() {
        val state = UssdUiState.Success("*222#", "raw", "Saldo", "Saldo")
        assertEquals(QueryFeedbackPhase.Success, queryFeedbackPhase("*222#", "Saldo", state))
        assertEquals(QueryFeedbackPhase.Idle, queryFeedbackPhase("*222#", "Vigencia", state))
    }

    @Test fun originIsPreservedOnRealPresentationStates() {
        val source = UssdPresentationOrigin.QuickQueries
        assertEquals(source, UssdUiState.Executing("*222#", "Saldo", source).origin)
        assertEquals(source, UssdUiState.Success("*222#", "raw", "Saldo", "Saldo", source).origin)
        assertEquals(source, UssdUiState.Error("*222#", "Error", "Saldo", source).origin)
        assertNull(UssdUiState.Executing("*222#", "Saldo").origin)
    }

    @Test fun errorAndRunningAreNotSuccess() {
        assertEquals(QueryFeedbackPhase.Running, queryFeedbackPhase("*222#", "Saldo", UssdUiState.Executing("*222#", "Saldo")))
        assertEquals(QueryFeedbackPhase.Failure, queryFeedbackPhase("*222#", "Saldo", UssdUiState.Error("*222#", "Error", "Saldo")))
        assertEquals(QueryFeedbackPhase.Idle, queryFeedbackPhase("*222#", "Saldo", UssdUiState.Idle))
    }

    @Test fun emphasisRequiresRealChangeAndSameSubscription() {
        val before = ResourceUpdateStamp(1, 10, 100L)
        assertTrue(shouldEmphasizeResource(before, before.copy(updatedAt = 200L), true))
        assertFalse(shouldEmphasizeResource(before, before.copy(updatedAt = 200L), false))
        assertFalse(shouldEmphasizeResource(before, before, true))
        assertFalse(shouldEmphasizeResource(before, ResourceUpdateStamp(2, 20, 200L), true))
        assertFalse(shouldEmphasizeResource(before, before.copy(subscriptionId = 20, updatedAt = 200L), true))
        assertFalse(shouldEmphasizeResource(null, before, true))
    }
}
