package com.ams.megascu.utils

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.ams.megascu.BuildConfig
import java.io.File
import java.io.FileInputStream
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.regex.Pattern

data class ApkValidationResult(
    val isValid: Boolean,
    val isSignatureValid: Boolean = false,
    val isPackageNameValid: Boolean = false,
    val actualSha256: String = "",
    val expectedSha256: String? = null,
    val isSha256Matching: Boolean? = null,
    val packageVersionName: String? = null,
    val packageVersionCode: Long = 0L,
    val errorMessage: String? = null
)

object ApkSecurityValidator {

    private const val TAG = "ApkSecurityValidator"

    // Whitelist of approved domains for update checks and downloads
    private val ALLOWED_DOMAINS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "raw.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "codeload.github.com",
        "s3.amazonaws.com"
    )

    private val REPO_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+$")
    private val SHA256_HEX_PATTERN = Pattern.compile("^[a-fA-F0-9]{64}$")

    /** Maximum allowed APK size: 150 MB to protect against DoS/storage exhaustion */
    const val MAX_APK_SIZE_BYTES = 150 * 1024 * 1024L // 150MB

    /** Minimum expected APK size: 100 KB to avoid corrupted empty files */
    const val MIN_APK_SIZE_BYTES = 100 * 1024L

    /**
     * Validates whether a given repository identifier string is strictly in format "owner/repo".
     */
    fun isValidRepoIdentifier(repo: String?): Boolean {
        if (repo.isNullOrBlank()) return false
        return REPO_PATTERN.matcher(repo.trim()).matches()
    }

    /**
     * Validates whether a given URL is a secure HTTPS GitHub release / asset URL.
     * Prevents open-redirects, SSRF, non-HTTPS protocols, or unexpected third-party hosts.
     */
    fun isValidReleaseUrl(urlString: String?): Boolean {
        if (urlString.isNullOrBlank()) return false
        return try {
            val url = URL(urlString.trim())
            // 1. Strict HTTPS requirement
            val protocol = url.protocol?.lowercase(Locale.ROOT) ?: return false
            if (protocol != "https") {
                Log.w(TAG, "Rejected insecure URL scheme: $protocol")
                return false
            }

            val host = url.host?.lowercase(Locale.ROOT) ?: return false

            // 2. Reject credentials in URL (e.g. user:pass@host)
            if (url.userInfo != null) {
                Log.w(TAG, "Rejected URL with embedded credentials: $urlString")
                return false
            }

            // 3. Port check (must be standard or default)
            if (url.port != -1 && url.port != 443) {
                Log.w(TAG, "Rejected URL with non-standard port: ${url.port}")
                return false
            }

            // 4. Host whitelisting
            val isAllowed = ALLOWED_DOMAINS.contains(host) ||
                host.endsWith(".github.com") ||
                host.endsWith(".githubusercontent.com") ||
                host.endsWith(".amazonaws.com") ||
                host.endsWith(".s3.amazonaws.com")

            if (!isAllowed) {
                Log.w(TAG, "Rejected untrusted host: $host")
            }
            isAllowed
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing release URL: $urlString", e)
            false
        }
    }

    /**
     * Calculates the SHA-256 cryptographic digest of a local file in lowercase hex.
     */
    fun calculateSha256(file: File): String {
        if (!file.exists() || file.length() == 0L) return ""
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(64 * 1024)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        val hashBytes = digest.digest()
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Searches for a 64-character SHA-256 hexadecimal hash inside release notes / changelog text.
     */
    fun extractExpectedSha256(releaseBody: String?): String? {
        if (releaseBody.isNullOrBlank()) return null
        val normalized = releaseBody.trim()
        val labelled = Pattern.compile("(?i)(?:sha256|sha-256|sha256sum|checksum)\\s*[:=]?\\s*`?([a-fA-F0-9]{64})`?").matcher(normalized)
        if (labelled.find()) return labelled.group(1)?.lowercase(Locale.ROOT)
        val firstToken = Pattern.compile("(?m)^\\s*([a-fA-F0-9]{64})(?:\\s+.*)?$").matcher(normalized)
        return if (firstToken.find()) firstToken.group(1)?.lowercase(Locale.ROOT) else null
    }

    /**
     * Checks package, signature and structure before handing off to PackageInstaller.
     * Calculates SHA-256 for diagnostics; comparison remains disabled by developer directive.
     */
    fun verifyApk(
        context: Context,
        apkFile: File,
        expectedSha256: String? = null,
        expectedPackageName: String = context.packageName,
        expectedVersionName: String? = null,
        expectedVersionCode: Int? = null
    ): ApkValidationResult {
        // 1. File existence and size boundaries
        if (!apkFile.exists() || !apkFile.isFile) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "El archivo APK descargado no existe en el almacenamiento local."
            )
        }

        val fileLength = apkFile.length()
        if (fileLength < MIN_APK_SIZE_BYTES) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "El archivo APK está corrupto o incompleto (tamaño menor a 100 KB)."
            )
        }
        if (fileLength > MAX_APK_SIZE_BYTES) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "El archivo APK excede el tamaño máximo permitido de seguridad (150 MB)."
            )
        }

        // 2. SHA-256 calculation and verification
        val actualSha256 = calculateSha256(apkFile)
        if (actualSha256.isBlank()) {
            return ApkValidationResult(
                isValid = false,
                errorMessage = "No se pudo calcular el resumen criptográfico SHA-256 del archivo."
            )
        }

        val cleanExpectedSha256 = expectedSha256?.trim()?.lowercase(Locale.ROOT)
        // Verificación de hash SHA-256 omitida/desactivada por directiva del desarrollador principal (canal seguro exclusivo)
        val isSha256Matching: Boolean? = null // Calculado, no comparado.

        // 3. Inspect package archive info via PackageManager
        val pm = context.packageManager
        val archiveInfo: PackageInfo? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading package archive info", e)
            null
        }

        if (archiveInfo == null) {
            return ApkValidationResult(
                isValid = false,
                actualSha256 = actualSha256,
                expectedSha256 = cleanExpectedSha256,
                isSha256Matching = isSha256Matching,
                errorMessage = "El instalador descargado no es un paquete Android (APK) válido o está dañado."
            )
        }

        // 4. Verify package name identity matches
        val apkPackageName = archiveInfo.packageName
        val isPackageNameValid = (apkPackageName == expectedPackageName)
        if (!isPackageNameValid) {
            return ApkValidationResult(
                isValid = false,
                isPackageNameValid = false,
                actualSha256 = actualSha256,
                expectedSha256 = cleanExpectedSha256,
                isSha256Matching = isSha256Matching,
                errorMessage = "El identificador del paquete ($apkPackageName) no coincide con MegasCU ($expectedPackageName)."
            )
        }

        val apkVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        val apkVersionName = archiveInfo.versionName ?: ""
        if (expectedVersionName != null || expectedVersionCode != null) {
            if (expectedVersionName == null || expectedVersionCode == null ||
                !MegasReleaseContract.apkMatches(apkVersionName, apkVersionCode, expectedVersionName,
                    expectedVersionCode, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, GitHubUpdateChecker.channel(context))) {
                return ApkValidationResult(isValid = false, isPackageNameValid = true,
                    actualSha256 = actualSha256, expectedSha256 = cleanExpectedSha256,
                    packageVersionName = apkVersionName, packageVersionCode = apkVersionCode,
                    errorMessage = "La versión del APK no coincide con la release o no permite actualizar.")
            }
        }

        // 5. Compare signing certificate with current installed app
        val isSignatureValid = try {
            val currentPkgInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    pm.getPackageInfo(
                        context.packageName,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                    )
                } catch (_: Exception) { null }
            } else {
                try {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                } catch (_: Exception) { null }
            }

            // Fail closed even when PackageManager cannot provide signing certificates.
            // Verify the APK signature schemes, then compare the full set of current signers.
            val verified = com.android.apksig.ApkVerifier.Builder(apkFile)
                .setMinCheckedPlatformVersion(Build.VERSION.SDK_INT)
                .setMaxCheckedPlatformVersion(Build.VERSION.SDK_INT).build().verify()
            val currentSignatures = extractSignatures(currentPkgInfo).map { it.toList() }.toSet()
            val apkSignatures = extractSignatures(archiveInfo).map { it.toList() }.toSet()
            val verifiedSignatures = verified.signerCertificates.map { it.encoded.toList() }.toSet()
            verified.isVerified && currentSignatures.isNotEmpty() &&
                currentSignatures == apkSignatures && apkSignatures == verifiedSignatures
        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron verificar los certificados de firma", e)
            false
        }

        if (!isSignatureValid) {
            return ApkValidationResult(
                isValid = false,
                isSignatureValid = false,
                isPackageNameValid = true,
                actualSha256 = actualSha256,
                expectedSha256 = cleanExpectedSha256,
                isSha256Matching = isSha256Matching,
                packageVersionName = apkVersionName,
                packageVersionCode = apkVersionCode,
                errorMessage = "La firma criptográfica del paquete no coincide con la clave de MegasCU instalada."
            )
        }

        return ApkValidationResult(
            isValid = true,
            isSignatureValid = true,
            isPackageNameValid = true,
            actualSha256 = actualSha256,
            expectedSha256 = cleanExpectedSha256,
            isSha256Matching = isSha256Matching,
            packageVersionName = apkVersionName,
            packageVersionCode = apkVersionCode
        )
    }

    private fun extractSignatures(packageInfo: PackageInfo?): List<ByteArray> {
        if (packageInfo == null) return emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptyList()
            // Production key is unchanged. Do not accept an arbitrary historical certificate.
            return signingInfo.apkContentsSigners?.map { it.toByteArray() } ?: emptyList()
        } else {
            @Suppress("DEPRECATION")
            return packageInfo.signatures?.map { it.toByteArray() } ?: emptyList()
        }
    }
}
