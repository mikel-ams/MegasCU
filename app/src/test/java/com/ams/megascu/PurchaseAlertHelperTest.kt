package com.ams.megascu

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ams.megascu.data.db.PlanStatusEntity
import com.ams.megascu.utils.PurchaseAlertHelper
import org.junit.Assert.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PurchaseAlertHelperTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("purchase-alert-test", Context.MODE_PRIVATE)

    @Test fun availableRechargeWithHealthyBalanceIsInformational() {
        prefs.edit().clear().commit()
        val plan = PlanStatusEntity(balanceCup = 1030.64, nextRechargeDateStr = "Puede recargar saldo", nextRechargeDays = 0)
        val alert = PurchaseAlertHelper.calculateAlertState(plan, prefs)
        assertTrue(alert.isRechargeAlert)
        assertEquals("Recarga de saldo disponible", alert.title)
        assertFalse(alert.rechargeBalanceExhausted)
    }

    @Test fun missingRechargeDateOrUnknownBalanceDoesNotWarn() {
        prefs.edit().clear().commit()
        assertFalse(PurchaseAlertHelper.calculateAlertState(PlanStatusEntity(), prefs).hasAlert)
    }

    @Test fun exhaustedBalanceWithAvailableRechargeWarns() {
        prefs.edit().clear().commit()
        val plan = PlanStatusEntity(balanceCup = 0.0, nextRechargeDateStr = "Puede recargar saldo", nextRechargeDays = 0)
        val alert = PurchaseAlertHelper.calculateAlertState(plan, prefs)
        assertTrue(alert.isRechargeAlert)
        assertEquals("Saldo Agotado", alert.title)
    }

    @Test fun expiringDataStillWarnsWhenBalanceIsHealthy() {
        prefs.edit().clear().commit()
        val plan = PlanStatusEntity(balanceCup = 1030.64, dataMb = 2000, dataDays = 3,
            nextRechargeDateStr = "Puede recargar saldo", nextRechargeDays = 0)
        val alert = PurchaseAlertHelper.calculateAlertState(plan, prefs)
        assertTrue(alert.isDataAlert)
        assertTrue(alert.isRechargeAlert)
        assertTrue(alert.isUnifiedAlert)
    }

    @Test fun simulatedRechargeWarningStillWorksWithPositiveBalance() {
        prefs.edit().clear()
            .putBoolean(PurchaseAlertHelper.KEY_DEV_SIMULATE_ALERT_ENABLED, true)
            .putString(PurchaseAlertHelper.KEY_DEV_SIMULATE_TYPE, "recharge")
            .putInt(PurchaseAlertHelper.KEY_DEV_SIMULATE_RECHARGE_DAYS, 2)
            .commit()
        val alert = PurchaseAlertHelper.calculateAlertState(PlanStatusEntity(balanceCup = 100.0), prefs)
        assertTrue(alert.isRechargeAlert)
        prefs.edit().clear().commit()
    }

    private fun dateIn(days: Long) = LocalDate.now().plusDays(days).format(DateTimeFormatter.ofPattern("dd-MM-uuuu"))

    @Test fun malformedDateAndDefaultZeroNeverWarn() {
        prefs.edit().clear().commit()
        assertFalse(PurchaseAlertHelper.calculateAlertState(
            PlanStatusEntity(nextRechargeDateStr = "fecha desconocida", nextRechargeDays = 0), prefs).isRechargeAlert)
        assertFalse(PurchaseAlertHelper.calculateAlertState(
            PlanStatusEntity(nextRechargeDateStr = "31-02-2027", nextRechargeDays = 0), prefs).isRechargeAlert)
    }

    @Test fun confirmedDateDefinesFiveDayWindowEvenWithStaleStoredCounter() {
        prefs.edit().clear().commit()
        val plan = PlanStatusEntity(balanceCup = 150.0, nextRechargeDateStr = dateIn(5), nextRechargeDays = 0)
        assertEquals(5, PurchaseAlertHelper.calculateAlertState(plan, prefs).rechargeDaysRemaining)
        assertTrue(PurchaseAlertHelper.calculateAlertState(plan, prefs).isRechargeAlert)
        assertFalse(PurchaseAlertHelper.calculateAlertState(plan.copy(nextRechargeDateStr = dateIn(6)), prefs).isRechargeAlert)
    }

    @Test fun rechargePreferenceDoesNotSuppressDataExpiration() {
        prefs.edit().clear().putBoolean("pref_recharge_alert_enabled", false).commit()
        val plan = PlanStatusEntity(balanceCup = 100.0, dataMb = 500, dataDays = 3,
            nextRechargeDateStr = "Puede recargar saldo")
        val state = PurchaseAlertHelper.calculateAlertState(plan, prefs)
        assertTrue(state.isDataAlert)
        assertFalse(state.isRechargeAlert)
    }

    @Test fun acknowledgmentIsPerSubscriptionAndSurvivesAvailabilityMarkerUntilNextCycle() {
        prefs.edit().clear().commit()
        val sim1 = PlanStatusEntity(id = 1, subscriptionId = 11, balanceCup = 100.0, nextRechargeDateStr = dateIn(2))
        val sim2 = sim1.copy(id = 2, subscriptionId = 22)
        PurchaseAlertHelper.observeRechargeCycle(sim1, prefs)
        val cycle = PurchaseAlertHelper.calculateAlertState(sim1, prefs).rechargeCycle
        assertNotNull(cycle)
        PurchaseAlertHelper.markRechargeSeen(sim1, prefs, cycle)
        assertFalse(PurchaseAlertHelper.calculateAlertState(sim1, prefs).isRechargeAlert)
        assertTrue(PurchaseAlertHelper.calculateAlertState(sim2, prefs).isRechargeAlert)
        val available = sim1.copy(nextRechargeDateStr = "Puede recargar saldo", nextRechargeDays = 0)
        PurchaseAlertHelper.observeRechargeCycle(available, prefs)
        assertFalse(PurchaseAlertHelper.calculateAlertState(available, prefs).isRechargeAlert)
        val newCycle = sim1.copy(nextRechargeDateStr = dateIn(4))
        PurchaseAlertHelper.observeRechargeCycle(newCycle, prefs)
        assertTrue(PurchaseAlertHelper.calculateAlertState(newCycle, prefs).isRechargeAlert)
    }

    @Test fun staleAcknowledgmentCannotMuteDifferentCycle() {
        prefs.edit().clear().commit()
        val plan = PlanStatusEntity(subscriptionId = 11, nextRechargeDateStr = dateIn(1))
        PurchaseAlertHelper.observeRechargeCycle(plan, prefs)
        val old = PurchaseAlertHelper.calculateAlertState(plan, prefs).rechargeCycle
        val next = plan.copy(nextRechargeDateStr = dateIn(4))
        PurchaseAlertHelper.observeRechargeCycle(next, prefs)
        PurchaseAlertHelper.markRechargeSeen(next, prefs, old)
        assertTrue(PurchaseAlertHelper.calculateAlertState(next, prefs).isRechargeAlert)
    }
}
