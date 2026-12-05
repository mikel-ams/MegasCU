package com.ams.megascu.utils

import android.content.Context
import com.ams.megascu.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale


data class UpdateCheckResult(
    val isSuccess: Boolean,
    val isUpdateAvailable: Boolean = false,
    val isPrerelease: Boolean = false,
    val hasReleasesFound: Boolean = true,
    val latestVersionName: String = "",
    val latestVersionCode: Int = 0,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val releaseTitle: String = "",
    val changelog: String = "",
    val apkDownloadUrl: String? = null,
    val releaseHtmlUrl: String = "",
    val publishedAt: String = "",
    val apkSizeMb: Float = 0f,
    val sha256Checksum: String? = null,
    val errorMessage: String? = null,
    val assetRevision: String? = null,
    val apkSizeBytes: Long = 0L,
    val waitingForStable: Boolean = false
)

object GitHubUpdateChecker {

    const val DEFAULT_REPO = "mikel-ams/MegasCU"
    private const val PREF_NAME = "megas_prefs"
    const val PREF_GITHUB_REPO = "pref_github_repo" // retained for backward compatibility; ignored in release builds
    const val PREF_AUTO_UPDATE_CHECK = "pref_auto_update_check"
    const val PREF_CHECK_UPDATES_ON_LAUNCH = "pref_check_updates_on_launch"
    const val PREF_LAST_UPDATE_CHECK_TIME = "pref_last_update_check_time"
    const val PREF_UPDATE_AVAILABLE = "pref_update_available"
    const val PREF_UPDATE_VERSION_NAME = "pref_update_version_name"
    const val PREF_UPDATE_VERSION_CODE = "pref_update_version_code"
    const val PREF_UPDATE_TITLE = "pref_update_title"
    const val PREF_UPDATE_CHANGELOG = "pref_update_changelog"
    const val PREF_UPDATE_APK_URL = "pref_update_apk_url"
    const val PREF_UPDATE_RELEASE_URL = "pref_update_release_url"
    const val PREF_UPDATE_SHA256 = "pref_update_sha256"
    const val PREF_UPDATE_DISMISSED_VERSION = "pref_update_dismissed_version"
    private const val PREF_UPDATE_ASSET_REVISION = "pref_update_asset_revision"
    const val PREF_UPDATE_CHANNEL = "pref_update_channel"
    const val PREF_UPDATE_HISTORY = "pref_update_history_v1"
    private const val PREF_UPDATE_APK_SIZE = "pref_update_apk_size_bytes"
    private const val PREF_UPDATE_PUBLISHED_AT = "pref_update_published_at"
    private const val PREF_WAITING_STABLE = "pref_update_waiting_stable"
    private const val PREF_LAST_OUTCOME = "pref_update_last_outcome"

    private const val MAX_RELEASES = 100
    private const val MAX_PAGES = 10
    private val checkGate = ReleaseCheckGate()
    private val authorization = ReleaseAuthorization()
    // Only accessed within checkGate. Revalidate every request; 304 reuses a bounded in-memory page.
    private val pageCache = object : LinkedHashMap<String, Pair<String, String>>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<String, String>>?): Boolean = size > 2
    }

    fun channel(context: Context): UpdateChannel {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (!BuildConfig.INTERNAL_BUILD) migrateUpdatePreferences(prefs)
        return storedChannel(prefs)
    }
    private fun storedChannel(prefs: android.content.SharedPreferences) =
        UpdateChannel.fromPreference(prefs.getString(PREF_UPDATE_CHANNEL, null), BuildConfig.VERSION_NAME)

    suspend fun changeChannel(context: Context, value: UpdateChannel) = withContext(Dispatchers.IO) {
        checkGate.run {
            if (BuildConfig.INTERNAL_BUILD) return@run
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            migrateUpdatePreferences(prefs)
            synchronized(this@GitHubUpdateChecker) {
                if (storedChannel(prefs) != value) {
                    authorization.publish(emptySet())
                    prefs.edit().putString(PREF_UPDATE_CHANNEL, value.storedValue)
                        .putBoolean(PREF_UPDATE_AVAILABLE, false)
                        .putBoolean(PREF_WAITING_STABLE, false)
                        .remove(PREF_LAST_OUTCOME)
                        .putLong(PREF_LAST_UPDATE_CHECK_TIME, 0L).apply()
                    runCatching { androidx.core.app.NotificationManagerCompat.from(context)
                        .cancel(com.ams.megascu.service.UpdateNotificationHelper.NOTIFICATION_ID) }
                }
            }
        }
    }

    fun lastStatus(context: Context): UpdateCheckResult? {
        if (BuildConfig.INTERNAL_BUILD) return null
        cachedResult(context)?.let { return it }
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val values = prefs.all
        val waiting = values[PREF_WAITING_STABLE] == true
        return when (values[PREF_LAST_OUTCOME]) {
            ReleaseOutcome.CURRENT.name -> UpdateCheckResult(isSuccess = true, waitingForStable = waiting)
            ReleaseOutcome.EMPTY.name -> UpdateCheckResult(isSuccess = true, hasReleasesFound = false, waitingForStable = waiting)
            ReleaseOutcome.INCOMPATIBLE.name -> if (waiting) UpdateCheckResult(isSuccess = true, waitingForStable = true)
                else UpdateCheckResult(isSuccess = false, errorMessage = "No hay versiones compatibles con el canal seleccionado.")
            ReleaseOutcome.INVALID.name -> UpdateCheckResult(isSuccess = false, errorMessage = "Publicaciones con metadatos inválidos.")
            else -> null
        }
    }

    private fun historyJson(history: List<ReleaseChoice>): String = JSONArray().apply {
        history.forEach { item -> put(JSONObject().apply {
            put("version", item.identity.name)
            put("build", item.identity.code)
            put("url", item.release.htmlUrl)
            put("date", item.release.publishedAt)
            put("title", item.release.title.take(200))
        }) }
    }.toString()

    fun releaseHistory(context: Context, channel: UpdateChannel): List<UpdateHistoryEntry> {
        if (BuildConfig.INTERNAL_BUILD) return emptyList()
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(PREF_UPDATE_HISTORY, "[]")
        return runCatching {
            val array = JSONArray(raw ?: "[]")
            (0 until minOf(array.length(), 80)).mapNotNull { index ->
                val row = array.getJSONObject(index)
                val name = row.getString("version")
                val version = MegasReleaseContract.version(name)?.version ?: return@mapNotNull null
                val url = row.getString("url")
                if (!channel.allows(version) || !url.startsWith("https://github.com/$DEFAULT_REPO/releases/tag/") ||
                    !ApkSecurityValidator.isValidReleaseUrl(url)) return@mapNotNull null
                UpdateHistoryEntry(name, row.getInt("build"), formatPublishedDate(row.optString("date")), row.optString("title"), url)
            }
        }.getOrDefault(emptyList())
    }
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 12_000

    suspend fun checkForUpdates(
        context: Context,
        repoOwnerAndName: String? = null
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        checkGate.run locked@{
            if (BuildConfig.INTERNAL_BUILD) {
                authorization.publish(emptySet())
                return@locked UpdateCheckResult(isSuccess = true, hasReleasesFound = false)
            }
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val targetRepo = when {
                BuildConfig.DEBUG && !repoOwnerAndName.isNullOrBlank() && ApkSecurityValidator.isValidRepoIdentifier(repoOwnerAndName) -> {
                    repoOwnerAndName.trim()
                }
                else -> DEFAULT_REPO
            }

            prefs.edit().remove(PREF_GITHUB_REPO).apply()

            val apiUrl = "https://api.github.com/repos/$targetRepo/releases?per_page=$MAX_RELEASES"
            if (!ApkSecurityValidator.isValidReleaseUrl(apiUrl)) {
                return@locked UpdateCheckResult(
                    isSuccess = false,
                    errorMessage = "La URL de la API de GitHub no cumple con los requisitos de seguridad HTTPS."
                )
            }

            val operation = Diagnostics.begin(Diagnostics.Event.UPDATE_CHECK)
            var outcome = Diagnostics.Event.UPDATE_ERROR
            try {
                migrateUpdatePreferences(prefs)
                val inputs = collectReleasePages(MAX_RELEASES, MAX_PAGES) { page ->
                    parseReleaseInputs(readText("$apiUrl&page=$page", "application/vnd.github+json"))
                }
                val installed = MegasReleaseContract.version(BuildConfig.VERSION_NAME) ?: error("Versión instalada inválida")
                val channel = storedChannel(prefs)
                val selection = ReleaseSelector.select(inputs, targetRepo,
                    MegasReleaseContract.Identity(installed.version, BuildConfig.VERSION_CODE), channel)
                if (selection.invalid > 0) android.util.Log.w("GitHubUpdateChecker", "Releases inválidas: ${selection.invalid}")
                val chosen = selection.chosen
                val history = historyJson(selection.history)
                if (chosen == null) {
                    if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false) throw kotlinx.coroutines.CancellationException()
                    val waiting = channel == UpdateChannel.STABLE && installed.version.pre.isNotEmpty() &&
                        selection.outcome != ReleaseOutcome.INVALID
                    authorization.publish(emptySet())
                    prefs.edit().putBoolean(PREF_UPDATE_AVAILABLE, false)
                        .putBoolean(PREF_WAITING_STABLE, waiting)
                        .putString(PREF_LAST_OUTCOME, selection.outcome.name)
                        .apply { if (targetRepo == DEFAULT_REPO && selection.outcome != ReleaseOutcome.INVALID) putString(PREF_UPDATE_HISTORY, history) }
                        .putLong(PREF_LAST_UPDATE_CHECK_TIME, System.currentTimeMillis()).apply()
                    val message = when (selection.outcome) {
                        ReleaseOutcome.INVALID -> "Releases con metadatos inválidos o builds ambiguos."
                        ReleaseOutcome.INCOMPATIBLE -> if (waiting) null else "No hay releases compatibles con el canal seleccionado."
                        else -> null
                    }
                    if (message == null) outcome = Diagnostics.Event.UPDATE_CHECK_DONE
                    return@locked UpdateCheckResult(isSuccess = message == null,
                        hasReleasesFound = selection.outcome != ReleaseOutcome.EMPTY, errorMessage = message, waitingForStable = waiting)
                }
                val apk = chosen.selected.apk
                val identity = chosen.identity
                val checksum = chosen.selected.checksum?.let { asset ->
                    try { MegasReleaseContract.checksum(readText(asset.url, "text/plain"), apk.name) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { null }
                }
                if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false) throw kotlinx.coroutines.CancellationException()
                authorization.publish(selection.eligible)
                val r = chosen.release
                prefs.edit().apply {
                    putLong(PREF_LAST_UPDATE_CHECK_TIME, System.currentTimeMillis())
                    putBoolean(PREF_UPDATE_AVAILABLE, true)
                    putBoolean(PREF_WAITING_STABLE, false)
                    putString(PREF_LAST_OUTCOME, selection.outcome.name)
                    if (targetRepo == DEFAULT_REPO) putString(PREF_UPDATE_HISTORY, history)
                    putLong(PREF_UPDATE_APK_SIZE, apk.size)
                    putString(PREF_UPDATE_PUBLISHED_AT, r.publishedAt)
                    putString(PREF_UPDATE_VERSION_NAME, identity.name)
                    putInt(PREF_UPDATE_VERSION_CODE, identity.code)
                    putString(PREF_UPDATE_TITLE, r.title.ifBlank { r.tag })
                    putString(PREF_UPDATE_CHANGELOG, r.body)
                    putString(PREF_UPDATE_APK_URL, identity.url)
                    putString(PREF_UPDATE_RELEASE_URL, r.htmlUrl)
                    putString(PREF_UPDATE_SHA256, checksum)
                    putString(PREF_UPDATE_ASSET_REVISION, identity.assetRevision)
                }.apply()
                outcome = Diagnostics.Event.UPDATE_FOUND
                UpdateCheckResult(isSuccess = true, isUpdateAvailable = true, isPrerelease = r.prerelease == true,
                    latestVersionName = identity.name, latestVersionCode = identity.code,
                    releaseTitle = r.title.ifBlank { r.tag }, changelog = r.body, apkDownloadUrl = identity.url,
                    releaseHtmlUrl = r.htmlUrl, publishedAt = formatPublishedDate(r.publishedAt),
                    apkSizeMb = apk.size / (1024f * 1024f), sha256Checksum = checksum, assetRevision = identity.assetRevision,
                    apkSizeBytes = apk.size)
            } catch (e: kotlinx.coroutines.CancellationException) {
                outcome = Diagnostics.Event.UPDATE_CHECK_CANCELLED
                throw e
            } catch (e: Exception) {
                android.util.Log.w("GitHubUpdateChecker", "No se pudo comprobar GitHub", e)
                UpdateCheckResult(
                    isSuccess = false,
                    errorMessage = "No se pudo conectar con GitHub. Verifica tu conexión a internet (${e.localizedMessage ?: "error de red"})."
                )
            } finally {
                Diagnostics.finish(operation, outcome)
            }
        }
    }

    private fun releaseInput(json: JSONObject): ReleaseInput {
        val assets = json.optJSONArray("assets")?.let { a -> (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { asset ->
                // API asset ID/digest identifies a replacement without comparing the local APK hash.
                val revision = listOfNotNull(asset.optLong("id", 0L).takeIf { it > 0L }?.toString(),
                    asset.optString("digest").takeIf { it.matches(Regex("sha256:[a-fA-F0-9]{64}")) })
                    .joinToString(":").ifEmpty { null }
                MegasReleaseContract.Asset(asset.optString("name"), asset.optString("browser_download_url"),
                    asset.optLong("size", 0L), revision)
            }
        } }.orEmpty()
        return ReleaseInput(json.optString("tag_name").trim(), json.optString("name").trim(),
            json.optString("body"), json.optString("html_url"), json.optString("published_at"),
            json.opt("draft") as? Boolean, json.opt("prerelease") as? Boolean, assets)
    }

    internal fun parseReleaseInputs(response: String): List<ReleaseInput> {
        val array = JSONArray(response)
        return (0 until array.length()).map { releaseInput(array.getJSONObject(it)) }
    }

    private fun readText(urlString: String, accept: String): String {
        val cacheable = accept == "application/vnd.github+json" && urlString.startsWith("https://api.github.com/")
        val cachedPage = if (cacheable) pageCache[urlString] else null
        var currentUrl = urlString
        repeat(4) { hop ->
            require(ApkSecurityValidator.isValidReleaseUrl(currentUrl)) { "URL no confiable" }
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "MegasCU-Android-App/${BuildConfig.VERSION_NAME}")
                if (hop == 0 && cachedPage != null) setRequestProperty("If-None-Match", cachedPage.first)
            }
            try {
                when (val responseCode = connection.responseCode) {
                    HttpURLConnection.HTTP_NOT_MODIFIED -> {
                        require(hop == 0 && cachedPage != null) { "304 sin página validada" }
                        return cachedPage.second
                    }
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307, 308 -> {
                        val location = connection.getHeaderField("Location")
                            ?: throw IllegalStateException("Redirección sin destino")
                        require(ApkSecurityValidator.isValidReleaseUrl(location)) {
                            "Redirección a un host no autorizado"
                        }
                        currentUrl = location
                        if (hop == 3) throw IllegalStateException("Demasiadas redirecciones")
                    }
                    in 200..299 -> {
                        val maxBytes = if (accept == "text/plain") 2 * 1024 * 1024 else 8 * 1024 * 1024
                        require(connection.contentLengthLong <= maxBytes) { "Respuesta demasiado grande" }
                        val body = connection.inputStream.use { readBoundedUtf8(it, maxBytes) }
                        if (cacheable) {
                            val etag = connection.getHeaderField("ETag")
                            if (hop == 0 && !etag.isNullOrBlank()) pageCache[urlString] = etag to body
                            else pageCache.remove(urlString)
                        }
                        return body
                    }
                    else -> throw IllegalStateException("HTTP $responseCode")
                }
            } finally {
                connection.disconnect()
            }
        }
        error("No se pudo resolver la URL")
    }

    /** Build codes are explicit; prerelease ordinals are never interpreted as Android builds. */
    fun extractBuildCode(tagName: String, releaseName: String, apkUrl: String? = null): Int =
        MegasReleaseContract.build(tagName, releaseName, apkUrl) ?: 0

    fun isVersionNewer(remoteTag: String, remoteReleaseName: String, remoteCode: Int,
        currentCode: Int, currentName: String, channel: UpdateChannel = UpdateChannel.fromPreference(null, currentName)): Boolean {
        val tag = MegasReleaseContract.fromTitle(remoteTag)
        val title = MegasReleaseContract.fromTitle(remoteReleaseName)
        if (tag != null && title != null && (tag.version.compareTo(title.version) != 0 ||
                (title.build != null && title.build != remoteCode))) return false
        val remote = tag ?: title ?: return false
        val current = MegasReleaseContract.version(currentName) ?: return false
        if (remote.build != null && remote.build != remoteCode) return false
        return MegasReleaseContract.eligible(MegasReleaseContract.Identity(remote.version, remoteCode),
            MegasReleaseContract.Identity(current.version, currentCode), channel)
    }

    private const val DISMISSED_BUILD = "pref_update_dismissed_build"
    private const val NOTIFIED_BUILD = "pref_update_notified_build"
    private const val VERIFIED_CACHE = "pref_update_contract_v2"
    private fun channelKey(key: String, channel: UpdateChannel) = "${key}_${channel.storedValue}"

    private fun migrateChannel(prefs: android.content.SharedPreferences) {
        if (prefs.contains(PREF_UPDATE_CHANNEL)) return
        val value = storedChannel(prefs)
        prefs.edit().putString(PREF_UPDATE_CHANNEL, value.storedValue)
            .putInt(channelKey(DISMISSED_BUILD, value), prefs.getInt(DISMISSED_BUILD, 0))
            .putInt(channelKey(NOTIFIED_BUILD, value), prefs.getInt(NOTIFIED_BUILD, 0)).apply()
    }

    /** Preserve unrelated preferences and legacy dismissal. Old candidate metadata must be checked again. */
    @Synchronized fun migrateUpdatePreferences(prefs: android.content.SharedPreferences) {
        if (BuildConfig.INTERNAL_BUILD) return
        if (prefs.getBoolean(VERIFIED_CACHE, false)) { migrateChannel(prefs); return }
        val name = prefs.getString(PREF_UPDATE_VERSION_NAME, "").orEmpty()
        val build = prefs.getInt(PREF_UPDATE_VERSION_CODE, 0)
        val dismissed = prefs.getString(PREF_UPDATE_DISMISSED_VERSION, "").orEmpty()
        val identity = MegasReleaseContract.fromTitle(name)
        val oldDismissed = MegasReleaseContract.fromTitle(dismissed)
        val oldBuild = oldDismissed?.build ?: oldDismissed?.let { MegasReleaseContract.build(it.version.name, dismissed) }
        prefs.edit().apply {
            if (oldBuild != null) putInt(DISMISSED_BUILD, maxOf(prefs.getInt(DISMISSED_BUILD, 0), oldBuild))
            else if (build > 0 && dismissed.isNotBlank() && (dismissed == name ||
                (identity != null && oldDismissed != null && identity.version.compareTo(oldDismissed.version) == 0))) {
                putInt(DISMISSED_BUILD, maxOf(prefs.getInt(DISMISSED_BUILD, 0), build))
            }
            // An old cache was selected without strict asset/channel checks. Keep metadata for diagnosis,
            // but do not authorize an installation from it before a successful new network check.
            putBoolean(PREF_UPDATE_AVAILABLE, false)
            putLong(PREF_LAST_UPDATE_CHECK_TIME, 0L)
            putBoolean(VERIFIED_CACHE, true)
        }.apply()
        migrateChannel(prefs)
    }

    fun isDismissed(prefs: android.content.SharedPreferences, result: UpdateCheckResult): Boolean {
        migrateUpdatePreferences(prefs)
        return result.latestVersionCode > 0 && prefs.getInt(channelKey(DISMISSED_BUILD, storedChannel(prefs)), 0) >= result.latestVersionCode
    }
    @Synchronized fun dismiss(prefs: android.content.SharedPreferences, result: UpdateCheckResult) {
        migrateUpdatePreferences(prefs)
        val key = channelKey(DISMISSED_BUILD, storedChannel(prefs))
        if (result.latestVersionCode > 0) prefs.edit().putInt(key, maxOf(prefs.getInt(key, 0), result.latestVersionCode))
            .putString(PREF_UPDATE_DISMISSED_VERSION, result.latestVersionName).apply()
    }
    /** Read a single SharedPreferences snapshot; no multi-get mixture of two checks. */
    fun cachedResult(context: Context): UpdateCheckResult? {
        if (BuildConfig.INTERNAL_BUILD) return null
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        migrateUpdatePreferences(prefs)
        val values = prefs.all
        if (values[PREF_UPDATE_AVAILABLE] != true) return null
        val code = values[PREF_UPDATE_VERSION_CODE] as? Int ?: return null
        val name = values[PREF_UPDATE_VERSION_NAME] as? String ?: return null
        val url = values[PREF_UPDATE_APK_URL] as? String ?: return null
        val channel = UpdateChannel.fromPreference(values[PREF_UPDATE_CHANNEL] as? String, BuildConfig.VERSION_NAME)
        if (!ApkSecurityValidator.isValidReleaseUrl(url) || !isVersionNewer(name, name, code,
                BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, channel)) return null
        val size = values[PREF_UPDATE_APK_SIZE] as? Long ?: 0L
        return UpdateCheckResult(isSuccess = true, isUpdateAvailable = true,
            isPrerelease = MegasReleaseContract.version(name)?.version?.pre?.isNotEmpty() == true,
            latestVersionName = name, latestVersionCode = code, apkDownloadUrl = url,
            releaseTitle = values[PREF_UPDATE_TITLE] as? String ?: "",
            changelog = values[PREF_UPDATE_CHANGELOG] as? String ?: "",
            releaseHtmlUrl = values[PREF_UPDATE_RELEASE_URL] as? String ?: "",
            publishedAt = formatPublishedDate(values[PREF_UPDATE_PUBLISHED_AT] as? String ?: ""),
            apkSizeMb = size / (1024f * 1024f), apkSizeBytes = size,
            sha256Checksum = values[PREF_UPDATE_SHA256] as? String,
            assetRevision = values[PREF_UPDATE_ASSET_REVISION] as? String)
    }
    internal fun isCachedCandidate(context: Context, name: String, code: Int, url: String? = null): Boolean {
        val cached = cachedResult(context) ?: return false
        return cached.latestVersionCode == code && cached.latestVersionName == name &&
            (url == null || cached.apkDownloadUrl == url)
    }
    fun isCurrentResult(context: Context, result: UpdateCheckResult): Boolean {
        val cached = cachedResult(context) ?: return false
        return result.isSuccess && result.isUpdateAvailable && result.apkDownloadUrl != null &&
            result.latestVersionName == cached.latestVersionName && result.latestVersionCode == cached.latestVersionCode &&
            result.apkDownloadUrl == cached.apkDownloadUrl && result.assetRevision == cached.assetRevision
    }
    internal fun isAuthorizedSession(context: Context, identity: ReleaseIdentity): Boolean {
        if (BuildConfig.INTERNAL_BUILD) return false
        val cached = cachedResult(context)
        val matches = cached != null && cached.latestVersionName == identity.name && cached.latestVersionCode == identity.code &&
            cached.apkDownloadUrl == identity.url && cached.assetRevision == identity.assetRevision
        return authorization.allows(identity, matches) &&
            isVersionNewer(identity.name, identity.name, identity.code, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, channel(context))
    }

    @Synchronized fun notifyOnce(context: Context, result: UpdateCheckResult) {
        if (BuildConfig.INTERNAL_BUILD) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        migrateUpdatePreferences(prefs)
        val key = channelKey(NOTIFIED_BUILD, storedChannel(prefs))
        if (!result.isSuccess || !result.isUpdateAvailable || isDismissed(prefs, result) ||
            prefs.getInt(key, 0) >= result.latestVersionCode ||
            !isCurrentResult(context, result)) return
        if (!androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        try {
            val posted = com.ams.megascu.service.UpdateNotificationHelper.sendUpdateNotification(context,
                result.latestVersionName, result.changelog, result.apkDownloadUrl)
            if (posted) prefs.edit().putInt(key, result.latestVersionCode).apply()
        } catch (e: SecurityException) { android.util.Log.w("GitHubUpdateChecker", "Avisos no autorizados", e) }
    }

    private fun formatPublishedDate(rawDate: String): String {
        if (rawDate.isBlank()) return ""
        return runCatching {
            val instant = Instant.parse(rawDate)
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(Locale.forLanguageTag("es-ES"))
                .withZone(ZoneId.systemDefault())
                .format(instant)
        }.getOrElse { rawDate.take(10) }
    }

    fun getFormattedLastCheck(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val timestamp = prefs.getLong(PREF_LAST_UPDATE_CHECK_TIME, 0L)
        if (timestamp == 0L) return "Nunca"
        val diff = System.currentTimeMillis() - timestamp
        return when {
            diff < 60_000L -> "Hace un momento"
            diff < 3_600_000L -> "Hace ${diff / 60_000L} min"
            else -> formatPublishedDate(Instant.ofEpochMilli(timestamp).toString())
        }
    }
}
