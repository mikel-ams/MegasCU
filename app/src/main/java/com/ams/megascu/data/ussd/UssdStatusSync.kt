package com.ams.megascu.data.ussd

import android.content.Context
import com.ams.megascu.utils.Diagnostics
import com.ams.megascu.MegasApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** All status reads use the same retry policy. Each attempt has its own diagnostic pair. */
class UssdStatusSync(private val context: Context, private val executor: UssdExecutor = UssdExecutor(context),
    private val source: UssdSource = UssdSource.MANUAL) {
    companion object { private val statusMutex = Mutex() }

    suspend fun query(code: String, simSlot: Int): UssdResult {
        val subscription = SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot)
        // Serialize read+save, so an older result cannot overwrite a newer read of the same resources.
        return if (UssdReliability.isRead(code)) statusMutex.withLock { queryWithRetry(code, simSlot, subscription) }
        else queryWithRetry(code, simSlot, subscription)
    }

    private suspend fun queryWithRetry(code: String, simSlot: Int, subscription: Int?): UssdResult {
        var attempt = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val operation = Diagnostics.beginUssd(UssdReliability.queryType(code), source, attempt)
            var terminal = Diagnostics.Event.USSD_ERROR
            var failure: UssdResult.Error? = null
            val result = try {
                queryAndSave(code, simSlot, subscription).also {
                    if (it is UssdResult.Success) terminal = Diagnostics.Event.USSD_OK
                    else failure = it as UssdResult.Error
                }
            } catch (e: CancellationException) {
                terminal = Diagnostics.Event.CANCELLED
                throw e
            } finally {
                Diagnostics.finishUssd(operation, terminal, failure)
            }
            if (result !is UssdResult.Error || !UssdReliability.canRetry(code, result, attempt)) return result
            // Never replay against a different or unknown physical subscription.
            if ((!executor.isEmulator() && subscription == null) ||
                subscription != SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot)) return result
            attempt++
            // The shared radio gate enforces the cooldown before the next transmission.
        }
    }

    private suspend fun queryAndSave(code: String, simSlot: Int, subscriptionBefore: Int?): UssdResult {
        if (subscriptionBefore != SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot))
            return UssdResult.Error(UssdErrorType.INVALID_RESPONSE, "La SIM cambió durante la consulta. Vuelve a actualizar.", UssdFailureReason.SIM_CHANGED)
        val result = try {
            executor.executeUssdSuspend(code, simSlot, allowDialFallback = false,
                expectedSubscriptionId = subscriptionBefore, enforceSubscriptionIdentity = true,
                backgroundSync = source == UssdSource.BACKGROUND)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { return UssdResult.Error(UssdErrorType.UNKNOWN, "No se pudo ejecutar la consulta.", UssdFailureReason.TRANSMISSION) }
        if (result !is UssdResult.Success) return result
        // Menus, purchases and unknown commands never persist a synthetic balance response.
        // Preserve other direct read-only displays without assuming a write is safe.
        if (!UssdReliability.isRead(code)) return result
        if (subscriptionBefore != SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot))
            return UssdResult.Error(UssdErrorType.INVALID_RESPONSE, "La SIM cambió durante la consulta. Vuelve a actualizar.", UssdFailureReason.SIM_CHANGED)
        val parsed = try { UssdStatusResponseValidator.parse(result.response, code) }
        catch (_: Exception) { null }
            ?: return UssdResult.Error(UssdErrorType.INVALID_RESPONSE,
                "No se reconoció la respuesta de ${UssdBatchReport.labelForCode(code)}. Vuelve a consultar.", UssdFailureReason.UNRECOGNIZED_RESPONSE)
        return try {
            val repository = (context.applicationContext as MegasApplication).repository
            repository.saveParsedData(parsed, result.response, simSlot = simSlot, recordDataSample = code == "*222*328#",
                expectedSubscriptionId = subscriptionBefore, enforceSubscriptionIdentity = true,
                deferWidgetAndAlertUpdates = source == UssdSource.BACKGROUND)
            result
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { UssdResult.Error(UssdErrorType.UNKNOWN, "No se pudo guardar la consulta.", UssdFailureReason.STORAGE) }
    }

    suspend fun run(codes: List<String>, simSlot: Int): UssdBatchReport {
        val report = UssdBatchReport()
        val initial = SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot)
        for (code in codes.distinct()) {
            if (source == UssdSource.BACKGROUND && !AutomaticUssdSync.backgroundAllowed(context)) break
            // A batch is bound to its original SIM. Do not mix resources from swapped cards.
            val result = if (initial != SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot))
                UssdResult.Error(UssdErrorType.INVALID_RESPONSE, "La SIM cambió durante la actualización.", UssdFailureReason.SIM_CHANGED)
            else if (UssdReliability.isRead(code)) statusMutex.withLock { queryWithRetry(code, simSlot, initial) }
            else queryWithRetry(code, simSlot, initial)
            report.record(code, result)
        }
        return report
    }
}
