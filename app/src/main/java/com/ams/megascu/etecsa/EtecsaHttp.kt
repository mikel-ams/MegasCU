package com.ams.megascu.etecsa

import android.text.Html
import android.text.style.URLSpan
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal data class EtecsaHttpPage(val release: EtecsaRelease?, val code: Int, val etag: String?, val modified: String?)
internal class EtecsaHttpError(val code: Int, message: String): IOException(message)
internal object EtecsaHttp {
    // Keep system TLS trust and hostname verification. No cleartext, wildcard domains or arbitrary redirect destinations.
    fun connection(url: String, apk: Boolean, etag: String? = null, modified: String? = null): HttpsURLConnection {
        require(trustedEtecsaUrl(url, apk)) { "URL fuera de la lista oficial" }
        var current = url
        repeat(6) { hop ->
            val c = URI(current).toURL().openConnection() as HttpsURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", if (apk) "application/vnd.android.package-archive, application/octet-stream" else "text/html")
            c.setRequestProperty("Accept-Encoding", "identity")
            if (!apk) {
                etag?.let { c.setRequestProperty("If-None-Match", it) }
                modified?.let { c.setRequestProperty("If-Modified-Since", it) }
            }
            try {
                val code = c.responseCode
                if (code !in listOf(301, 302, 303, 307, 308)) return c
                val location = c.getHeaderField("Location") ?: throw EtecsaHttpError(code, "Redirección sin destino")
                if (hop == 5) throw EtecsaHttpError(code, "Demasiadas redirecciones")
                val target = URI(current).resolve(location).toASCIIString()
                if (!sameEtecsaResource(url, target, apk)) {
                    throw EtecsaHttpError(code, "Redirección fuera del recurso solicitado")
                }
                current = target
            } catch (e: Exception) { c.disconnect(); throw e }
            c.disconnect()
        }
        error("Límite de redirecciones")
    }
    fun page(app: EtecsaApp, etag: String?, modified: String?): EtecsaHttpPage {
        val c = connection(app.source, false, etag, modified)
        try {
            val code = c.responseCode
            if (code == 304) return EtecsaHttpPage(null, code, etag, modified)
            if (code != 200) throw EtecsaHttpError(code, "HTTP $code")
            if (c.contentLengthLong > 1_048_576) throw EtecsaHttpError(code, "HTML excede 1 MiB")
            val out = ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (out.size() + n > 1_048_576) throw EtecsaHttpError(code, "HTML excede 1 MiB")
                    out.write(buffer, 0, n)
                }
            }
            val raw = out.toString("UTF-8").replace(Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>"), " ")
            val html = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY)
            val links = html.getSpans(0, html.length, URLSpan::class.java).map {
                val start = html.getSpanStart(it)
                EtecsaLink(start, html.subSequence(start, html.getSpanEnd(it)).toString(), it.url)
            }
            val release = parseEtecsaRelease(html.toString(), links, app) ?: throw EtecsaHttpError(code, "Metadatos HTML incompletos o ambiguos")
            return EtecsaHttpPage(release, code, c.getHeaderField("ETag"), c.getHeaderField("Last-Modified"))
        } finally { c.disconnect() }
    }
}
