package com.ams.megascu.ui.components

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URI
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

internal val amsRepos = listOf("NautaGo", "TasasCUP")

internal const val AMS_RELEASE_PREF_PREFIX = "r25_release_"
internal const val AMS_RELEASE_CHECKED_PREFIX = "r25_release_checked_"
internal const val AMS_AUTO_CACHE_TTL_MS = 5 * 60 * 1000L

internal sealed interface AmsReleaseStatus {
    data object Fresh : AmsReleaseStatus
    /** HTTP 404: el repositorio puede ser privado, inaccesible o no tener release pública todavía. */
    data object Unavailable : AmsReleaseStatus
    data object RateLimited : AmsReleaseStatus
    data object Error : AmsReleaseStatus
}

internal data class AmsHttpResult(
    val code: Int,
    val version: String? = null,
    val rateLimitRemaining: String? = null
)

internal data class AmsReleaseState(
    val versions: Map<String, String>,
    val unavailable: Set<String>,
    val loading: Boolean,
    val statuses: Map<String, AmsReleaseStatus> = emptyMap(),
    val refresh: () -> Unit
)

private val strictPublicSemVer = Regex("[0-9]+\\.[0-9]+\\.[0-9]+(?:\\+[0-9A-Za-z.-]+)?")

/**
 * Extracts a confirmed public SemVer core (X.Y.Z) from a GitHub releases/latest payload.
 * Rejects drafts, prereleases, missing flags, and prerelease suffixes such as -beta or -rc.
 */
internal fun amsPublicVersion(json: JSONObject): String? {
    if (json.optBoolean("draft", true) || json.optBoolean("prerelease", true)) return null
    val raw = json.optString("tag_name").trim()
    val stripped = raw.removePrefix("v").removePrefix("V")
    if (!strictPublicSemVer.matches(stripped)) return null
    return stripped.substringBefore('+')
}

internal fun amsParseReleaseBody(body: String): String? =
    runCatching { amsPublicVersion(JSONObject(body)) }.getOrNull()

internal fun amsClassifyHttpResponse(result: AmsHttpResult): Pair<String?, AmsReleaseStatus> = when {
    result.code == 200 && result.version != null -> result.version to AmsReleaseStatus.Fresh
    result.code == 404 -> null to AmsReleaseStatus.Unavailable
    result.code == 429 || (result.code == 403 && result.rateLimitRemaining == "0") ->
        null to AmsReleaseStatus.RateLimited
    else -> null to AmsReleaseStatus.Error
}

internal fun amsStatusLabel(version: String?, loading: Boolean, unavailable: Boolean): String = when {
    version != null -> "Disponible · v$version"
    loading -> "Comprobando…"
    unavailable -> "Sin versión confirmada"
    else -> "Sin versión confirmada"
}

internal fun amsLatestReleaseUrl(repo: String): String? {
    if (repo !in amsRepos) return null
    val url = "https://api.github.com/repos/mikel-ams/$repo/releases/latest"
    return url.takeIf {
        val uri = runCatching { URI(it) }.getOrNull() ?: return@takeIf false
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host?.lowercase(Locale.ROOT) == "api.github.com" &&
            uri.userInfo == null
    }
}

internal fun readCachedAmsVersions(prefs: SharedPreferences): Map<String, String> =
    amsRepos.mapNotNull { repo ->
        prefs.getString("$AMS_RELEASE_PREF_PREFIX$repo", null)
            ?.takeIf { strictPublicSemVer.matches(it) }
            ?.let { repo to it.substringBefore('+') }
    }.toMap()

internal fun applyAmsFetchOutcome(
    repo: String,
    prefs: SharedPreferences,
    versions: Map<String, String>,
    unavailable: Set<String>,
    statuses: Map<String, AmsReleaseStatus>,
    outcome: Pair<String?, AmsReleaseStatus>,
    nowMs: Long
): Triple<Map<String, String>, Set<String>, Map<String, AmsReleaseStatus>> {
    val (version, status) = outcome
    prefs.edit().putLong("$AMS_RELEASE_CHECKED_PREFIX$repo", nowMs).apply()
    val nextStatuses = statuses + (repo to status)
    return if (version != null) {
        prefs.edit().putString("$AMS_RELEASE_PREF_PREFIX$repo", version).apply()
        Triple(versions + (repo to version), unavailable - repo, nextStatuses)
    } else if (status == AmsReleaseStatus.Unavailable && repo !in versions) {
        Triple(versions, unavailable + repo, nextStatuses)
    } else {
        // Preserve the last valid cached version on 404 (if cached), rate limit, or error.
        Triple(versions, unavailable, nextStatuses)
    }
}

internal object AmsReleaseClient {
    private val fetchMutex = Mutex()

    suspend fun fetchLatest(repo: String): AmsHttpResult? = withContext(Dispatchers.IO) {
        val endpoint = amsLatestReleaseUrl(repo) ?: return@withContext null
        try {
            val connection = (URL(endpoint).openConnection() as HttpsURLConnection)
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "MegasCU")
                val code = connection.responseCode
                val remaining = connection.getHeaderField("X-RateLimit-Remaining")?.trim()
                val version = if (code == 200) {
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { amsParseReleaseBody(it.readText()) }
                } else {
                    null
                }
                AmsHttpResult(code = code, version = version, rateLimitRemaining = remaining)
            } finally {
                connection.disconnect()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    suspend fun refreshRepos(
        prefs: SharedPreferences,
        manual: Boolean,
        nowMs: () -> Long = System::currentTimeMillis,
        fetcher: suspend (String) -> AmsHttpResult? = ::fetchLatest,
        initialVersions: Map<String, String> = readCachedAmsVersions(prefs),
        initialUnavailable: Set<String> = emptySet(),
        initialStatuses: Map<String, AmsReleaseStatus> = emptyMap(),
        onUpdate: (Map<String, String>, Set<String>, Map<String, AmsReleaseStatus>) -> Unit
    ) {
        if (!fetchMutex.tryLock()) return
        try {
            var versions = initialVersions
            var unavailable = initialUnavailable
            var statuses = initialStatuses
            for (repo in amsRepos) {
                val now = nowMs()
                val lastChecked = prefs.getLong("$AMS_RELEASE_CHECKED_PREFIX$repo", 0L)
                if (!manual && lastChecked > 0L && now >= lastChecked && now - lastChecked < AMS_AUTO_CACHE_TTL_MS) {
                    continue
                }
                val response = fetcher(repo)
                val outcome = response?.let(::amsClassifyHttpResponse) ?: (null to AmsReleaseStatus.Error)
                val next = applyAmsFetchOutcome(repo, prefs, versions, unavailable, statuses, outcome, now)
                versions = next.first
                unavailable = next.second
                statuses = next.third
                onUpdate(versions, unavailable, statuses)
            }
        } finally {
            fetchMutex.unlock()
        }
    }
}

@Composable
internal fun rememberAmsReleases(prefs: SharedPreferences): AmsReleaseState {
    var versions by remember(prefs) { mutableStateOf(readCachedAmsVersions(prefs)) }
    var unavailable by remember(prefs) { mutableStateOf(emptySet<String>()) }
    var statuses by remember(prefs) { mutableStateOf(emptyMap<String, AmsReleaseStatus>()) }
    var loading by remember(prefs) { mutableStateOf(false) }
    var generation by remember(prefs) { mutableIntStateOf(0) }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith(AMS_RELEASE_PREF_PREFIX)) {
                versions = readCachedAmsVersions(prefs)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    LaunchedEffect(prefs, generation) {
        loading = true
        try {
            AmsReleaseClient.refreshRepos(
                prefs = prefs,
                manual = generation > 0,
                initialVersions = versions,
                initialUnavailable = unavailable,
                initialStatuses = statuses
            ) { nextVersions, nextUnavailable, nextStatuses ->
                versions = nextVersions
                unavailable = nextUnavailable
                statuses = nextStatuses
            }
        } finally {
            loading = false
        }
    }

    return AmsReleaseState(versions, unavailable, loading, statuses) {
        if (!loading) generation++
    }
}

internal val amsPackages = mapOf("NautaGo" to "com.ams.nautago", "TasasCUP" to "com.ams.elcambio")

internal data class AmsInstalled(val present: Boolean?, val version: String? = null)

internal fun amsInstalledLabel(installed: AmsInstalled?, published: String?, loading: Boolean, unavailable: Boolean): String {
    if (installed?.present == true) {
        val version = installed.version ?: return "Instalada · versión no confirmada"
        val installedCore = version.trimStart('v', 'V').substringBefore('+').substringBefore('-')
        val comparison = published?.let { com.ams.megascu.etecsa.compareEtecsaVersions(installedCore, it) }
        val prerelease = version.substringBefore('+').contains('-')
        return if (comparison != null && (comparison < 0 || comparison == 0 && prerelease))
            "Actualización disponible · v$published"
        else "Instalada · v${version.trimStart('v', 'V')}"
    }
    if (installed?.present == false) return amsStatusLabel(published, loading, unavailable)
    return if (loading) "Comprobando…" else "Instalación sin confirmar"
}

@Composable
internal fun rememberAmsInstalled(context: android.content.Context): Map<String, AmsInstalled> {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var generation by remember { mutableIntStateOf(0) }
    var installed by remember { mutableStateOf(emptyMap<String, AmsInstalled>()) }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) generation++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(context, generation) {
        installed = withContext(Dispatchers.IO) {
            amsPackages.mapValues { (_, packageName) ->
                try {
                    @Suppress("DEPRECATION")
                    val info = context.packageManager.getPackageInfo(packageName, 0)
                    AmsInstalled(true, info.versionName)
                } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                    AmsInstalled(false)
                } catch (_: SecurityException) {
                    AmsInstalled(null)
                }
            }
        }
    }
    return installed
}
