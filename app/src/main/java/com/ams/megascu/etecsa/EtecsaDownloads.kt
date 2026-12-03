package com.ams.megascu.etecsa

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.android.apksig.ApkVerifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

internal object EtecsaDownloads {
    private const val MAX_BYTES = 100L * 1024 * 1024
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    fun hasTrustAnchor(context: Context, app: EtecsaApp): Boolean {
        val name = app.packageName ?: return false
        return try {
            EtecsaInstalledDetector.packageInfo(context, name).signingInfo?.apkContentsSigners?.isNotEmpty() == true
        } catch (_: PackageManager.NameNotFoundException) {
            app.trustedSigners.isNotEmpty()
        } catch (_: SecurityException) {
            false
        }
    }
    fun canDownload(context: Context, app: EtecsaApp, release: EtecsaRelease): Boolean {
        if (!EtecsaEngine.enabled() || !trustedEtecsaUrl(release.apk, true)) return false
        val cached = EtecsaEngine.cached(app)
        return cached.release == release && cached.success > 0L && cached.error == null &&
            System.currentTimeMillis() - cached.success in 0L..900_000L && hasTrustAnchor(context, app)
    }
    fun openOfficial(context: Context, app: EtecsaApp) {
        require(EtecsaEngine.enabled() && trustedEtecsaUrl(app.source, false))
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(app.source)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    @Suppress("DEPRECATION")
    private fun validate(context: Context, spec: EtecsaApp, release: EtecsaRelease, file: File) {
        require(file.isFile && file.length() in 1..MAX_BYTES) { "APK vacío o fuera del límite" }
        val name = requireNotNull(spec.packageName) { "Paquete pendiente de verificar" }
        // Verify the APK signing schemes independently; Android's installer performs final platform verification.
        val result = ApkVerifier.Builder(file).setMinCheckedPlatformVersion(Build.VERSION.SDK_INT)
            .setMaxCheckedPlatformVersion(Build.VERSION.SDK_INT).build().verify()
        require(result.isVerified && result.signerCertificates.isNotEmpty()) { "Firma criptográfica APK inválida" }
        val verified = result.signerCertificates.map { digest(it.encoded) }.toSet()
        val archive = requireNotNull(context.packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)) { "Manifiesto APK inválido" }
        require(archive.packageName == name) { "Paquete distinto del esperado" }
        require(compareEtecsaVersions(archive.versionName.orEmpty(), release.version) == 0) { "Versión APK distinta de la publicada" }
        val signing = requireNotNull(archive.signingInfo) { "Certificados ausentes" }
        val current = signing.apkContentsSigners.orEmpty().map { digest(it.toByteArray()) }.toSet()
        require(current.isNotEmpty() && current == verified) { "Certificados APK inconsistentes" }
        val installed = try { EtecsaInstalledDetector.packageInfo(context, name) } catch (_: PackageManager.NameNotFoundException) { null }
        if (installed == null) {
            require(spec.trustedSigners.isNotEmpty() && current == spec.trustedSigners) { "Certificado oficial de primera instalación pendiente" }
        } else {
            require(archive.longVersionCode >= installed.longVersionCode && (compareEtecsaVersions(release.version, installed.versionName.orEmpty()) ?: -1) >= 0) { "Downgrade bloqueado" }
            val installedSigning = requireNotNull(installed.signingInfo) { "Firma instalada desconocida" }
            val old = installedSigning.apkContentsSigners.orEmpty().map { digest(it.toByteArray()) }.toSet()
            val history = signing.signingCertificateHistory.orEmpty().map { digest(it.toByteArray()) }.toSet()
            val verifiedRotation = if (old.size == 1 && current.size == 1 && history.containsAll(old) && old != current) {
                val lineage = result.signingCertificateLineage
                val certificates = lineage?.certificatesInLineage.orEmpty()
                val previousIndex = certificates.indexOfFirst { digest(it.encoded) in old }
                val currentIndex = certificates.indexOfFirst { digest(it.encoded) in current }
                lineage != null && previousIndex >= 0 && currentIndex > previousIndex &&
                    lineage.getSignerCapabilities(certificates[previousIndex]).hasInstalledData()
            } else false
            require(old.isNotEmpty() && (old == current || verifiedRotation)) { "Firma incompatible con la aplicación instalada" }
            // Android still enforces platform-specific signing policy before installation.
        }
    }
    suspend fun download(context: Context, spec: EtecsaApp, release: EtecsaRelease, progress: (Long, Long) -> Unit): File {
        var completedFile: File? = null
        try {
            return withContext(Dispatchers.IO) {
                require(canDownload(context, spec, release)) { "Descarga nativa no autorizada" }
                val dir = File(context.cacheDir, "etecsa-apk").apply { mkdirs() }
                dir.listFiles()?.filter { it.isFile && System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
                val file = File(dir, "${spec.id}-${UUID.randomUUID()}.apk")
                var completed = false
                try {
                    val c = EtecsaHttp.connection(release.apk, true)
                    try {
                        require(c.responseCode == 200) { "HTTP ${c.responseCode}" }
                        val mime = c.contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
                        require(mime.isNullOrEmpty() || mime in setOf(
                            "application/vnd.android.package-archive", "application/octet-stream", "application/zip"
                        )) { "Tipo de respuesta incompatible con un APK" }
                        val total = c.contentLengthLong
                        require(total in -1..MAX_BYTES) { "APK excede límite de descarga" }
                        var bytes = 0L
                        var lastReported = 0L
                        c.inputStream.use { input -> file.outputStream().use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                ensureActive()
                                require(EtecsaEngine.enabled()) { "Función desactivada" }
                                val n = input.read(buffer)
                                if (n < 0) break
                                bytes += n
                                require(bytes <= MAX_BYTES) { "APK excede límite de descarga" }
                                output.write(buffer, 0, n)
                                if (bytes - lastReported >= 262_144L || bytes == total) { progress(bytes, total); lastReported = bytes }
                            }
                        } }
                        require(total < 0 || bytes == total) { "Descarga incompleta" }
                        progress(bytes, total)
                    } finally { c.disconnect() }
                    ensureActive()
                    require(EtecsaEngine.enabled())
                    validate(context, spec, release, file)
                    ensureActive()
                    completedFile = file
                    completed = true
                    file
                } finally { if (!completed) file.delete() }
            }
        } catch (cancelled: CancellationException) {
            completedFile?.delete()
            throw cancelled
        }
    }
    /** Called only after user confirmation. No unattended installation. */
    suspend fun install(context: Context, spec: EtecsaApp, release: EtecsaRelease, file: File) {
        require(EtecsaEngine.enabled() && context.packageManager.canRequestPackageInstalls()) { "Autoriza instalaciones desde MegasCU en Android" }
        require(file.canonicalFile.parentFile == File(context.cacheDir, "etecsa-apk").canonicalFile && file.isFile)
        withContext(Dispatchers.IO) { validate(context, spec, release, file) }
        require(EtecsaEngine.enabled() && context.packageManager.canRequestPackageInstalls())
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
