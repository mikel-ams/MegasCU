package com.ams.megascu.utils

/** Pure retention and input policy; no Android dependencies. */
internal object DiagnosticPolicy {
    const val DAY = 86_400_000L
    const val LIMIT = 20 * 1024 * 1024L
    const val MAX_LINE = 2048
    const val MAX_REPORT = LIMIT + 65_536L
    const val RECENT = 200
    val periods = listOf(7, 30, 90)
    val requiredFields = setOf("time", "event", "session", "version", "build")
    val ussdFields = setOf("queryType", "source", "retryAttempt", "timeoutMs", "errorType", "failureReason")
    val powerFields = setOf("processCpuMs", "deviceDischargeUah")
    val optionalFields = setOf("usageBytes", "limitBytes", "thresholdPercent", "operation", "durationMs") + ussdFields + powerFields
    // Remove the entire boundary day rather than retain records older than 90 days.
    // This can shorten retention by less than one day.
    fun oldestDay(now: Long): Long = Math.floorDiv(now - 90 * DAY + DAY - 1, DAY)
    fun keepDay(bucket: Long, now: Long) = bucket in oldestDay(now)..Math.floorDiv(now, DAY)
    fun inPeriod(time: Long, now: Long, days: Int): Boolean {
        require(days in periods)
        return time in (now - days * DAY)..now
    }
    fun validFields(keys: Set<String>) = keys.containsAll(requiredFields) && keys.all { it in requiredFields || it in optionalFields }
    private val versionPattern = Regex(
        """(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)(?:-[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?"""
    )
    fun validVersion(value: String): Boolean = value.length <= 80 && versionPattern.matches(value)
    private val idPattern = Regex("""[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}""")
    fun validId(value: String): Boolean = idPattern.matches(value)
    fun validBuild(value: Long) = value in 1..2_100_000_000L
    fun validTimestamp(value: Long) = value in 0..4_102_444_800_000L
}
