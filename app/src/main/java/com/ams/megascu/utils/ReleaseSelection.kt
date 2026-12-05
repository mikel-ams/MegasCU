package com.ams.megascu.utils

import java.net.URI
import java.time.Instant

/** Pure selector shared by production and fixture tests. No Android, JSON or network dependencies. */
internal data class ReleaseInput(
    val tag: String, val title: String, val body: String, val htmlUrl: String,
    val publishedAt: String, val draft: Boolean?, val prerelease: Boolean?,
    val assets: List<MegasReleaseContract.Asset>
)
internal data class ReleaseIdentity(val name: String, val code: Int, val url: String, val assetRevision: String? = null)
internal data class ReleaseChoice(val release: ReleaseInput, val selected: MegasReleaseContract.Selected) {
    val identity: ReleaseIdentity get() = ReleaseIdentity(selected.identity.version.copy(metadata = emptyList()).name,
        requireNotNull(selected.identity.build), selected.apk.url, selected.apk.revision)
}
internal enum class ReleaseOutcome { UPDATE, CURRENT, EMPTY, INVALID, INCOMPATIBLE }
internal data class ReleaseSelection(val outcome: ReleaseOutcome, val chosen: ReleaseChoice?,
    val eligible: Set<ReleaseIdentity>, val invalid: Int, val history: List<ReleaseChoice> = emptyList())
internal object ReleaseSelector {
    private fun trustedAsset(repo: String, tag: String, asset: MegasReleaseContract.Asset): Boolean = runCatching {
        val u = URI(asset.url)
        u.scheme == "https" && u.host.equals("github.com", true) && u.userInfo == null &&
            (u.port == -1 || u.port == 443) && u.rawQuery == null && u.fragment == null &&
            u.path == "/$repo/releases/download/$tag/${asset.name}"
    }.getOrDefault(false)
    private fun trustedRelease(repo: String, r: ReleaseInput): Boolean = runCatching {
        val u = URI(r.htmlUrl)
        u.scheme == "https" && u.host.equals("github.com", true) && u.userInfo == null &&
            (u.port == -1 || u.port == 443) && u.rawQuery == null && u.fragment == null &&
            u.path == "/$repo/releases/tag/${r.tag}"
    }.getOrDefault(false)
    fun select(releases: List<ReleaseInput>, repo: String, installed: MegasReleaseContract.Identity,
        channel: UpdateChannel = UpdateChannel.forInstalled(installed.version)): ReleaseSelection {
        var invalid = 0
        var published = 0
        var invalidFuture = false
        fun couldBeNewer(r: ReleaseInput): Boolean {
            val v = MegasReleaseContract.version(r.tag) ?: return true
            if (!channel.allows(v.version)) return false
            val build = v.build ?: MegasReleaseContract.fromTitle(r.title)?.build
            return v.version > installed.version || (v.version.compareTo(installed.version) == 0 && (build ?: Int.MAX_VALUE) > (installed.build ?: 0))
        }
        val valid = releases.mapNotNull { r ->
            if (r.draft == true) return@mapNotNull null
            published++
            val s = MegasReleaseContract.select(r.tag, r.title, r.assets)
            if (r.draft != false || !runCatching { Instant.parse(r.publishedAt) }.isSuccess ||
                s == null || r.prerelease != s.identity.version.pre.isNotEmpty() ||
                s.apk.size !in 102400L..157286400L || !trustedAsset(repo, r.tag, s.apk) ||
                (s.checksum != null && !trustedAsset(repo, r.tag, s.checksum)) || !trustedRelease(repo, r)) {
                invalid++; invalidFuture = invalidFuture || couldBeNewer(r); return@mapNotNull null
            }
            ReleaseChoice(r, s)
        }
        // Ambiguity is checked before filtering channels, not after.
        val unique = valid.groupBy { it.identity.code }.filterValues { it.size == 1 }.values.flatten()
        invalid += valid.size - unique.size
        if (valid.groupBy { it.identity.code }.any { (_, group) -> group.size > 1 && group.any { couldBeNewer(it.release) } }) invalidFuture = true
        val eligible = unique.filter { MegasReleaseContract.eligible(it.selected.identity, installed, channel) }
        val order = compareBy<ReleaseChoice> { it.selected.identity.version }.thenBy { it.identity.code }
        val chosen = eligible.maxWithOrNull(order)
        val compatibleCurrent = unique.any { channel.allows(it.selected.identity.version) &&
            it.identity.code <= (installed.build ?: 0) && it.selected.identity.version <= installed.version }
        val outcome = when {
            chosen != null -> ReleaseOutcome.UPDATE
            published == 0 -> ReleaseOutcome.EMPTY
            invalidFuture -> ReleaseOutcome.INVALID
            compatibleCurrent -> ReleaseOutcome.CURRENT // Invalid older entries do not mask a valid current release.
            unique.isNotEmpty() -> ReleaseOutcome.INCOMPATIBLE
            else -> ReleaseOutcome.INVALID
        }
        // History is not an installation entitlement; keep stable entries even in a beta-heavy catalogue.
        val sorted = unique.sortedWith(order.reversed())
        val history = sorted.filter { it.selected.identity.version.pre.isEmpty() }.take(40) +
            sorted.filter { it.selected.identity.version.pre.isNotEmpty() }.take(40)
        return ReleaseSelection(outcome, chosen, eligible.map { it.identity }.toSet(), invalid, history.sortedWith(order.reversed()))
    }
}

/** Immutable snapshot of authorized downloads; a newer release alone does not revoke older sessions. */
internal class ReleaseAuthorization {
    @Volatile private var published: Set<ReleaseIdentity>? = null
    fun publish(eligible: Set<ReleaseIdentity>) { published = eligible.toSet() }
    fun allows(identity: ReleaseIdentity, cached: Boolean): Boolean = published?.contains(identity) ?: cached
}

/** Serialize the complete fetch/selection/publication transaction, including cancellation. */
internal class ReleaseCheckGate {
    private val mutex = kotlinx.coroutines.sync.Mutex()
    suspend fun <T> run(block: suspend () -> T): T {
        mutex.lock()
        try { return block() } finally { mutex.unlock() }
    }
}

internal suspend fun <T> collectReleasePages(pageSize: Int, maxPages: Int, fetch: suspend (Int) -> List<T>): List<T> {
    require(pageSize > 0 && maxPages > 0)
    val result = mutableListOf<T>()
    for (page in 1..maxPages) {
        if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false) throw kotlinx.coroutines.CancellationException()
        val batch = fetch(page)
        require(batch.size <= pageSize) { "Página de tamaño inesperado" }
        result += batch
        if (batch.size < pageSize) return result
    }
    error("Límite de páginas alcanzado; catálogo incompleto")
}

internal fun readBoundedUtf8(input: java.io.InputStream, maxBytes: Int): String {
    require(maxBytes > 0)
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        require(n <= maxBytes - output.size()) { "Respuesta demasiado grande" }
        output.write(buffer, 0, n)
    }
    return output.toString(Charsets.UTF_8.name())
}
