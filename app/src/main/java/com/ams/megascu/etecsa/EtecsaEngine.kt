package com.ams.megascu.etecsa

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ams.megascu.MainActivity
import com.ams.megascu.MegasApplication
import com.ams.megascu.ui.components.R17EtecsaPreference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject

internal data class EtecsaCache(
    val release: EtecsaRelease, val success: Long = 0, val attempt: Long = 0,
    val code: Int = 0, val elapsed: Long = 0, val error: String? = null,
    val etag: String? = null, val modified: String? = null
)
internal data class EtecsaInstalled(val known: Boolean, val version: String?, val code: Long? = null, val present: Boolean = false)
internal data class EtecsaRow(val app: EtecsaApp, val cache: EtecsaCache, val installed: EtecsaInstalled, val alerts: Boolean) {
    val comparison: Int? get() = installed.version?.let { compareEtecsaVersions(it, cache.release.version) }
    val verified: Boolean get() = cache.success > 0 && cache.error == null
    val status: String get() = when {
        !installed.known -> "Instalación no verificable"
        !installed.present -> "No instalada"
        !verified -> "Última versión sin verificar"
        comparison == null -> "Versión no comparable"
        comparison!! < 0 -> "Actualización disponible"
        comparison == 0 -> "Actualizada"
        else -> "Instalada más reciente"
    }
}
internal object EtecsaInstalledDetector {
    @Suppress("DEPRECATION")
    fun packageInfo(context: Context, name: String): PackageInfo = context.packageManager.getPackageInfo(name, PackageManager.GET_SIGNING_CERTIFICATES)
    fun read(context: Context, app: EtecsaApp): EtecsaInstalled {
        val name = app.packageName ?: return EtecsaInstalled(false, null)
        return try {
            val p = packageInfo(context, name)
            EtecsaInstalled(true, p.versionName, p.longVersionCode, true)
        } catch (_: PackageManager.NameNotFoundException) { EtecsaInstalled(true, null) }
        catch (_: SecurityException) { EtecsaInstalled(false, null) }
    }
}
internal class EtecsaCacheStore(private val prefs: SharedPreferences) {
    fun read(app: EtecsaApp): EtecsaCache = runCatching {
        val j = JSONObject(prefs.getString("cache_${app.id}", null) ?: return EtecsaCache(app.seed))
        val release = EtecsaRelease(j.getString("version"), j.getString("date"), j.getString("size"), j.getString("apk"))
        require(etecsaVersion(release.version) != null && trustedEtecsaUrl(release.apk, true))
        fun optional(key: String) = if (j.isNull(key)) null else j.optString(key).takeIf { it.isNotBlank() }
        EtecsaCache(release, j.optLong("success"), j.optLong("attempt"), j.optInt("code"), j.optLong("elapsed"), optional("error"), optional("etag"), optional("modified"))
    }.getOrElse { EtecsaCache(app.seed) }
    fun write(app: EtecsaApp, value: EtecsaCache) {
        val r = value.release
        prefs.edit().putString("cache_${app.id}", JSONObject().apply {
            put("version", r.version); put("date", r.date); put("size", r.size); put("apk", r.apk)
            put("success", value.success); put("attempt", value.attempt); put("code", value.code); put("elapsed", value.elapsed)
            put("error", value.error ?: JSONObject.NULL); put("etag", value.etag ?: JSONObject.NULL); put("modified", value.modified ?: JSONObject.NULL)
        }.toString()).apply()
    }
    fun clear() { prefs.edit().apply { EtecsaCatalog.apps.forEach { remove("cache_${it.id}") } }.apply() }
}
internal object EtecsaEngine {
    private lateinit var app: MegasApplication
    private lateinit var settings: SharedPreferences
    internal lateinit var storage: SharedPreferences; private set
    private lateinit var cache: EtecsaCacheStore
    private val mutex = Mutex()
    @Volatile private var launchJob: Job? = null
    private val _rows = MutableStateFlow<List<EtecsaRow>>(emptyList())
    val rows = _rows.asStateFlow()
    private val _authorized = MutableStateFlow(false)
    val authorized = _authorized.asStateFlow()
    private val _checking = MutableStateFlow(false)
    val checking = _checking.asStateFlow()
    private val _manualChecking = MutableStateFlow(false)
    val manualChecking = _manualChecking.asStateFlow()
    @Volatile private var initialized = false
    private var lastEnabled = false
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == R17EtecsaPreference || key == "developer_mode_enabled") {
            val enabled = enabled()
            if (enabled != lastEnabled) {
                lastEnabled = enabled
                if (enabled) { EtecsaScheduler.ensure(app); requestRefresh() }
                else { launchJob?.cancel(); EtecsaScheduler.cancel(app); EtecsaCatalog.apps.forEach { EtecsaNotices.cancel(app, it) } }
            }
        }
    }
    @Synchronized fun initialize(application: MegasApplication) {
        if (initialized) return
        app = application
        settings = app.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE)
        storage = app.getSharedPreferences("etecsa_updates_r17", Context.MODE_PRIVATE)
        cache = EtecsaCacheStore(storage)
        initialized = true
        lastEnabled = enabled()
        settings.registerOnSharedPreferenceChangeListener(prefListener)
        // Only schedule here: opening a worker process must not trigger an extra launch check.
        if (lastEnabled) EtecsaScheduler.ensure(app) else EtecsaScheduler.cancel(app)
        val timeFilter = IntentFilter().apply { addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED) }
        ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { if (enabled()) EtecsaScheduler.ensure(app, replace = true) }
        }, timeFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val packages = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addAction(Intent.ACTION_PACKAGE_REPLACED); addDataScheme("package")
        }
        ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (enabled() && EtecsaCatalog.apps.any { it.packageName != null && it.packageName == intent.data?.schemeSpecificPart }) refreshLocal()
            }
        }, packages, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    fun enabled() = initialized && settings.getBoolean("developer_mode_enabled", false) && settings.getBoolean(R17EtecsaPreference, false)
    fun onForeground() { if (enabled()) { EtecsaScheduler.ensure(app); requestRefresh() } }
    fun refreshLocal() {
        if (!enabled()) return
        _authorized.value = EtecsaNotices.allowed(app)
        app.appScope.launch(Dispatchers.IO) {
            mutex.lock()
            try { publish() } finally { mutex.unlock() }
        }
    }
    fun onPermissionGranted() {
        if (!enabled()) return
        app.appScope.launch(Dispatchers.IO) {
            mutex.lock()
            try {
                if (enabled()) {
                    publish()
                    rows.value.filter { it.verified && System.currentTimeMillis() - it.cache.success in 0..900_000L }
                        .forEach { EtecsaNotices.post(app, storage, it) }
                }
            } finally { mutex.unlock() }
        }
    }
    @Synchronized fun requestRefresh(manual: Boolean = false) {
        if (!enabled() || launchJob?.isActive == true) return
        launchJob = app.appScope.launch { refresh(manual = manual) }
    }
    fun alerts(appId: String) = storage.getBoolean("alert_$appId", true)
    fun setAlerts(appId: String, value: Boolean) {
        storage.edit().putBoolean("alert_$appId", value).apply()
        _rows.update { rows -> rows.map { if (it.app.id == appId) it.copy(alerts = value) else it } }
        if (!value) EtecsaCatalog.apps.find { it.id == appId }?.let { EtecsaNotices.cancel(app, it) }
        refreshLocal()
        if (value) requestRefresh()
    }
    fun clearCache() { if (enabled()) app.appScope.launch(Dispatchers.IO) { mutex.lock(); try { cache.clear(); publish() } finally { mutex.unlock() } } }
    fun cached(app: EtecsaApp) = cache.read(app)
    private fun publish() {
        if (!enabled()) return
        val rows = EtecsaCatalog.apps.map { spec -> EtecsaRow(spec, cache.read(spec), EtecsaInstalledDetector.read(app, spec), alerts(spec.id)) }
        _authorized.value = EtecsaNotices.allowed(app)
        _rows.value = rows
        rows.forEach { row ->
            if (!row.alerts || (row.installed.known && !row.installed.present) || (row.comparison ?: -1) >= 0) EtecsaNotices.cancel(app, row.app)
        }
    }
    // false = busy or failed; daily worker may retry. No time-based cooldown at launch.
    suspend fun refresh(manual: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (!enabled() || !mutex.tryLock()) return@withContext false
        _checking.value = true
        try {
            _manualChecking.value = manual
            publish()
            var success = true
            for (spec in EtecsaCatalog.apps) {
                ensureActive()
                if (!enabled()) return@withContext false
                val previous = cache.read(spec)
                val attempt = System.currentTimeMillis()
                val start = android.os.SystemClock.elapsedRealtime()
                val value = try {
                    val page = EtecsaHttp.page(spec, previous.etag.takeIf { previous.success > 0 }, previous.modified.takeIf { previous.success > 0 })
                    val release = page.release ?: previous.release.takeIf { page.code == 304 && previous.success > 0 }
                        ?: throw EtecsaHttpError(page.code, "304 sin caché validada")
                    EtecsaCache(release, System.currentTimeMillis(), attempt, page.code, android.os.SystemClock.elapsedRealtime() - start, null, page.etag, page.modified)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    success = false
                    previous.copy(attempt = attempt, code = (e as? EtecsaHttpError)?.code ?: 0, elapsed = android.os.SystemClock.elapsedRealtime() - start,
                        error = if (e is EtecsaHttpError) e.message else e.javaClass.simpleName)
                }
                ensureActive()
                if (!enabled()) return@withContext false
                cache.write(spec, value)
                val row = EtecsaRow(spec, value, EtecsaInstalledDetector.read(app, spec), alerts(spec.id))
                if (row.verified && row.alerts && row.comparison == -1) EtecsaNotices.post(app, storage, row)
                publish()
            }
            success
        } finally {
            _manualChecking.value = false
            _checking.value = false
            mutex.unlock()
        }
    }
}
internal object EtecsaNotices {
    private const val CHANNEL = "etecsa_app_updates"
    fun cancel(context: Context, spec: EtecsaApp) { NotificationManagerCompat.from(context).cancel("etecsa_${spec.id}", 1701) }
    fun allowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        return NotificationManagerCompat.from(context).areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }
    suspend fun post(context: Context, prefs: SharedPreferences, row: EtecsaRow) =
        withContext(Dispatchers.Main.immediate) { postOnMain(context, prefs, row) }

    // Preference changes and their notification cancellations are delivered on the main thread.
    private fun postOnMain(context: Context, prefs: SharedPreferences, row: EtecsaRow) {
        if (!EtecsaEngine.enabled() || !EtecsaEngine.alerts(row.app.id) || !row.alerts || !row.verified || row.comparison != -1) return
        val version = row.cache.release.version
        val installed = EtecsaInstalledDetector.read(context, row.app)
        if (!installed.known || !installed.present || installed.version?.let { compareEtecsaVersions(it, version) } != -1) return
        val key = "notified_${row.app.id}"
        val previous = prefs.getString(key, null)
        if (previous != null && (compareEtecsaVersions(previous, version) ?: -1) >= 0) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Actualizaciones de aplicaciones ETECSA", NotificationManager.IMPORTANCE_DEFAULT))
        if (!allowed(context)) return
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("action", "etecsa_update:${row.app.id}")
        val pending = PendingIntent.getActivity(context, row.app.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val msg = "Instalada: ${installed.version} · Disponible: v$version · ${row.cache.release.size}"
        try {
            manager.notify("etecsa_${row.app.id}", 1701, NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("Nueva versión de ${row.app.title}")
                .setContentText(msg).setStyle(NotificationCompat.BigTextStyle().bigText(msg)).setContentIntent(pending).setAutoCancel(true).build())
            prefs.edit().putString(key, version).apply()
        } catch (_: SecurityException) { /* Do not mark as notified if authorization was revoked. */ }
    }
}
