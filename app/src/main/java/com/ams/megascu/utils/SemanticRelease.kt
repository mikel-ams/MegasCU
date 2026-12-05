package com.ams.megascu.utils

import java.net.URI

/** SemVer precedence excludes metadata. Numeric core overflow is rejected; prerelease
 * numbers are compared by length and lexically, without integer conversion. */
internal data class SemanticRelease(
    val major: Int, val minor: Int, val patch: Int,
    val pre: List<String> = emptyList(), val metadata: List<String> = emptyList()
) : Comparable<SemanticRelease> {
    val name: String get() = "$major.$minor.$patch" +
        (if (pre.isEmpty()) "" else "-" + pre.joinToString(".")) +
        (if (metadata.isEmpty()) "" else "+" + metadata.joinToString("."))
    override fun compareTo(other: SemanticRelease): Int {
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch }).let { if (it != 0) return it }
        if (pre.isEmpty() || other.pre.isEmpty()) return pre.isEmpty().compareTo(other.pre.isEmpty())
        for (i in 0 until minOf(pre.size, other.pre.size)) {
            val a = pre[i]; val b = other.pre[i]
            val an = a.all { it in '0'..'9' }; val bn = b.all { it in '0'..'9' }
            val cmp = when {
                an && bn -> a.length.compareTo(b.length).takeIf { it != 0 } ?: a.compareTo(b)
                an != bn -> if (an) -1 else 1
                else -> a.compareTo(b)
            }
            if (cmp != 0) return cmp
        }
        return pre.size.compareTo(other.pre.size)
    }
    companion object {
        private val pattern = Regex("""(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?""")
        fun parse(value: String): SemanticRelease? {
            val m = pattern.matchEntire(value) ?: return null
            val pre = m.groupValues[4].takeIf(String::isNotEmpty)?.split('.') ?: emptyList()
            if (pre.any { it.length > 1 && it[0] == '0' && it.all { c -> c in '0'..'9' } }) return null
            return SemanticRelease(m.groupValues[1].toIntOrNull() ?: return null,
                m.groupValues[2].toIntOrNull() ?: return null, m.groupValues[3].toIntOrNull() ?: return null,
                pre, m.groupValues[5].takeIf(String::isNotEmpty)?.split('.') ?: emptyList())
        }
    }
}

/** Historical underscores are intentionally not part of the strict parser. */
internal object MegasReleaseContract {
    private val legacy = Regex("""(v?[^_]+)_(?:\(([1-9][0-9]*)\)|([1-9][0-9]*))""")
    private val titleBuild = Regex("""(?:Build|Version\s*Code|VC)\s*[#:=-]?\s*([1-9][0-9]*)""", RegexOption.IGNORE_CASE)
    private val buildLabel = Regex("""\b(?:Build|Version\s*Code|VC)\b""", RegexOption.IGNORE_CASE)
    private val titleVersion = Regex("""(?:MegasCU\s+)?(v?[0-9][^\s]*)(?:\s+(?:[—–-]\s+)?(.+))?""", RegexOption.IGNORE_CASE)
    private val apk = Regex("""MegasCU_(.+?)(?:-Build_([0-9]+)|_\(([0-9]+)\)|_([0-9]+))\.apk""", RegexOption.IGNORE_CASE)
    data class Identity(val version: SemanticRelease, val build: Int?)
    data class Asset(val name: String, val url: String, val size: Long, val revision: String? = null)
    data class Selected(val identity: Identity, val apk: Asset, val checksum: Asset?)
    private fun code(raw: String): Int? = raw.takeIf { it.matches(Regex("[1-9][0-9]*")) }?.toIntOrNull()?.takeIf { it > 0 }
    fun version(raw: String): Identity? {
        val t = raw.trim()
        val old = legacy.matchEntire(t)
        val s = SemanticRelease.parse((old?.groupValues?.get(1) ?: t).removePrefix("v")) ?: return null
        val legacyCode = old?.let { code(it.groupValues[2].ifEmpty { it.groupValues[3] }) ?: return null }
        val numericMetadata = s.metadata.singleOrNull()?.takeIf { it.all { c -> c in '0'..'9' } }
        val metadataCode = numericMetadata?.let { code(it) ?: return null }
        if (legacyCode != null && metadataCode != null && legacyCode != metadataCode) return null
        return Identity(s, legacyCode ?: metadataCode)
    }
    fun fromTitle(raw: String): Identity? {
        version(raw)?.let { return it }
        val match = titleVersion.matchEntire(raw.trim()) ?: return null
        val identity = version(match.groupValues[1]) ?: return null
        val suffix = match.groupValues[2]
        if (suffix.isEmpty()) return identity
        val explicit = titleBuild.matchEntire(suffix)?.groupValues?.get(1)?.let(::code)
        if (explicit != null) {
            if (identity.build != null && identity.build != explicit) return null
            return Identity(identity.version, explicit)
        }
        // Historical descriptive titles (e.g. Primera Beta Pública) are not build declarations.
        if (identity.build != null && !buildLabel.containsMatchIn(suffix)) return identity
        return null
    }
    fun apkIdentity(nameOrUrl: String): Identity? {
        val name = if (nameOrUrl.contains("://")) runCatching { URI(nameOrUrl).path.substringAfterLast('/') }.getOrNull() ?: return null else nameOrUrl
        val m = apk.matchEntire(name) ?: return null
        val v = version(m.groupValues[1]) ?: return null
        val build = code(m.groupValues.drop(2).firstOrNull(String::isNotEmpty) ?: return null) ?: return null
        if (v.build != null && v.build != build) return null
        return Identity(v.version, build)
    }
    fun build(tag: String, title: String, name: String? = null): Int? {
        val v = version(tag) ?: return null
        val t = fromTitle(title)
        val titleOnlyBuild = titleBuild.matchEntire(title.trim())?.groupValues?.get(1)?.let(::code)
        if (title.isNotBlank() && t == null && titleOnlyBuild == null) return null
        if (t != null && t.version.compareTo(v.version) != 0) return null
        val a = name?.let { apkIdentity(it) ?: return null }
        if (a != null && a.version.compareTo(v.version) != 0) return null
        return listOfNotNull(v.build, t?.build, a?.build, titleOnlyBuild).distinct().singleOrNull()
    }
    fun select(tag: String, title: String, assets: List<Asset>): Selected? {
        val v = version(tag) ?: return null
        // Reject competing official-looking APKs rather than selecting by API order.
        val a = assets.filter { apkIdentity(it.name) != null }.singleOrNull() ?: return null
        val b = build(tag, title, a.name) ?: return null
        val checks = assets.filter { it.name == a.name + ".sha256" || it.name == a.name + ".sha256sum" }
        if (checks.size > 1) return null
        return Selected(Identity(v.version, b), a, checks.singleOrNull())
    }
    fun checksum(text: String, assetName: String): String? {
        val line = Regex("""([a-fA-F0-9]{64})(?:[ \t]+\*?(.+))?""")
        val matches = text.lineSequence().mapNotNull { line.matchEntire(it.trim()) }.filter {
            it.groupValues[2].isEmpty() || it.groupValues[2] == assetName
        }.map { it.groupValues[1].lowercase() }.distinct().toList()
        return matches.singleOrNull()
    }
    // Keep the old default for callers/tests which do not provide a stored channel.
    fun channelAllows(remote: SemanticRelease, installed: SemanticRelease): Boolean =
        UpdateChannel.forInstalled(installed).allows(remote)
    fun eligible(remote: Identity, installed: Identity, channel: UpdateChannel = UpdateChannel.forInstalled(installed.version)): Boolean =
        remote.build != null && installed.build != null && remote.build > installed.build &&
            remote.version >= installed.version && channel.allows(remote.version)
    fun apkMatches(actualName: String, actualCode: Long, expectedName: String, expectedCode: Int, currentName: String, currentCode: Int,
        channel: UpdateChannel = UpdateChannel.fromPreference(null, currentName)): Boolean {
        val a = version(actualName) ?: return false
        val e = version(expectedName) ?: return false
        val c = version(currentName) ?: return false
        return actualCode == expectedCode.toLong() && a.version.compareTo(e.version) == 0 &&
            (a.build == null || a.build == expectedCode) && (e.build == null || e.build == expectedCode) &&
            eligible(Identity(e.version, expectedCode), Identity(c.version, currentCode), channel)
    }
}
