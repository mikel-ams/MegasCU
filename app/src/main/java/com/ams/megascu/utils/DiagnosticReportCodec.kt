package com.ams.megascu.utils

import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.PriorityQueue
import java.util.zip.ZipInputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal object DiagnosticReportCodec {
    private fun JSONObject.integer(key: String): Long {
        val value = get(key)
        require(value is Int || value is Long) { "Campo numérico inválido: $key" }
        return (value as Number).toLong()
    }
    private fun JSONObject.string(key: String): String = (get(key) as? String)
        ?: throw IllegalArgumentException("Campo de texto inválido: $key")

    fun parse(line: String): JSONObject {
        require(line.toByteArray(Charsets.UTF_8).size <= DiagnosticPolicy.MAX_LINE)
        val tokener = JSONTokener(line)
        val obj = tokener.nextValue() as? JSONObject ?: error("Evento inválido")
        require(tokener.nextClean() == '\u0000')
        val keys = obj.keys().asSequence().toSet()
        require(DiagnosticPolicy.validFields(keys))
        val event = Diagnostics.Event.valueOf(obj.string("event"))
        require(DiagnosticPolicy.validTimestamp(obj.integer("time")))
        require(DiagnosticPolicy.validBuild(obj.integer("build")))
        require(DiagnosticPolicy.validVersion(obj.string("version")))
        require(DiagnosticPolicy.validId(obj.string("session")))
        if ("operation" in keys) require(DiagnosticPolicy.validId(obj.string("operation")))
        if ("durationMs" in keys) require("operation" in keys && obj.integer("durationMs") >= 0)
        val metrics = setOf("usageBytes", "limitBytes", "thresholdPercent")
        if (keys.any { it in metrics }) {
            require(event == Diagnostics.Event.DAILY_THRESHOLD && keys.containsAll(metrics))
            require(obj.integer("usageBytes") >= 0 && obj.integer("limitBytes") >= 0)
            require(obj.integer("thresholdPercent") in 1..100)
        }
        return obj
    }

    suspend fun read(input: InputStream): List<JSONObject> = ZipInputStream(input).use { zip ->
        val recent = PriorityQueue<JSONObject>(compareBy { it.getLong("time") })
        val names = mutableSetOf<String>()
        var remaining = DiagnosticPolicy.MAX_REPORT
        val buffer = ByteArray(4096)
        while (true) {
            currentCoroutineContext().ensureActive()
            val entry = zip.nextEntry ?: break
            require(!entry.isDirectory && entry.name in setOf("resumen.txt", "eventos.jsonl") && names.add(entry.name))
            val row = ByteArrayOutputStream()
            var summaryBytes = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = zip.read(buffer)
                if (count < 0) break
                remaining -= count
                require(remaining >= 0)
                if (entry.name == "resumen.txt") {
                    summaryBytes += count
                    require(summaryBytes <= 65_536L)
                    continue // Never display untrusted free-form metadata.
                }
                for (i in 0 until count) {
                    if (buffer[i] == 10.toByte()) {
                        val line = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(row.toByteArray())).toString()
                        val event = parse(line)
                        recent.add(event)
                        if (recent.size > DiagnosticPolicy.RECENT) recent.poll()
                        row.reset()
                    } else {
                        require(row.size() < DiagnosticPolicy.MAX_LINE)
                        row.write(buffer[i].toInt())
                    }
                }
            }
            require(row.size() == 0)
            zip.closeEntry()
        }
        require("eventos.jsonl" in names)
        recent.toList().sortedByDescending { it.getLong("time") }
    }
}
