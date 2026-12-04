package com.ninemoonsmusic.dbmeter.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale

sealed class ApkVerificationResult {
    data class Valid(val sha256: String, val versionCode: Long) : ApkVerificationResult()
    data class Rejected(val reason: String) : ApkVerificationResult()
}

/**
 * Pure policy verifier checking downloaded APK identity, monotonic upgrade versionCode,
 * signing certificate compatibility, and optional release checksum before installer launch.
 */
object ApkVerificationPolicy {

    fun verify(
        archivePackageName: String?,
        archiveVersionCode: Long,
        archiveCertDigests: Set<String>,
        installedPackageName: String,
        installedVersionCode: Long,
        installedCertDigests: Set<String>,
        expectedSha256: String?,
        actualSha256: String
    ): ApkVerificationResult {
        if (archivePackageName.isNullOrBlank()) {
            return ApkVerificationResult.Rejected("Downloaded file is not a valid Android APK package.")
        }
        if (archivePackageName != installedPackageName) {
            return ApkVerificationResult.Rejected(
                "APK package mismatch ($archivePackageName != $installedPackageName)."
            )
        }
        if (archiveVersionCode <= installedVersionCode) {
            return ApkVerificationResult.Rejected(
                "Downloaded APK build ($archiveVersionCode) is not newer than installed build ($installedVersionCode)."
            )
        }
        if (archiveCertDigests.isEmpty() || installedCertDigests.isEmpty()) {
            return ApkVerificationResult.Rejected("Unable to verify APK signing certificates.")
        }
        val hasMatchingCert = archiveCertDigests.any { cert -> cert in installedCertDigests }
        if (!hasMatchingCert) {
            return ApkVerificationResult.Rejected(
                "Downloaded APK signing certificate does not match the installed application."
            )
        }
        if (!expectedSha256.isNullOrBlank() && !actualSha256.equals(expectedSha256.trim(), ignoreCase = true)) {
            return ApkVerificationResult.Rejected("APK checksum mismatch. Download rejected.")
        }
        return ApkVerificationResult.Valid(sha256 = actualSha256, versionCode = archiveVersionCode)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }
}

sealed class ApkPrepareResult {
    data class ReadyToInstall(val installIntent: Intent, val sha256: String) : ApkPrepareResult()
    data class NeedsInstallPermission(val settingsIntent: Intent) : ApkPrepareResult()
    data class Failed(val reason: String) : ApkPrepareResult()
}

/**
 * Downloads a release APK strictly from approved HTTPS hosts into app-private cache,
 * validates checksum/package/versionCode/signing certificates, and prepares a FileProvider
 * package installer Intent without ever requesting broad storage permissions.
 */
class ApkDownloadAndVerifier(
    private val connectTimeoutMs: Int = 10000,
    private val readTimeoutMs: Int = 20000,
    private val allowLocalhostHttp: Boolean = false
) {
    suspend fun downloadAndPrepareInstall(
        context: Context,
        updateInfo: AppUpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): ApkPrepareResult = withContext(Dispatchers.IO) {
        val downloadUrl = updateInfo.downloadUrl
        if (!AppUpdateService.isAllowedDownloadUrl(downloadUrl, allowLocalhostHttp)) {
            return@withContext ApkPrepareResult.Failed("Blocked unapproved or non-HTTPS APK download URL.")
        }

        val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
        val partFile = File(updatesDir, "pending_update.apk.part")
        val finalFile = File(updatesDir, "pending_update.apk")
        partFile.delete()
        finalFile.delete()

        var connection: HttpURLConnection? = null
        try {
            var currentUrl = URL(downloadUrl)
            var redirectsRemaining = MAX_REDIRECTS
            var downloadedSha256: String? = null

            while (downloadedSha256 == null) {
                connection?.disconnect()
                connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream")
                    setRequestProperty("User-Agent", "dBMeter-Android/${updateInfo.versionName}")
                }

                val code = connection.responseCode
                if (code in REDIRECT_CODES && redirectsRemaining > 0) {
                    val location = connection.getHeaderField("Location")
                        ?: return@withContext ApkPrepareResult.Failed("APK redirect missing Location header.")
                    val resolved = URL(currentUrl, location)
                    val allowRedirectHttp = allowLocalhostHttp && currentUrl.protocol.equals("http", ignoreCase = true)
                    if (!AppUpdateService.isAllowedDownloadUrl(resolved.toString(), allowRedirectHttp)) {
                        return@withContext ApkPrepareResult.Failed("Blocked unapproved APK redirect host.")
                    }
                    currentUrl = resolved
                    redirectsRemaining--
                    continue
                }

                if (code != HttpURLConnection.HTTP_OK) {
                    return@withContext ApkPrepareResult.Failed("APK download failed with HTTP $code.")
                }

                val expectedBytes = connection.contentLengthLong
                if (expectedBytes > MAX_APK_BYTES) {
                    return@withContext ApkPrepareResult.Failed("APK exceeds maximum allowed size.")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalRead += read
                            if (totalRead > MAX_APK_BYTES) {
                                return@withContext ApkPrepareResult.Failed("APK download exceeded maximum allowed size.")
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            if (expectedBytes > 0L) {
                                val pct = ((totalRead * 100L) / expectedBytes).toInt().coerceIn(0, 100)
                                onProgress(pct)
                            }
                        }
                        output.flush()
                    }
                }

                if (totalRead <= 0L || (expectedBytes > 0L && totalRead != expectedBytes)) {
                    partFile.delete()
                    return@withContext ApkPrepareResult.Failed("Interrupted APK download (received $totalRead of $expectedBytes bytes).")
                }

                downloadedSha256 = digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
            }

            // Inspect downloaded APK archive & compare against installed application
            val pm = context.packageManager
            val archiveInfo = readPackageArchiveInfo(pm, partFile.absolutePath)
                ?: run {
                    partFile.delete()
                    return@withContext ApkPrepareResult.Failed("Downloaded file is corrupt or not a valid APK.")
                }
            val installedInfo = readInstalledPackageInfo(pm, context.packageName)
                ?: run {
                    partFile.delete()
                    return@withContext ApkPrepareResult.Failed("Unable to inspect installed application signature.")
                }

            val verification = ApkVerificationPolicy.verify(
                archivePackageName = archiveInfo.packageName,
                archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo),
                archiveCertDigests = extractCertSha256Digests(archiveInfo),
                installedPackageName = context.packageName,
                installedVersionCode = PackageInfoCompat.getLongVersionCode(installedInfo),
                installedCertDigests = extractCertSha256Digests(installedInfo),
                expectedSha256 = updateInfo.expectedSha256,
                actualSha256 = downloadedSha256
            )

            when (verification) {
                is ApkVerificationResult.Rejected -> {
                    partFile.delete()
                    return@withContext ApkPrepareResult.Failed(verification.reason)
                }
                is ApkVerificationResult.Valid -> Unit
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !pm.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return@withContext ApkPrepareResult.NeedsInstallPermission(permIntent)
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                finalFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ApkPrepareResult.ReadyToInstall(installIntent = installIntent, sha256 = downloadedSha256)
        } catch (_: SocketTimeoutException) {
            partFile.delete()
            ApkPrepareResult.Failed("Download timed out while fetching APK.")
        } catch (_: UnknownHostException) {
            partFile.delete()
            ApkPrepareResult.Failed("No internet connection while downloading APK.")
        } catch (e: Exception) {
            partFile.delete()
            ApkPrepareResult.Failed("APK download failed: ${e.localizedMessage ?: "Network error"}")
        } finally {
            connection?.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkPath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        }
    }

    @Suppress("DEPRECATION")
    private fun readInstalledPackageInfo(pm: PackageManager, packageName: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCertSha256Digests(info: PackageInfo): Set<String> {
        val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                else signingInfo.signingCertificateHistory
            } else {
                info.signatures
            }
        } else {
            info.signatures
        }
        if (rawSignatures.isNullOrEmpty()) return emptySet()
        return rawSignatures.map { sig -> ApkVerificationPolicy.sha256Hex(sig.toByteArray()) }.toSet()
    }

    companion object {
        private const val MAX_APK_BYTES = 100L * 1024L * 1024L
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(
            HttpURLConnection.HTTP_MOVED_PERM,
            HttpURLConnection.HTTP_MOVED_TEMP,
            HttpURLConnection.HTTP_SEE_OTHER,
            307,
            308
        )
    }
}
