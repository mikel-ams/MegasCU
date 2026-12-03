package com.ams.megascu.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object ApkDownloadManager {

    private const val TAG = "ApkDownloadManager"

    /**
     * Cleans up any cached APK updates from previous downloads to free storage and avoid stale artifacts.
     */
    fun clearDownloadedUpdates(context: Context) {
        try {
            val downloadDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir, "updates")
            sessions.entries.removeAll { (_, session) -> System.currentTimeMillis() - session.startedAt > 86_400_000L }
            if (downloadDir.exists() && downloadDir.isDirectory) {
                downloadDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".apk", ignoreCase = true) &&
                        file.canonicalPath !in activePaths && !sessions.containsKey(file.canonicalPath)) {
                        file.delete()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error cleaning up update files: ${e.message}")
        }
    }

    /**
     * Downloads an APK file from [downloadUrl] reporting byte-level progress and strictly validates
     * URL authenticity, payload bounds, cryptographic signatures and version. SHA-256 is calculated, not compared.
     * Follows HTTP redirects (e.g. GitHub Releases -> AWS S3 assets) up to 5 hops only if secure.
     */
    private data class DownloadSession(val identity: ReleaseIdentity, val checksum: String?, val startedAt: Long = System.currentTimeMillis())
    private val sessions = java.util.concurrent.ConcurrentHashMap<String, DownloadSession>()
    private val activePaths = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        versionName: String,
        @Suppress("UNUSED_PARAMETER") estimatedSizeBytes: Long = 0L,
        expectedSha256: String? = null,
        expectedVersionCode: Int,
        expectedAssetRevision: String? = null,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, progress: Float) -> Unit
    ): Result<File> {
        val operation = Diagnostics.begin(Diagnostics.Event.DOWNLOAD)
        var outcome = Diagnostics.Event.DOWNLOAD_ERROR
        try {
            return downloadApkInternal(context, downloadUrl, versionName, expectedSha256,
                expectedVersionCode, expectedAssetRevision, onProgress).also {
                if (it.isSuccess) outcome = Diagnostics.Event.DOWNLOAD_OK
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            outcome = Diagnostics.Event.DOWNLOAD_CANCELLED
            throw e
        } finally {
            Diagnostics.finish(operation, outcome)
        }
    }

    private suspend fun downloadApkInternal(
        context: Context,
        downloadUrl: String,
        versionName: String,
        expectedSha256: String?,
        expectedVersionCode: Int,
        expectedAssetRevision: String?,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, progress: Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        var destinationFile: File? = null

        val cached = GitHubUpdateChecker.cachedResult(context)
        if (cached == null || cached.latestVersionName != versionName || cached.latestVersionCode != expectedVersionCode ||
            cached.apkDownloadUrl != downloadUrl || cached.sha256Checksum != expectedSha256 ||
            cached.assetRevision != expectedAssetRevision) {
            return@withContext Result.failure(SecurityException("La actualización ya no coincide con la release comprobada. Verifica de nuevo."))
        }
        val identity = ReleaseIdentity(versionName, expectedVersionCode, downloadUrl, cached.assetRevision)
        val session = DownloadSession(identity, expectedSha256)
        // 1. Verificación previa de seguridad de la URL inicial
        if (!ApkSecurityValidator.isValidReleaseUrl(downloadUrl)) {
            return@withContext Result.failure(
                SecurityException("La URL de descarga no cumple con las directivas de seguridad HTTPS y dominios autorizados de GitHub.")
            )
        }

        try {
            var currentUrl = downloadUrl
            var redirects = 0
            var connected = false

            while (redirects < 5 && !connected) {
                if (!ApkSecurityValidator.isValidReleaseUrl(currentUrl)) {
                    return@withContext Result.failure(
                        SecurityException("Redirección rechazada: la URL de destino no es un host seguro de GitHub.")
                    )
                }

                val url = URL(currentUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20000
                    readTimeout = 25000
                    setRequestProperty("User-Agent", "MegasCU-Updater/${com.ams.megascu.BuildConfig.VERSION_NAME}")
                    setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                }

                val status = connection.responseCode
                if (status == HttpURLConnection.HTTP_MOVED_TEMP ||
                    status == HttpURLConnection.HTTP_MOVED_PERM ||
                    status == HttpURLConnection.HTTP_SEE_OTHER ||
                    status == 307 || status == 308
                ) {
                    val location = connection.getHeaderField("Location")
                    connection.disconnect()
                    if (!location.isNullOrBlank()) {
                        currentUrl = location
                        redirects++
                    } else {
                        break
                    }
                } else if (status in 200..299) {
                    connected = true
                } else {
                    return@withContext Result.failure(
                        Exception("Error del servidor al descargar la APK (HTTP $status)")
                    )
                }
            }

            if (connection == null || !connected) {
                return@withContext Result.failure(Exception("No se pudo conectar con el servidor de descargas."))
            }

            val remoteLength = connection.contentLengthLong.let { if (it > 0) it else connection.contentLength.toLong() }
            if (remoteLength > ApkSecurityValidator.MAX_APK_SIZE_BYTES) {
                return@withContext Result.failure(
                    SecurityException("El tamaño del paquete excede el límite máximo permitido de seguridad (150 MB).")
                )
            }

            val totalBytes = remoteLength

            val sanitizedVersion = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val downloadDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir, "updates").apply {
                if (!exists()) mkdirs()
            }
            destinationFile = File(downloadDir, "MegasCU_${sanitizedVersion}_${expectedVersionCode}_${java.util.UUID.randomUUID()}.apk")

            activePaths.add(destinationFile.canonicalPath)
            val buffer = ByteArray(32 * 1024)
            var totalDownloaded = 0L
            BufferedInputStream(connection.inputStream, 32 * 1024).use { input ->
                FileOutputStream(destinationFile).use { output ->
                    while (true) {
                        if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false)
                            throw kotlinx.coroutines.CancellationException()
                        val bytesRead = input.read(buffer)
                        if (bytesRead < 0) break
                        totalDownloaded += bytesRead
                        require(totalDownloaded <= ApkSecurityValidator.MAX_APK_SIZE_BYTES) { "La descarga excedió el límite de 150 MB." }
                        output.write(buffer, 0, bytesRead)
                        val progress = if (totalBytes > 0) (totalDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else -1f
                        onProgress(totalDownloaded, totalBytes, progress)
                    }
                    output.flush()
                }
            }

            onProgress(totalDownloaded, totalBytes, -2f)

            // Firma, paquete y versión; SHA-256 calculado, no comparado.
            if (totalBytes > 0 && totalDownloaded != totalBytes) {
                destinationFile.delete()
                return@withContext Result.failure(SecurityException("Descarga incompleta"))
            }
            val validation = ApkSecurityValidator.verifyApk(
                context = context,
                apkFile = destinationFile,
                expectedSha256 = expectedSha256,
                expectedVersionName = versionName,
                expectedVersionCode = expectedVersionCode
            )

            if (!validation.isValid) {
                destinationFile.delete()
                return@withContext Result.failure(
                    SecurityException(validation.errorMessage ?: "Fallo de validación de integridad y firma del APK descargado.")
                )
            }

            if (!GitHubUpdateChecker.isAuthorizedSession(context, identity)) {
                destinationFile.delete()
                return@withContext Result.failure(SecurityException("La release ya no está autorizada"))
            }
            if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false) throw kotlinx.coroutines.CancellationException()
            sessions[destinationFile.canonicalPath] = session
            Log.i(TAG, "APK: firma y versión verificadas; SHA-256 calculado (sin comparación): ${validation.actualSha256}")
            Result.success(destinationFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            destinationFile?.delete()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error downloading update APK", e)
            destinationFile?.delete()
            Result.failure(e)
        } finally {
            destinationFile?.let { file -> runCatching { activePaths.remove(file.canonicalPath) } }
            try {
                connection?.disconnect()
            } catch (e: Exception) { Log.w(TAG, "No se pudo cerrar la conexión HTTP", e) }
        }
    }

    /**
     * Launches the native Android Package Installer for the given [apkFile] using FileProvider.
     */
    suspend fun installApk(context: Context, apkFile: File, expectedSha256: String,
        expectedVersionName: String, expectedVersionCode: Int): Boolean {
        val session = try { withContext(Dispatchers.IO) {
            val key = apkFile.canonicalPath
            val candidate = sessions[key] ?: return@withContext null
            if (System.currentTimeMillis() - candidate.startedAt !in 0L..86_400_000L ||
                candidate.identity.name != expectedVersionName || candidate.identity.code != expectedVersionCode ||
                candidate.checksum.orEmpty() != expectedSha256 ||
                !GitHubUpdateChecker.isAuthorizedSession(context, candidate.identity)) {
                sessions.remove(key); apkFile.delete(); return@withContext null
            }
            val validation = ApkSecurityValidator.verifyApk(context = context, apkFile = apkFile,
                expectedSha256 = candidate.checksum, expectedVersionName = candidate.identity.name,
                expectedVersionCode = candidate.identity.code)
            if (!validation.isValid) {
                Log.e(TAG, "Instalación bloqueada: ${validation.errorMessage}")
                sessions.remove(key); apkFile.delete(); return@withContext null
            }
            candidate
        } } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { Log.e(TAG, "Error validando APK", e); null } ?: return false
        return withContext(Dispatchers.Main.immediate) {
            // Recheck after the IO validation: revocation or a newer installed build may have intervened.
            if (!GitHubUpdateChecker.isAuthorizedSession(context, session.identity)) return@withContext false
            try {
                val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
                Diagnostics.record(Diagnostics.Event.INSTALLER)
                true
            } catch (e: Exception) {
                Log.e(TAG, "Error launching package installer", e)
                false
            }
        }
    }
}

