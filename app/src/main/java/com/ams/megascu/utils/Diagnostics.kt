package com.ams.megascu.utils

import android.content.Context
import com.ams.megascu.BuildConfig
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal object Diagnostics {
    enum class Event { START, USSD, USSD_OK, USSD_ERROR, DATA_REFRESH, DAILY_ALERT, DAILY_THRESHOLD, EXPIRATION_ALERT,
        UPDATE_CHECK, UPDATE_FOUND, UPDATE_ERROR, DOWNLOAD, INSTALLER, BACKGROUND, IN_APP_ALERT, CANCELLED }
    private const val day = 86_400_000L
    private const val limit = 20 * 1024 * 1024
    private val session = UUID.randomUUID().toString()
    private val lock = Mutex()
    private val events = Channel<JSONObject>(256)
    @Volatile private var context: Context? = null
    @Volatile var enabled = false
        private set
    @Volatile private var generation = 0L
    private fun directory(ctx: Context) = File(ctx.noBackupFilesDir, "diagnostics")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("diagnostics", Context.MODE_PRIVATE)

    fun start(ctx: Context) {
        context = ctx.applicationContext
        enabled = prefs(ctx).getBoolean("enabled", false)
        CoroutineScope(Dispatchers.IO).launch {
            for (event in events) lock.withLock {
                if (enabled && event.optLong("generation") == generation) runCatching {
                    val dir = directory(ctx).apply { mkdirs() }
                    val now = System.currentTimeMillis()
                    prune(dir, now)
                    event.remove("generation")
                    File(dir, "${now / day}.jsonl").appendText(event.toString() + "\n")
                    prune(dir, now)
                }
            }
        }
        record(Event.START)
    }

    data class Operation(val id: String, val start: Long, val generation: Long)
    fun begin(event: Event): Operation? {
        if (!enabled) return null
        return Operation(UUID.randomUUID().toString(), android.os.SystemClock.elapsedRealtime(), generation)
            .also { record(event, it) }
    }

    fun finish(operation: Operation?, event: Event) {
        if (operation != null) record(event, operation, android.os.SystemClock.elapsedRealtime() - operation.start)
    }

    fun record(event: Event, operation: Operation? = null, duration: Long? = null, usageBytes: Long? = null, limitBytes: Long? = null, threshold: Int? = null) {
        val current = generation
        if (!enabled || (operation != null && operation.generation != current)) return
        events.trySend(JSONObject().put("generation", current).put("time", System.currentTimeMillis())
            .put("event", event.name).put("session", session)
            .put("usageBytes", usageBytes).put("limitBytes", limitBytes).put("thresholdPercent", threshold)
            .put("operation", operation?.id).put("durationMs", duration)
            .put("version", BuildConfig.VERSION_NAME).put("build", BuildConfig.VERSION_CODE))
    }

    fun enable(value: Boolean) {
        generation++
        enabled = value
        context?.let { prefs(it).edit().putBoolean("enabled", value).apply() }
    }

    private fun prune(dir: File, now: Long): List<File> {
        val files = dir.listFiles().orEmpty().filter { it.nameWithoutExtension.toLongOrNull() != null }
            .sortedBy { it.nameWithoutExtension.toLong() }.toMutableList()
        var bytes = files.sumOf { it.length() }
        val cutoff = (now - 90 * day) / day
        while (files.isNotEmpty() && (files.first().nameWithoutExtension.toLong() < cutoff || bytes > limit)) {
            val file = files.removeAt(0)
            bytes -= file.length()
            file.delete()
        }
        return files
    }

    suspend fun clear(ctx: Context) = withContext(Dispatchers.IO) {
        lock.withLock { generation++; check(directory(ctx).deleteRecursively()) }
    }

    private fun lines(ctx: Context, days: Int, consume: (String) -> Unit) {
        val now = System.currentTimeMillis()
        for (file in prune(directory(ctx), now)) file.useLines { rows ->
            rows.forEach { line ->
                val time = runCatching { JSONObject(line).getLong("time") }.getOrNull()
                if (time != null && time in (now - days * day)..now) consume(line)
            }
        }
    }

    suspend fun summary(ctx: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            var count = 0
            lines(ctx, 90) { count++ }
            count to directory(ctx).listFiles().orEmpty().sumOf { it.length() }
        }
    }

    suspend fun export(ctx: Context, days: Int): File = withContext(Dispatchers.IO) {
        lock.withLock {
            val root = File(ctx.cacheDir, "diagnostic-share").apply { mkdirs() }
            root.listFiles().orEmpty().filter { System.currentTimeMillis() - it.lastModified() > day }.forEach { it.delete() }
            val file = File(root, "MegasCU_diagnostico_${System.currentTimeMillis()}.zip")
            try {
                ZipOutputStream(file.outputStream()).use { zip ->
                    zip.putNextEntry(ZipEntry("resumen.txt"))
                    zip.write(("MegasCU ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}\n" +
                        "Android ${android.os.Build.VERSION.SDK_INT}\nÚltimos $days días\n" +
                        "Este informe contiene los eventos disponibles en el dispositivo.\n").toByteArray())
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry("eventos.jsonl"))
                    lines(ctx, days) { zip.write((it + "\n").toByteArray()) }
                    zip.closeEntry()
                }
                file
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        }
    }

    suspend fun local(ctx: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            val recent = ArrayDeque<JSONObject>()
            lines(ctx, 90) {
                if (recent.size == 200) recent.removeFirst()
                recent.addLast(JSONObject(it))
            }
            recent.reversed()
        }
    }

    suspend fun read(input: InputStream) = withContext(Dispatchers.IO) {
        ZipInputStream(input).use { zip ->
            val recent = ArrayDeque<JSONObject>()
            val names = mutableSetOf<String>()
            var remaining = limit + 65536
            val buffer = ByteArray(4096)
            while (true) {
                val entry = zip.nextEntry ?: break
                require(entry.name in setOf("resumen.txt", "eventos.jsonl") && names.add(entry.name))
                val row = java.io.ByteArrayOutputStream()
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    remaining -= count
                    require(remaining >= 0)
                    if (entry.name == "eventos.jsonl") for (i in 0 until count) {
                        if (buffer[i] == 10.toByte()) {
                            val event = JSONObject(row.toString("UTF-8"))
                            Event.valueOf(event.getString("event"))
                            event.getLong("time")
                            if (recent.size == 200) recent.removeFirst()
                            recent.addLast(event)
                            row.reset()
                        } else {
                            require(row.size() < 2048)
                            row.write(buffer[i].toInt())
                        }
                    }
                }
                require(row.size() == 0)
            }
            require("eventos.jsonl" in names)
            recent.reversed()
        }
    }
}
