package com.ams.megascu.etecsa

import java.net.URI
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

internal data class EtecsaApp(
    val id: String, val title: String, val source: String, val packageName: String?,
    val seed: EtecsaRelease, val trustedSigners: Set<String> = emptySet()
)
internal data class EtecsaRelease(val version: String, val date: String, val size: String, val apk: String)
internal object EtecsaCatalog {
    val transfer = EtecsaApp("transfer", "Transfermóvil", "https://www.etecsa.cu/es/aplicaciones/transfermovil",
        "cu.etecsa.cubacel.tr.tm", EtecsaRelease("1.261111", "2026-11-25", "18.61 MB",
            "https://www.etecsa.cu/sites/default/files/aplicaciones/Transfermovil%20v1.261111.apk"))
    // I27: exact application-id supplied by the user; verify against official APK on device.
    // Never guess package identity or signing fingerprints. First-install native flow stays blocked until pins are independently verified.
    val services = EtecsaApp("services", "Servicios en Línea", "https://www.etecsa.cu/es/aplicaciones/apk-servicios-en-linea",
        "com.ServiciosEnLinea.beta", EtecsaRelease("2.26.1911", "2026-11-25", "18.75 MB",
            "https://www.etecsa.cu/sites/default/files/aplicaciones/v2.26.1911_0.apk"))
    val apps = listOf(transfer, services)
}

internal fun etecsaVersion(raw: String): List<Long>? {
    val v = raw.trim().removePrefix("v").removePrefix("V")
    if (!Regex("[0-9]{1,9}(\\.[0-9]{1,9}){1,5}").matches(v)) return null
    return v.split('.').map { it.toLong() }
}
internal fun compareEtecsaVersions(a: String, b: String): Int? {
    val x = etecsaVersion(a) ?: return null
    val y = etecsaVersion(b) ?: return null
    for (i in 0 until maxOf(x.size, y.size)) {
        val c = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
        if (c != 0) return c
    }
    return 0
}
internal fun trustedEtecsaUrl(value: String, apk: Boolean): Boolean = runCatching {
    val u = URI(value)
    val path = u.path ?: return false
    u.scheme.equals("https", true) && u.host?.lowercase(Locale.ROOT) in setOf("www.etecsa.cu", "etecsa.cu") &&
        u.userInfo == null && (u.port == -1 || u.port == 443) && u.fragment == null &&
        path.split('/').none { it == ".." || it == "." } && !path.contains('\\') &&
        if (apk) path.startsWith("/sites/default/files/aplicaciones/") && path.endsWith(".apk", true)
        else path.trimEnd('/') in EtecsaCatalog.apps.map { URI(it.source).path }
}.getOrDefault(false)

/** Redirects may canonicalize the official host, but must keep the same page or file. */
internal fun sameEtecsaResource(initial: String, candidate: String, apk: Boolean): Boolean {
    if (!trustedEtecsaUrl(candidate, apk)) return false
    val start = URI(initial).path
    val target = URI(candidate).path
    return if (apk) start == target else start.trimEnd('/') == target.trimEnd('/')
}

internal data class EtecsaLink(val start: Int, val label: String, val href: String)
/** Plain text/anchor adapter is separate so metadata parsing is testable on the JVM. */
internal fun parseEtecsaRelease(text: String, links: List<EtecsaLink>, app: EtecsaApp): EtecsaRelease? {
    val normalized = text.replace('\u00a0', ' ')
    val pattern = Regex("AUTOR\\s*:?\\s*ETECSA\\s*VERSI[ÓO]N\\s*:?\\s*(?:(?:Transferm[oó]vil|Versi[óo]n)\\s+)?[vV]?([0-9]+(?:\\.[0-9]+)+)\\s*ÚLTIMA\\s+ACTUALIZACI[ÓO]N\\s*:?\\s*([\\p{L}]+\\s+\\d{1,2},\\s*\\d{4})\\s*TAMAÑO\\s*:?\\s*([0-9]+(?:[.,][0-9]+)?\\s*(?:KB|MB|GB))", RegexOption.IGNORE_CASE)
    val match = pattern.findAll(normalized).toList().singleOrNull() ?: return null
    val version = match.groupValues[1].takeIf { etecsaVersion(it) != null } ?: return null
    val date = runCatching {
        LocalDate.parse(match.groupValues[2].lowercase(Locale.ROOT).replace(Regex("\\s+"), " "),
            DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.forLanguageTag("es")).withResolverStyle(ResolverStyle.STRICT)).toString()
    }.getOrNull() ?: return null
    val after = match.range.last + 1
    val description = Regex("Descripci[óo]n", RegexOption.IGNORE_CASE).find(normalized, after)?.range?.first ?: return null
    val candidates = links.filter { it.start >= after && it.start < minOf(description, after + 1200) && it.label.trim().equals("DESCARGAR", true) }
        .mapNotNull { runCatching { URI(app.source).resolve(it.href.replace(" ", "%20")).toASCIIString() }.getOrNull() }
        .distinct()
    val apk = candidates.singleOrNull()?.takeIf { trustedEtecsaUrl(it, true) } ?: return null
    return EtecsaRelease(version, date, match.groupValues[3].replace(',', '.').replace(Regex("\\s+"), " "), apk)
}
internal fun nextEtecsaDaily(now: ZonedDateTime, completedDay: String?): ZonedDateTime {
    val today = now.toLocalDate().atTime(19, 0).atZone(now.zone)
    return if (completedDay == now.toLocalDate().toString()) today.plusDays(1) else today
}
