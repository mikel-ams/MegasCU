package com.ams.megascu.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
                        !sessions.containsKey(file.canonicalPath) && activePaths.add(file.canonicalPath)) {
                        try { file.delete() } finally { activePaths.remove(file.canonicalPath) }
                    }
                    if (file.name.matches(Regex("update_[0-9]+\\.part(?:\\.meta)?"))) {
                        val part = File(downloadDir, file.name.removeSuffix(".meta"))
                        if (System.currentTimeMillis() - file.lastModified() > 86_400_000L && activePaths.add(part.canonicalPath)) {
                            try { ResumableUpdateTransfer.discard(part) } finally { activePaths.remove(part.canonicalPath) }
                        }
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
        val cached = GitHubUpdateChecker.cachedResult(context)
        if (cached == null || cached.latestVersionName != versionName || cached.latestVersionCode != expectedVersionCode ||
            cached.apkDownloadUrl != downloadUrl || cached.sha256Checksum != expectedSha256 ||
            cached.assetRevision != expectedAssetRevision) {
            return@withContext Result.failure(SecurityException("La actualización ya no coincide con la release comprobada. Verifica de nuevo."))
        }
        val identity = ReleaseIdentity(versionName, expectedVersionCode, downloadUrl, cached.assetRevision)
        val session = DownloadSession(identity, expectedSha256)
        if (!ApkSecurityValidator.isValidReleaseUrl(downloadUrl) || !GitHubUpdateChecker.isAuthorizedSession(context, identity)) {
            return@withContext Result.failure(SecurityException("La release no está autorizada"))
        }
        val downloadDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir, "updates")
        if (!downloadDir.isDirectory && !downloadDir.mkdirs() && !downloadDir.isDirectory) {
            return@withContext Result.failure(java.io.IOException("No se pudo preparar el almacenamiento"))
        }
        val part = File(downloadDir, "update_${expectedVersionCode}.part")
        val lock = part.canonicalPath
        if (!activePaths.add(lock)) return@withContext Result.failure(IllegalStateException("Ya hay una descarga de esta actualización"))
        val sanitized = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destinationFile = File(downloadDir, "MegasCU_${sanitized}_${expectedVersionCode}_${java.util.UUID.randomUUID()}.apk")
        val destinationLock = destinationFile.canonicalPath
        activePaths.add(destinationLock)
        try {
            ResumableUpdateTransfer.download(part, identity, cached.apkSizeBytes, ApkSecurityValidator.MAX_APK_SIZE_BYTES,
                "MegasCU-Updater/${com.ams.megascu.BuildConfig.VERSION_NAME}", ApkSecurityValidator::isValidReleaseUrl,
                authorized = { GitHubUpdateChecker.isAuthorizedSession(context, identity) }, onProgress = onProgress)
            // The .part file never reaches PackageInstaller. Validate only the complete APK.
            if (!part.renameTo(destinationFile)) throw java.io.IOException("No se pudo finalizar la descarga")
            ResumableUpdateTransfer.discard(part)
            onProgress(destinationFile.length(), destinationFile.length(), -2f)
            val validation = ApkSecurityValidator.verifyApk(context = context, apkFile = destinationFile,
                expectedSha256 = expectedSha256, expectedVersionName = versionName, expectedVersionCode = expectedVersionCode)
            if (!validation.isValid) throw SecurityException(validation.errorMessage ?: "No se pudo verificar la firma de la APK")
            if (!GitHubUpdateChecker.isAuthorizedSession(context, identity)) throw SecurityException("La release ya no está autorizada")
            if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false) throw kotlinx.coroutines.CancellationException()
            sessions[destinationLock] = session
            Result.success(destinationFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Explicit Cancel discards the partial file; network failures can be resumed.
            ResumableUpdateTransfer.discard(part)
            destinationFile.delete()
            throw e
        } catch (e: Exception) {
            if (e !is java.io.IOException || !GitHubUpdateChecker.isAuthorizedSession(context, identity)) ResumableUpdateTransfer.discard(part)
            destinationFile.delete()
            Log.e(TAG, "Error downloading update APK", e)
            Result.failure(e)
        } finally {
            activePaths.remove(lock)
            activePaths.remove(destinationLock)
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

