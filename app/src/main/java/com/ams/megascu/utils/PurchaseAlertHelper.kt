package com.ams.megascu.utils

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.widget.Toast
import com.ams.megascu.data.db.PlanStatusEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class PurchaseAlertState(
    val hasAlert: Boolean = false,
    val isDataAlert: Boolean = false,
    val isRechargeAlert: Boolean = false,
    val isUnifiedAlert: Boolean = false,
    val dataDaysRemaining: Int = 0,
    val rechargeDaysRemaining: Int = 0,
    val title: String = "",
    val description: String = "",
    val rechargeCycle: String? = null,
    val rechargeBalanceExhausted: Boolean = false
)

object PurchaseAlertHelper {
    const val KEY_DEV_SIMULATE_ALERT_ENABLED = "pref_dev_simulate_alerts_enabled"
    const val KEY_DEV_SIMULATE_TYPE = "pref_dev_sim_preset"
    const val KEY_DEV_SIMULATE_DATA_DAYS = "pref_dev_sim_data_days"
    const val KEY_DEV_SIMULATE_RECHARGE_DAYS = "pref_dev_sim_recharge_days"

    const val PREF_DEV_SIMULATE_ALERTS = KEY_DEV_SIMULATE_ALERT_ENABLED
    const val PREF_DEV_SIM_DATA_DAYS = KEY_DEV_SIMULATE_DATA_DAYS
    const val PREF_DEV_SIM_RECHARGE_DAYS = KEY_DEV_SIMULATE_RECHARGE_DAYS
    const val PREF_DEV_SIM_PRESET = KEY_DEV_SIMULATE_TYPE

    const val TRANSFERMOVIL_PACKAGE = "cu.etecsa.cubacel.tr.tm"

    private const val AVAILABLE = "Puede recargar saldo"
    private fun scope(plan: PlanStatusEntity) = plan.subscriptionId?.let { "sub_$it" } ?: "slot_${plan.id}"
    private fun cycleKey(plan: PlanStatusEntity) = "purchase_recharge_cycle_${scope(plan)}"
    private fun seenKey(plan: PlanStatusEntity) = "purchase_recharge_seen_${scope(plan)}"

    internal fun rechargeDate(raw: String): LocalDate? = runCatching {
        val parts = raw.trim().replace('/', '-').replace('.', '-').split('-')
        require(parts.size == 3)
        val day = parts[0].toInt()
        val month = parts[1].toInt()
        val year = parts[2].toInt().let { if (it in 0..99) it + 2000 else it }
        LocalDate.of(year, month, day)
    }.getOrNull()

    private fun rechargeCycle(plan: PlanStatusEntity, prefs: SharedPreferences): String? =
        rechargeDate(plan.nextRechargeDateStr)?.toString()
            ?: if (plan.nextRechargeDateStr.trim().equals(AVAILABLE, true))
                prefs.getString(cycleKey(plan), "available") else null

    /** Record a newly confirmed scheduled date; the later availability marker retains that cycle. */
    fun observeRechargeCycle(plan: PlanStatusEntity?, prefs: SharedPreferences) {
        if (plan == null) return
        val date = rechargeDate(plan.nextRechargeDateStr)?.toString() ?: return
        if (prefs.getString(cycleKey(plan), null) != date) {
            val editor = prefs.edit().putString(cycleKey(plan), date)
            if (prefs.getString(seenKey(plan), null) != date) editor.remove(seenKey(plan))
            editor.apply()
        }
    }

    fun markRechargeSeen(plan: PlanStatusEntity?, prefs: SharedPreferences, cycle: String?) {
        if (plan == null || cycle == null || cycle != rechargeCycle(plan, prefs)) return
        prefs.edit().putString(seenKey(plan), cycle).apply()
    }

    fun calculateAlertState(
        planStatus: PlanStatusEntity?,
        prefs: SharedPreferences
    ): PurchaseAlertState {
        val isSimulated = prefs.getBoolean(KEY_DEV_SIMULATE_ALERT_ENABLED, false)

        val dataDays: Int
        val rechargeDays: Int

        if (isSimulated) {
            val type = prefs.getString(KEY_DEV_SIMULATE_TYPE, "unified") ?: "unified"
            val simData = prefs.getInt(KEY_DEV_SIMULATE_DATA_DAYS, 2)
            val simRecharge = prefs.getInt(KEY_DEV_SIMULATE_RECHARGE_DAYS, 3)
            when (type) {
                "recharge" -> {
                    dataDays = 15 // No alert for data
                    rechargeDays = simRecharge
                }
                "data" -> {
                    dataDays = simData
                    rechargeDays = 15 // No alert for recharge
                }
                else -> {
                    // Unified
                    dataDays = simData
                    rechargeDays = simRecharge
                }
            }
        } else {
            if (planStatus == null) {
                return PurchaseAlertState()
            }
            // Check active resource days (data, minutes, SMS)
            val activeDays = mutableListOf<Int>()
            val totalDataMb = planStatus.dataMb + planStatus.dataLteMb + planStatus.bonusDataMb
            if (planStatus.dataDays > 0 || totalDataMb > 0) {
                if (planStatus.dataDays > 0) activeDays.add(planStatus.dataDays)
            }
            val hasMinutes = planStatus.minutesStr.isNotBlank() &&
                    planStatus.minutesStr != "0" &&
                    planStatus.minutesStr != "0 min"
            if (planStatus.minutesDays > 0 || hasMinutes) {
                if (planStatus.minutesDays > 0) activeDays.add(planStatus.minutesDays)
            }
            if (planStatus.smsDays > 0 || planStatus.smsCount > 0) {
                if (planStatus.smsDays > 0) activeDays.add(planStatus.smsDays)
            }

            dataDays = activeDays.minOrNull() ?: 0
            // nextRechargeDays may be the entity's default zero or stale. Use the confirmed source.
            rechargeDays = when {
                planStatus.nextRechargeDateStr.trim().equals(AVAILABLE, true) -> 0
                else -> rechargeDate(planStatus.nextRechargeDateStr)?.let {
                    ChronoUnit.DAYS.between(LocalDate.now(), it).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                } ?: Int.MAX_VALUE
            }
        }

        // Conditions: alert when less than or equal to 5 days remain
        val isDataAlert = dataDays in 1..5
        // Availability is informational, including with positive balance. Not a payment obligation.
        val cycle = planStatus?.let { rechargeCycle(it, prefs) }
        val isRechargeAlert = rechargeDays in 0..5 && (isSimulated ||
            (planStatus != null && cycle != null &&
                prefs.getBoolean("pref_recharge_alert_enabled", true) &&
                prefs.getString(seenKey(planStatus), null) != cycle))
        val balanceExhausted = planStatus != null && planStatus.balanceCup <= 0.0
        val isUnified = isDataAlert && isRechargeAlert
        val hasAlert = isDataAlert || isRechargeAlert

        if (!hasAlert) {
            return PurchaseAlertState()
        }

        val (title, description) = when {
            isUnified -> {
                Pair(
                    "Alerta de Vencimiento y Recarga",
                    if (isSimulated) "Tus paquetes vencen en $dataDays días y quedan $rechargeDays días para recargar tu saldo."
                    else "Tus paquetes vencen en $dataDays ${if (dataDays == 1) "día" else "días"}. " +
                        if (rechargeDays == 0) "La recarga de saldo está disponible." else "Podrás recargar en $rechargeDays días."
                )
            }
            isDataAlert -> {
                Pair(
                    "Renovación de Paquetes Próxima",
                    "Quedan $dataDays ${if (dataDays == 1) "día" else "días"} para el vencimiento de tus paquetes. Adquiere un nuevo plan para acumular y no perder tus recursos actuales."
                )
            }
            isRechargeAlert -> {
                Pair(
                    if (isSimulated) "Recarga de saldo simulada"
                    else if (balanceExhausted) "Saldo Agotado"
                    else if (rechargeDays == 0) "Recarga de saldo disponible"
                    else "Recarga de saldo próxima",
                    if (isSimulated) "Quedan $rechargeDays días para la recarga simulada."
                    else (if (balanceExhausted) "Tu saldo está agotado. " else "") +
                        if (rechargeDays == 0) "Ya puedes recargar a través de Transfermóvil."
                        else "Podrás recargar en $rechargeDays ${if (rechargeDays == 1) "día" else "días"}."
                )
            }
            else -> Pair("", "")
        }

        return PurchaseAlertState(
            hasAlert = true,
            isDataAlert = isDataAlert,
            isRechargeAlert = isRechargeAlert,
            isUnifiedAlert = isUnified,
            dataDaysRemaining = dataDays,
            rechargeDaysRemaining = rechargeDays,
            title = title,
            description = description,
            rechargeCycle = cycle.takeIf { isRechargeAlert && !isSimulated },
            rechargeBalanceExhausted = balanceExhausted
        )
    }

    fun launchTransfermovil(context: Context) {
        try {
            val pm = context.packageManager
            val intent = pm.getLaunchIntentForPackage(TRANSFERMOVIL_PACKAGE)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } else {
                Toast.makeText(
                    context,
                    "Transfermóvil no se encuentra instalada en el dispositivo",
                    Toast.LENGTH_LONG
                ).show()
            }
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "No fue posible abrir Transfermóvil: ${e.localizedMessage ?: "Error desconocido"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
