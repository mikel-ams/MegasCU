package com.ams.megascu.utils

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiagnosticReportCodecTest {
    private fun row(time: Long = 1_796_311_440_000L, event: String = "START") = JSONObject()
        .put("time", time).put("event", event).put("version", "0.11.0").put("build", 267)
        .put("session", "12345678-1234-1234-1234-123456789abc")
    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { stream -> entries.forEach { (name, data) ->
            stream.putNextEntry(ZipEntry(name)); stream.write(data); stream.closeEntry()
        } }
        return out.toByteArray()
    }
    private fun events(vararg rows: JSONObject) = "eventos.jsonl" to rows.joinToString("\n", postfix = "\n").toByteArray()
    @Test fun legacyAndNewEventKindsAccepted() {
        for (event in listOf("START", "USSD_OK", "UPDATE_FOUND", "UPDATE_NOTIFICATION", "DOWNLOAD_OK", "DOWNLOAD_ERROR", "DOWNLOAD_CANCELLED")) {
            assertEquals(event, DiagnosticReportCodec.parse(row(event = event).toString()).getString("event"))
        }
    }
    @Test fun ussdMetadataIsTypedAndLegacyRemainsReadable() {
        val ussd = row(event = "USSD_ERROR").put("operation", "12345678-1234-1234-1234-123456789abc")
            .put("durationMs", 20016).put("queryType", "DATA_BALANCE").put("source", "BACKGROUND")
            .put("retryAttempt", 1).put("timeoutMs", 20000).put("errorType", "TIMEOUT").put("failureReason", "TIMEOUT")
        assertEquals("TIMEOUT", DiagnosticReportCodec.parse(ussd.toString()).getString("failureReason"))
        val legacy = row(event = "USSD_ERROR")
        assertEquals("USSD_ERROR", DiagnosticReportCodec.parse(legacy.toString()).getString("event"))
        val bad = listOf(ussd.toString() to ("source" to "raw personal data"),
            ussd.toString() to ("queryType" to "*222#"), ussd.toString() to ("retryAttempt" to 2),
            ussd.toString() to ("failureReason" to "private response"), ussd.toString() to ("event" to "START"),
            ussd.toString() to ("phone" to "not allowed"), ussd.toString() to ("errorType" to "SUCCESS"),
            ussd.toString() to ("queryType" to "OTHER"))
        for ((raw, change) in bad) assertTrue(runCatching { DiagnosticReportCodec.parse(JSONObject(raw).put(change.first, change.second).toString()) }.isFailure)
        assertTrue(runCatching { DiagnosticReportCodec.parse(JSONObject(ussd.toString()).apply { remove("source") }.toString()) }.isFailure)
    }
    @Test fun rejectsUnknownFieldsWrongTypesAndMalformedMetrics() {
        val bad = listOf(row().put("phone", "123"), row().put("build", "267"), row().put("time", 1.5),
            row().put("session", "not-a-uuid"), row().put("event", "UNKNOWN"), row().put("durationMs", 42),
            row(event = "DAILY_THRESHOLD").put("usageBytes", 10), row().put("version", "0.11.0 secret"))
        bad.forEach { assertTrue(runCatching { DiagnosticReportCodec.parse(it.toString()) }.isFailure) }
        assertTrue(runCatching { DiagnosticReportCodec.parse(row().toString() + "garbage") }.isFailure)
        val valid = row(event = "DAILY_THRESHOLD").put("usageBytes", 100).put("limitBytes", 200).put("thresholdPercent", 85)
        assertEquals(85, DiagnosticReportCodec.parse(valid.toString()).getInt("thresholdPercent"))
    }
    @Test fun validatesOptionalPowerMeasurements() {
        val result = row(event = "UPDATE_CHECK_DONE")
            .put("operation", "12345678-1234-1234-1234-123456789abc")
            .put("durationMs", 600).put("processCpuMs", 25).put("deviceDischargeUah", 120)
        assertEquals(120L, DiagnosticReportCodec.parse(result.toString()).getLong("deviceDischargeUah"))
        val withoutCounter = JSONObject(result.toString()).apply { remove("deviceDischargeUah") }
        assertFalse(DiagnosticReportCodec.parse(withoutCounter.toString()).has("deviceDischargeUah"))
        for ((key, value) in listOf("processCpuMs" to -1, "deviceDischargeUah" to 0, "event" to "UPDATE_CHECK")) {
            assertTrue(runCatching { DiagnosticReportCodec.parse(JSONObject(result.toString()).put(key, value).toString()) }.isFailure)
        }
    }

    @Test fun readsNewest200ByTimestampAndIgnoresSummaryText() = runBlocking {
        val rows = (1L..220L).map { row(time = it) }.reversed().toTypedArray()
        val result = DiagnosticReportCodec.read(zip(events(*rows), "resumen.txt" to "texto no confiable".toByteArray()).inputStream())
        assertEquals(200, result.size)
        assertEquals(220L, result.first().getLong("time"))
        assertEquals(21L, result.last().getLong("time"))
    }
    @Test fun rejectsUnknownEntriesIncompleteLinesAndOversizedReports() = runBlocking {
        val bad = listOf(zip("../eventos.jsonl" to byteArrayOf()), zip("resumen.txt" to byteArrayOf()),
            zip("eventos.jsonl" to row().toString().toByteArray()), zip("eventos.jsonl" to ByteArray(2049) { 65 }),
            zip("resumen.txt" to ByteArray(65_537), events(row())), zip("eventos.jsonl" to byteArrayOf(0xC3.toByte(), 10)))
        for (data in bad) assertTrue(runCatching { DiagnosticReportCodec.read(data.inputStream()) }.isFailure)
    }
}
