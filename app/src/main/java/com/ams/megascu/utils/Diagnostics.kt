package com.ams.megascu.utils

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Process
import androidx.core.content.FileProvider
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ams.megascu.BuildConfig
import com.ams.megascu.data.ussd.UssdQueryType
import com.ams.megascu.data.ussd.UssdSource
import com.ams.megascu.data.ussd.UssdReliability
import com.ams.megascu.data.ussd.UssdResult
import com.ams.megascu.data.ussd.UssdErrorType
import com.ams.megascu.data.ussd.UssdFailureReason
import com.ams.megascu.service.DiagnosticsMaintenanceWorker
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal object Diagnostics {
    enum class Event { START, USSD, USSD_OK, USSD_ERROR, DATA_REFRESH, DAILY_ALERT, DAILY_THRESHOLD, EXPIRATION_ALERT,
        UPDATE_CHECK, UPDATE_CHECK_DONE, UPDATE_CHECK_CANCELLED, UPDATE_FOUND, UPDATE_ERROR, DOWNLOAD, INSTALLER, BACKGROUND, IN_APP_ALERT, CANCELLED,
        UPDATE_NOTIFICATION, DOWNLOAD_OK, DOWNLOAD_ERROR, DOWNLOAD_CANCELLED }
    private val session = UUID.randomUUID().toString()
    private val lock = Mutex() // all disk reads/writes, retention, consent changes and clear
    private val stateGuard = Any() // short producer-side sections; never performs disk I/O
    private data class Queued(val generation: Long, val row: JSONObject)
    private val events = Channel<Queued>(256)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _enabled = MutableStateFlow(false)
    val recording = _enabled.asStateFlow()
    val enabled get() = _enabled.value
    private var generation = 0L
    private var dropped = 0L
    private val _revision = MutableStateFlow(0L)
    val revision = _revision.asStateFlow()
    @Volatile private var context: Context? = null
    private fun directory(ctx: Context) = File(ctx.noBackupFilesDir, "diagnostics")
    private fun shared(ctx: Context) = File(ctx.cacheDir, "diagnostic-share")
    private fun staged(ctx: Context) = File(ctx.cacheDir, "diagnostic-preview")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("diagnostics", Context.MODE_PRIVATE)
    private fun changed() = synchronized(stateGuard) { _revision.value++ }
    private fun lost(epoch: Long) = synchronized(stateGuard) {
        if (epoch == generation) { dropped++; changed() }
    }

    @Synchronized fun start(ctx: Context) {
        if (context != null) return
        val app = ctx.applicationContext
        // A missing preference uses the R19.2 local-only default; an explicit opt-out remains false.
        _enabled.value = prefs(app).getBoolean("enabled", true)
        context = app
        scope.launch {
            try { maintain(app) } catch (e: CancellationException) { throw e }
            catch (_: Exception) { android.util.Log.w("Diagnostics", "Maintenance failed") }
            for (event in events) lock.withLock {
                val accepted = synchronized(stateGuard) { enabled && event.generation == generation }
                if (accepted) {
                    try {
                        val now = System.currentTimeMillis()
                        val dir = directory(app).apply { mkdirs() }
                        prune(dir, now)
                        if (DiagnosticPolicy.keepDay(event.row.getLong("time") / DiagnosticPolicy.DAY, now)) {
                            File(dir, "${event.row.getLong("time") / DiagnosticPolicy.DAY}.jsonl")
                                .appendText(event.row.toString() + "\n", Charsets.UTF_8)
                            prune(dir, now)
                            changed()
                        } else lost(event.generation)
                    } catch (_: Exception) { lost(event.generation) }
                }
            }
        }
        // Also run with recording disabled. WorkManager is inexact and cannot run when force-stopped.
        runCatching {
            WorkManager.getInstance(app).enqueueUniquePeriodicWork(
                "DiagnosticsMaintenanceR19", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<DiagnosticsMaintenanceWorker>(12, TimeUnit.HOURS).build())
        }.onFailure { android.util.Log.w("Diagnostics", "Maintenance scheduling failed") }
        record(Event.START)
    }

    data class UssdMeta(val type: UssdQueryType, val source: UssdSource, val attempt: Int)
    data class PowerSample(val cpuMs: Long, val chargeUah: Long?)
    data class Operation(val id: String, val start: Long, val generation: Long, val ussd: UssdMeta? = null,
                         val power: PowerSample? = null)

    private fun samplePower(): PowerSample {
        val charge = runCatching {
            context?.getSystemService(BatteryManager::class.java)?.let { battery ->
                if (battery.isCharging) null
                else battery.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                    .takeIf { it > 0 }
            }
        }.getOrNull()
        return PowerSample(Process.getElapsedCpuTime(), charge)
    }

    fun beginUssd(type: UssdQueryType, source: UssdSource, attempt: Int): Operation? {
        require(attempt in 0..UssdReliability.MAX_RETRIES)
        return begin(Event.USSD, UssdMeta(type, source, attempt))
    }

    fun finishUssd(operation: Operation?, event: Event, error: UssdResult.Error?) {
        if (operation != null) record(event, operation, android.os.SystemClock.elapsedRealtime() - operation.start,
            errorType = if (event == Event.USSD_ERROR) error?.errorType ?: UssdErrorType.UNKNOWN else null,
            failureReason = if (event == Event.USSD_ERROR) error?.reason ?: UssdFailureReason.UNKNOWN else null,
            powerEnd = operation.power?.let { samplePower() })
    }

    fun begin(event: Event, ussd: UssdMeta? = null): Operation? {
        val epoch = synchronized(stateGuard) { if (enabled) generation else return null }
        val power = if (ussd != null || event == Event.UPDATE_CHECK) samplePower() else null
        return Operation(UUID.randomUUID().toString(), android.os.SystemClock.elapsedRealtime(), epoch, ussd, power)
            .also { record(event, it) }
    }

    fun finish(operation: Operation?, event: Event) {
        if (operation != null) record(event, operation, android.os.SystemClock.elapsedRealtime() - operation.start,
            powerEnd = operation.power?.let { samplePower() })
    }
    fun record(event: Event, operation: Operation? = null, duration: Long? = null, usageBytes: Long? = null,
               limitBytes: Long? = null, threshold: Int? = null,
               errorType: UssdErrorType? = null, failureReason: UssdFailureReason? = null,
               powerEnd: PowerSample? = null) {
        synchronized(stateGuard) {
            if (!enabled || (operation != null && operation.generation != generation)) return
            // Only allow explicitly typed, non-identifying fields. Never accept free text.
            try {
                val row = JSONObject().put("time", System.currentTimeMillis()).put("event", event.name).put("session", session)
                    .put("version", BuildConfig.VERSION_NAME).put("build", BuildConfig.VERSION_CODE)
                if (operation != null) row.put("operation", operation.id)
                if (operation != null && duration != null) row.put("durationMs", duration.coerceAtLeast(0))
                if (powerEnd != null && operation?.power != null) {
                    val start = operation.power
                    row.put("processCpuMs", (powerEnd.cpuMs - start.cpuMs).coerceAtLeast(0))
                    val before = start.chargeUah
                    val after = powerEnd.chargeUah
                    if (before != null && after != null && before > after) {
                        row.put("deviceDischargeUah", before - after)
                    }
                }
                operation?.ussd?.let { meta ->
                    row.put("queryType", meta.type.name).put("source", meta.source.name)
                        .put("retryAttempt", meta.attempt).put("timeoutMs", UssdReliability.TIMEOUT_MS)
                    if (event == Event.USSD_ERROR) row.put("errorType", (errorType ?: UssdErrorType.UNKNOWN).name)
                        .put("failureReason", (failureReason ?: UssdFailureReason.UNKNOWN).name)
                }
                if (event == Event.DAILY_THRESHOLD && usageBytes != null && limitBytes != null && threshold != null && threshold in 1..100) {
                    row.put("usageBytes", usageBytes.coerceAtLeast(0)).put("limitBytes", limitBytes.coerceAtLeast(0)).put("thresholdPercent", threshold)
                }
                if (events.trySend(Queued(generation, row)).isFailure) { dropped++; changed() }
                Unit
            } catch (_: Exception) { dropped++; changed() }
        }
    }
    suspend fun enable(value: Boolean) = withContext(Dispatchers.IO) {
        lock.withLock {
            val app = checkNotNull(context)
            if (value != enabled) {
                check(prefs(app).edit().putBoolean("enabled", value).commit())
                synchronized(stateGuard) { generation++; _enabled.value = value; changed() }
            }
        }
    }
    private fun prune(dir: File, now: Long): List<File> {
        val files = dir.listFiles().orEmpty().filter { it.isFile && it.extension == "jsonl" && it.nameWithoutExtension.toLongOrNull() != null }
            .sortedBy { it.nameWithoutExtension.toLong() }.toMutableList()
        val iterator = files.iterator()
        while (iterator.hasNext()) {
            val file = iterator.next()
            if (!DiagnosticPolicy.keepDay(file.nameWithoutExtension.toLong(), now)) {
                check(file.delete() || !file.exists()); iterator.remove()
            }
        }
        var bytes = files.sumOf { it.length() }
        while (files.isNotEmpty() && bytes > DiagnosticPolicy.LIMIT) {
            val file = files.removeAt(0)
            bytes -= file.length()
            check(file.delete() || !file.exists())
        }
        return files
    }
    private fun removeShare(ctx: Context, file: File) {
        runCatching {
            ctx.revokeUriPermission(FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        check(file.delete() || !file.exists())
    }
    private fun cleanupExports(ctx: Context, now: Long, all: Boolean = false) {
        for (file in shared(ctx).listFiles().orEmpty()) if (file.isFile && (all || now - file.lastModified() !in 0..DiagnosticPolicy.DAY)) removeShare(ctx, file)
        for (file in staged(ctx).listFiles().orEmpty()) if (file.isFile && (all || now - file.lastModified() !in 0..DiagnosticPolicy.DAY)) check(file.delete() || !file.exists())
    }
    suspend fun maintain(ctx: Context) = withContext(Dispatchers.IO) {
        lock.withLock { val now = System.currentTimeMillis(); prune(directory(ctx), now); cleanupExports(ctx, now); changed() }
    }
    suspend fun clear(ctx: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            synchronized(stateGuard) { generation++; dropped = 0; changed() }
            val deleted = directory(ctx).deleteRecursively()
            cleanupExports(ctx, System.currentTimeMillis(), all = true)
            check(deleted)
        }
    }
    private suspend fun lines(ctx: Context, days: Int, now: Long, consume: (JSONObject) -> Unit) {
        require(days in DiagnosticPolicy.periods)
        val job = currentCoroutineContext()
        for (file in prune(directory(ctx), now)) file.useLines { rows ->
            rows.forEach { line ->
                job.ensureActive()
                val row = runCatching { DiagnosticReportCodec.parse(line) }.getOrNull()
                if (row != null && DiagnosticPolicy.inPeriod(row.getLong("time"), now, days)) consume(row)
            }
        }
    }
    data class Summary(val count: Int, val bytes: Long, val droppedThisProcess: Long, val exports: Int)
    suspend fun summary(ctx: Context): Summary = withContext(Dispatchers.IO) {
        lock.withLock {
            var count = 0
            lines(ctx, 90, System.currentTimeMillis()) { count++ }
            Summary(count, directory(ctx).listFiles().orEmpty().sumOf { it.length() },
                synchronized(stateGuard) { dropped }, shared(ctx).listFiles().orEmpty().count { it.isFile } + staged(ctx).listFiles().orEmpty().count { it.isFile })
        }
    }
    data class Preview internal constructor(val file: File, val days: Int, val count: Int, val bytes: Long, val hasConsumption: Boolean)
    suspend fun prepare(ctx: Context, days: Int): Preview? {
        var created: File? = null
        try {
            return withContext(Dispatchers.IO) {
                lock.withLock {
                    val now = System.currentTimeMillis()
                    cleanupExports(ctx, now)
                    val root = staged(ctx).apply { mkdirs() }
                    val file = File(root, "MegasCU_diagnostico_${UUID.randomUUID()}.zip")
                    created = file
                    var count = 0
                    var metrics = false
                    ZipOutputStream(file.outputStream()).use { zip ->
                        zip.putNextEntry(ZipEntry("eventos.jsonl"))
                        lines(ctx, days, now) { row ->
                            zip.write((row.toString() + "\n").toByteArray(Charsets.UTF_8)); count++
                            metrics = metrics || row.has("usageBytes")
                        }
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry("resumen.txt"))
                        zip.write(("MegasCU ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}\n" +
                            "Android ${android.os.Build.VERSION.SDK_INT}\nÚltimos $days días · $count eventos\n" +
                            "Eventos no guardados en este proceso: ${synchronized(stateGuard) { dropped }}\n").toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                    if (count == 0) { check(file.delete() || !file.exists()); null }
                    else Preview(file, days, count, file.length(), metrics)
                }
            }
        } catch (e: Exception) {
            withContext(NonCancellable + Dispatchers.IO) { lock.withLock { created?.delete() } }
            throw e
        }
    }
    /** Move exactly the previewed bytes into the FileProvider directory only after consent. */
    suspend fun approve(ctx: Context, preview: Preview): File = withContext(Dispatchers.IO) {
        lock.withLock {
            require(preview.file.isFile && preview.file.canonicalFile.parentFile == staged(ctx).canonicalFile)
            require(preview.file.length() == preview.bytes && preview.count > 0)
            val dest = File(shared(ctx).apply { mkdirs() }, preview.file.name)
            require(!dest.exists() && preview.file.renameTo(dest))
            dest.setLastModified(System.currentTimeMillis()); changed(); dest
        }
    }
    fun discard(ctx: Context, preview: Preview) { scope.launch { lock.withLock {
        runCatching {
            if (preview.file.canonicalFile.parentFile == staged(ctx).canonicalFile) preview.file.delete()
        }.onFailure { android.util.Log.w("Diagnostics", "Preview cleanup failed") }
        changed()
    } } }
    suspend fun local(ctx: Context): List<JSONObject> = withContext(Dispatchers.IO) {
        lock.withLock {
            val recent = java.util.PriorityQueue<JSONObject>(compareBy { it.getLong("time") })
            lines(ctx, 90, System.currentTimeMillis()) { recent.add(it); if (recent.size > DiagnosticPolicy.RECENT) recent.poll() }
            recent.toList().sortedByDescending { it.getLong("time") }
        }
    }
    suspend fun read(input: InputStream): List<JSONObject> = withContext(Dispatchers.IO) { DiagnosticReportCodec.read(input) }
}
