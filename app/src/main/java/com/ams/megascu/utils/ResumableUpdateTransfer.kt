package com.ams.megascu.utils

import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Properties
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Only a complete, signature-verified APK may leave the download manager. No APK hash comparison. */
internal object ResumableUpdateTransfer {
    internal fun strongEtag(value: String?): String? = value?.takeIf {
        it.length in 2..512 && it.startsWith('"') && it.endsWith('"') && !it.contains('\n') && !it.contains('\r')
    }

    internal fun validRange(value: String?, offset: Long, total: Long, contentLength: Long): Boolean {
        if (offset <= 0 || total <= offset) return false
        val m = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)").matchEntire(value.orEmpty()) ?: return false
        return m.groupValues[1].toLongOrNull() == offset && m.groupValues[2].toLongOrNull() == total - 1 &&
            m.groupValues[3].toLongOrNull() == total && (contentLength < 0 || contentLength == total - offset)
    }

    private fun metadata(part: File) = File(part.path + ".meta")
    fun discard(part: File) { part.delete(); metadata(part).delete() }

    private fun savedEtag(part: File, identity: ReleaseIdentity, size: Long): String? {
        if (identity.assetRevision.isNullOrBlank() || size <= 0 || part.length() !in 1 until size ||
            System.currentTimeMillis() - part.lastModified() !in 0L..86_400_000L) return null
        return runCatching {
            val p = Properties().apply { metadata(part).inputStream().use { load(it) } }
            if (p.getProperty("version") != identity.name || p.getProperty("build") != identity.code.toString() ||
                p.getProperty("url") != identity.url || p.getProperty("revision") != identity.assetRevision ||
                p.getProperty("size") != size.toString()) null else strongEtag(p.getProperty("etag"))
        }.getOrNull()
    }

    private fun remember(part: File, identity: ReleaseIdentity, size: Long, etag: String?) {
        metadata(part).delete()
        if (identity.assetRevision.isNullOrBlank() || size <= 0 || etag == null) return
        Properties().apply {
            setProperty("version", identity.name); setProperty("build", identity.code.toString())
            setProperty("url", identity.url); setProperty("revision", identity.assetRevision)
            setProperty("size", size.toString()); setProperty("etag", etag)
        }.let { p -> metadata(part).outputStream().use { p.store(it, null) } }
    }

    private fun connect(url: String, offset: Long, etag: String?, userAgent: String,
        trusted: (String) -> Boolean): HttpURLConnection {
        var current = url
        repeat(5) {
            if (!trusted(current)) throw SecurityException("Redirección de descarga no autorizada")
            val c = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000; readTimeout = 25_000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                setRequestProperty("Accept-Encoding", "identity")
                if (offset > 0 && etag != null) {
                    setRequestProperty("Range", "bytes=$offset-")
                    setRequestProperty("If-Range", etag)
                }
            }
            try {
                if (c.responseCode !in setOf(301, 302, 303, 307, 308)) return c
                current = c.getHeaderField("Location") ?: throw IOException("Redirección sin destino")
            } catch (e: Exception) { c.disconnect(); throw e }
            c.disconnect()
        }
        throw IOException("Demasiadas redirecciones")
    }

    suspend fun download(part: File, identity: ReleaseIdentity, expectedSize: Long, maxBytes: Long, userAgent: String,
        trusted: (String) -> Boolean, authorized: () -> Boolean, onProgress: (Long, Long, Float) -> Unit) {
        require(expectedSize in 0..maxBytes) { "Tamaño de descarga no válido" }
        try {
            var etag = savedEtag(part, identity, expectedSize)
            if (etag == null) discard(part)
            for (attempt in 0..1) {
                currentCoroutineContext().ensureActive()
                if (!authorized()) throw SecurityException("La release ya no está autorizada")
                val offset = if (etag != null) part.length() else 0L
                val c = connect(identity.url, offset, etag, userAgent, trusted)
                try {
                    val status = c.responseCode
                    val responseEtag = strongEtag(c.getHeaderField("ETag"))
                    val length = c.contentLengthLong
                    if (status == 206 || status == 416) {
                        if (status != 206 || offset == 0L || responseEtag != etag ||
                            !validRange(c.getHeaderField("Content-Range"), offset, expectedSize, length)) {
                            discard(part); etag = null
                            if (attempt == 0 && offset > 0) continue
                            throw SecurityException("Respuesta parcial no válida")
                        }
                    } else if (status != 200) throw IOException("Error de descarga (HTTP $status)")
                    if (!c.contentEncoding.isNullOrBlank() && !c.contentEncoding.equals("identity", true)) throw SecurityException("Codificación de descarga inesperada")
                    val append = status == 206
                    val start = if (append) offset else 0L
                    val total = if (expectedSize > 0) expectedSize else length
                    if (total > maxBytes || (!append && length >= 0 && expectedSize > 0 && length != expectedSize))
                        throw SecurityException("El tamaño no coincide con la release")
                    if (!append) {
                        discard(part)
                        remember(part, identity, expectedSize, responseEtag)
                    }
                    var downloaded = start
                    onProgress(downloaded, total, if (total > 0) downloaded.toFloat() / total else -1f)
                    BufferedInputStream(c.inputStream, 32 * 1024).use { input ->
                        FileOutputStream(part, append).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            var lastAuthorization = start
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                downloaded += count
                                if (downloaded > maxBytes || (total > 0 && downloaded > total)) throw SecurityException("La descarga excede el tamaño autorizado")
                                if (downloaded - lastAuthorization >= 1024 * 1024) {
                                    if (!authorized()) throw SecurityException("La release ya no está autorizada")
                                    lastAuthorization = downloaded
                                }
                                output.write(buffer, 0, count)
                                onProgress(downloaded, total, if (total > 0) downloaded.toFloat() / total else -1f)
                            }
                        }
                    }
                    if (total > 0 && downloaded != total) throw IOException("Descarga interrumpida. Pulsa Reintentar para continuar.")
                    currentCoroutineContext().ensureActive()
                    if (!authorized()) throw SecurityException("La release ya no está autorizada")
                    return
                } finally { c.disconnect() }
            }
            throw IOException("No se pudo recuperar la descarga")
        } catch (e: Exception) {
            if (e !is IOException || savedEtag(part, identity, expectedSize) == null) discard(part)
            throw e
        }
    }
}
