package com.ams.megascu

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ams.megascu.data.ussd.LineProfile
import com.ams.megascu.data.ussd.LineType
import com.ams.megascu.data.ussd.UssdBatchReport
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class R26LineProfileTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun resetProfiles() {
        for (id in listOf(101, 202, 303)) LineProfile.set(context, id, LineType.Automatic)
    }

    @Test fun profilesAreIsolatedAndUnknownSimIsPersonalByDefault() {
        LineProfile.set(context, 101, LineType.Corporate)
        LineProfile.set(context, 202, LineType.Personal)
        assertEquals(listOf("*111#"), LineProfile.codes(context, 101, UssdBatchReport.STATUS_CODES))
        assertEquals(UssdBatchReport.STATUS_CODES, LineProfile.codes(context, 202, UssdBatchReport.STATUS_CODES))
        assertEquals(UssdBatchReport.STATUS_CODES, LineProfile.codes(context, 303, UssdBatchReport.STATUS_CODES))
        assertEquals(UssdBatchReport.STATUS_CODES, LineProfile.codes(context, null, UssdBatchReport.STATUS_CODES))
        assertFalse(LineProfile.verified(context, 101))
        assertFalse(LineProfile.automaticAllowed(context, 101))
        assertTrue(LineProfile.automaticAllowed(context, 202))
        LineProfile.markVerified(context, 101)
        assertTrue(LineProfile.verified(context, 101))
        assertTrue(LineProfile.automaticAllowed(context, 101))
        assertFalse(LineProfile.verified(context, 202))
        LineProfile.set(context, 101, LineType.Personal)
        assertFalse(LineProfile.verified(context, 101))
        assertFalse(LineProfile.corporate(context, 101))
    }

    @Test fun automaticRequiresSuccessfulEvidenceAndExplicitPersonalIsPreserved() {
        assertFalse(LineProfile.corporate(context, 303))
        LineProfile.markVerified(context, 303)
        assertTrue(LineProfile.corporate(context, 303))
        LineProfile.set(context, 202, LineType.Personal)
        LineProfile.markVerified(context, 202)
        assertFalse(LineProfile.corporate(context, 202))
    }
}
