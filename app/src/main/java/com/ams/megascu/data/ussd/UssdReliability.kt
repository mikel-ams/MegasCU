package com.ams.megascu.data.ussd

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex

internal object UssdReliability {
    const val TIMEOUT_MS = 20_000L
    const val INTERVAL_MS = 1_200L
    const val TIMEOUT_COOLDOWN_MS = 3_000L
    // External dialer does not expose completion to this app. Best-effort quiet period.
    const val EXTERNAL_COOLDOWN_MS = 30_000L
    const val MAX_RETRIES = 1
    fun queryType(code: String): UssdQueryType = when (code.trim()) {
        "*111#" -> UssdQueryType.BALANCE
        "*222#" -> UssdQueryType.BALANCE
        "*222*328#" -> UssdQueryType.DATA_BALANCE
        "*222*266#" -> UssdQueryType.BONUS
        "*222*869#" -> UssdQueryType.MINUTES
        "*222*767#" -> UssdQueryType.SMS
        "*222*732#" -> UssdQueryType.RECHARGE_STATUS
        else -> UssdQueryType.OTHER
    }
    fun isRead(code: String) = queryType(code) != UssdQueryType.OTHER
    fun canRetry(code: String, error: UssdResult.Error, attempt: Int): Boolean =
        attempt in 0 until MAX_RETRIES && isRead(code) &&
            (error.errorType == UssdErrorType.TIMEOUT ||
                (error.errorType == UssdErrorType.NETWORK_ERROR && error.reason == UssdFailureReason.SERVICE_UNAVAILABLE))
}

// These enums are the entire exported vocabulary. No raw USSD, SIM or response fields.
internal enum class UssdQueryType { BALANCE, DATA_BALANCE, BONUS, MINUTES, SMS, RECHARGE_STATUS, OTHER }
enum class UssdSource { MANUAL, BACKGROUND, WIDGET, FOREGROUND }
enum class UssdFailureReason { UNKNOWN, BUSY, INVALID_CODE, PERMISSION, NO_SIM, SIM_CHANGED, OTHER_OPERATOR,
    TIMEOUT, EMPTY_RESPONSE, UNRECOGNIZED_RESPONSE, CARRIER_REJECTED, SERVICE_UNAVAILABLE,
    MODEM_FAILURE, TRANSMISSION, UNSUPPORTED_ANDROID, STORAGE }

/** Single in-process gate shared across all executor instances and both SIMs. */
internal class UssdRadioGate(private val now: () -> Long, private val sleep: suspend (Long) -> Unit = { delay(it) }) {
    private val mutex = Mutex()
    @Volatile private var readyAt = 0L
    val busy: Boolean get() = mutex.isLocked
    suspend fun acquireRead() {
        mutex.lock()
        try { val remaining = readyAt - now(); if (remaining > 0) sleep(remaining) }
        catch (e: Throwable) { mutex.unlock(); throw e }
    }
    fun tryAcquireImmediate(): Boolean {
        if (!mutex.tryLock()) return false
        if (now() < readyAt) { mutex.unlock(); return false }
        return true
    }
    fun release(cooldown: Long) {
        readyAt = maxOf(readyAt, now() + cooldown)
        mutex.unlock()
    }
}
