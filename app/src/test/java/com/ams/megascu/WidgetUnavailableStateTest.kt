package com.ams.megascu

import com.ams.megascu.data.db.PlanStatusEntity
import com.ams.megascu.widget.MegasWidgetProvider
import org.junit.Assert.*
import org.junit.Test

class WidgetUnavailableStateTest {
    @Test fun unknownDataIsNotPresentedAsZero() {
        for (kind in listOf("saldo", "megas", "llamadas", "mensajes")) {
            val data = MegasWidgetProvider.getParamData(kind, null)
            assertEquals("—", data.value)
            assertFalse(data.showBadge)
            assertNull(data.daysText)
        }
    }

    @Test fun aVerifiedZeroBalanceRemainsZero() {
        val plan = PlanStatusEntity(balanceCup = 0.0, lastUpdatedTimestamp = 100L)
        assertEquals("0.00 CUP", MegasWidgetProvider.getParamData("saldo", plan).value)
    }
}
