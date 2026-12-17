package com.ninemoonsmusic.dbmeter.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.ninemoonsmusic.dbmeter.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale

data class InstalledPackageMetadata(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val certSha256Digests: Set<String>
)

data class ArchivePackageMetadata(
    val packageName: String?,
    val versionName: String?,
    val versionCode: Long,
    val certSha256Digests: Set<String>
)

enum class DownloadPhase {
    IDLE,
    CONNECTING,
    DOWNLOADING,
    VERIFYING,
    READY,
    FAILED
}

data class DownloadProgressSnapshot(
    val percent: Int = 0,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val isIndeterminate: Boolean = false,
    val phase: DownloadPhase = DownloadPhase.IDLE,
    val bytesPerSecond: Long = 0L
)

/**
 * Guarantees strictly non-decreasing progress percentages within a single download attempt
 * and avoids flooding UI StateFlow on every 8 KB read buffer.
 */
class MonotonicProgressTracker {
    private var maxPercentEmitted: Int = -1
    private var lastBytesSnapshot: Long = 0L

    fun update(bytesDownloaded: Long, totalBytes: Long, bytesPerSecond: Long = 0L): DownloadProgressSnapshot? {
        if (bytesDownloaded < 0L) return null
        if (totalBytes <= 0L) {
            if (bytesDownloaded - lastBytesSnapshot >= INDETERMINATE_STEP_BYTES || lastBytesSnapshot == 0L) {
                lastBytesSnapshot = bytesDownloaded
                return DownloadProgressSnapshot(
                    percent = maxPercentEmitted.coerceAtLeast(0),
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = -1L,
                    isIndeterminate = true,
                    phase = DownloadPhase.DOWNLOADING,
                    bytesPerSecond = bytesPerSecond
                )
            }
            return null
        }

        val rawPct = ((bytesDownloaded.coerceAtMost(totalBytes) * 100L) / totalBytes).toInt().coerceIn(0, 100)
        val clampedPct = maxOf(maxPercentEmitted, rawPct)
        if (clampedPct > maxPercentEmitted) {
            maxPercentEmitted = clampedPct
            lastBytesSnapshot = bytesDownloaded
            return DownloadProgressSnapshot(
                percent = clampedPct,
                bytesDownloaded = bytesDownloaded,
                totalBytes = totalBytes,
                isIndeterminate = false,
                phase = DownloadPhase.DOWNLOADING,
                bytesPerSecond = bytesPerSecond
            )
        }
        return null
    }

    private companion object {
        const val INDETERMINATE_STEP_BYTES = 128L * 1024L
    }
}

sealed class ApkVerificationResult {
    data class Valid(
        val sha256: String,
        val versionCode: Long,
        val versionName: String?
    ) : ApkVerificationResult()

    data class Rejected(val reason: String) : ApkVerificationResult()
}

/**
 * Pure policy verifier checking downloaded APK identity, authoritative numeric versionCode comparison,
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
        actualSha256: String,
        archiveVersionName: String? = null
    ): ApkVerificationResult {
        if (archivePackageName.isNullOrBlank()) {
            return ApkVerificationResult.Rejected("Downloaded file is not a valid Android APK package.")
        }
        if (archivePackageName != installedPackageName) {
            return ApkVerificationResult.Rejected(
                "APK package mismatch ($archivePackageName != $installedPackageName)."
            )
        }
        when (AppUpdateInfo.evaluateEligibility(installedVersionCode, archiveVersionCode)) {
            UpdateEligibility.ALREADY_UP_TO_DATE ->
                return ApkVerificationResult.Rejected(
                    "Downloaded APK build ($archiveVersionCode) is not newer than installed build ($installedVersionCode)."
                )
            UpdateEligibility.BLOCK_DOWNGRADE ->
                return ApkVerificationResult.Rejected(
                    "Downgrade blocked: downloaded APK build ($archiveVersionCode) is not newer than installed build ($installedVersionCode)."
                )
            UpdateEligibility.UPDATE_AVAILABLE -> Unit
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
        return ApkVerificationResult.Valid(
            sha256 = actualSha256,
            versionCode = archiveVersionCode,
            versionName = archiveVersionName
        )
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }
}

sealed class ApkPrepareResult {
    data class ReadyToInstall(
        val installIntent: Intent,
        val sha256: String,
        val verifiedVersionName: String?,
        val verifiedVersionCode: Long
    ) : ApkPrepareResult()

    data class NeedsInstallPermission(val settingsIntent: Intent) : ApkPrepareResult()
    data class Failed(val reason: String) : ApkPrepareResult()
}

/**
 * Authoritative reader querying Android [PackageManager] directly for installed and archive metadata.
 */
object PackageMetadataReader {
    private const val TAG = "DbMeterUpdater"

    fun readInstalledMetadata(context: Context): InstalledPackageMetadata {
        val pm = context.packageManager
        val pkgName = context.packageName
        val info = readInstalledPackageInfo(pm, pkgName)
        if (info == null) {
            return InstalledPackageMetadata(
                packageName = pkgName,
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                certSha256Digests = emptySet()
            )
        }
        val verName = info.versionName ?: BuildConfig.VERSION_NAME
        val verCode = PackageInfoCompat.getLongVersionCode(info)
        val certs = extractCertSha256Digests(info)
        runCatching {
            Log.i(
                TAG,
                "InstalledPackage package=$pkgName versionName=$verName longVersionCode=$verCode certs=${certs.map { it.take(12) }}"
            )
        }
        return InstalledPackageMetadata(
            packageName = info.packageName ?: pkgName,
            versionName = verName,
            versionCode = verCode,
            certSha256Digests = certs
        )
    }

    fun readArchiveMetadata(pm: PackageManager, apkPath: String): ArchivePackageMetadata? {
        val info = readPackageArchiveInfo(pm, apkPath) ?: return null
        val meta = ArchivePackageMetadata(
            packageName = info.packageName,
            versionName = info.versionName,
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            certSha256Digests = extractCertSha256Digests(info)
        )
        runCatching {
            Log.i(
                TAG,
                "DownloadedArchive package=${meta.packageName} versionName=${meta.versionName} longVersionCode=${meta.versionCode} certs=${meta.certSha256Digests.map { it.take(12) }}"
            )
        }
        return meta
    }

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkPath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            null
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
}

/**
 * Downloads a release APK strictly from approved HTTPS hosts into app-private cache,
 * validates checksum/package/versionCode/signing certificates against [PackageManager],
 * and prepares a FileProvider package installer Intent without requesting storage permissions.
 */
class ApkDownloadAndVerifier(
    private val connectTimeoutMs: Int = 10000,
    private val readTimeoutMs: Int = 20000,
    private val allowLocalhostHttp: Boolean = false
) {
    suspend fun downloadAndPrepareInstall(
        context: Context,
        updateInfo: AppUpdateInfo,
        onProgress: (DownloadProgressSnapshot) -> Unit = {}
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

        val tracker = MonotonicProgressTracker()
        onProgress(DownloadProgressSnapshot(percent = 0, totalBytes = -1L, isIndeterminate = true, phase = DownloadPhase.CONNECTING))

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
                    setRequestProperty("Accept-Encoding", "identity")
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

                onProgress(
                    DownloadProgressSnapshot(
                        percent = 0,
                        bytesDownloaded = 0L,
                        totalBytes = expectedBytes,
                        isIndeterminate = expectedBytes <= 0L,
                        phase = DownloadPhase.DOWNLOADING
                    )
                )

                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                val downloadStartNs = System.nanoTime()
                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16384)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalRead += read
                            if (totalRead > MAX_APK_BYTES) {
                                return@withContext ApkPrepareResult.Failed("APK download exceeded maximum allowed size.")
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            val elapsedNs = (System.nanoTime() - downloadStartNs).coerceAtLeast(1L)
                            val speedBps = if (elapsedNs >= 150_000_000L) {
                                (totalRead * 1_000_000_000L) / elapsedNs
                            } else {
                                0L
                            }
                            tracker.update(totalRead, expectedBytes, speedBps)?.let(onProgress)
                        }
                        output.flush()
                    }
                }

                if (totalRead <= 0L || (expectedBytes > 0L && totalRead != expectedBytes)) {
                    partFile.delete()
                    return@withContext ApkPrepareResult.Failed("Interrupted APK download (received $totalRead of $expectedBytes bytes).")
                }

                downloadedSha256 = digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
                onProgress(
                    DownloadProgressSnapshot(
                        percent = 100,
                        bytesDownloaded = totalRead,
                        totalBytes = if (expectedBytes > 0L) expectedBytes else totalRead,
                        isIndeterminate = false,
                        phase = DownloadPhase.VERIFYING
                    )
                )
            }

            // Independently inspect downloaded APK archive & currently installed package from PackageManager
            val pm = context.packageManager
            val archiveMeta = PackageMetadataReader.readArchiveMetadata(pm, partFile.absolutePath)
                ?: run {
                    partFile.delete()
                    return@withContext ApkPrepareResult.Failed("Downloaded file is corrupt or not a valid APK.")
                }
            val installedMeta = PackageMetadataReader.readInstalledMetadata(context)

            val verification = ApkVerificationPolicy.verify(
                archivePackageName = archiveMeta.packageName,
                archiveVersionCode = archiveMeta.versionCode,
                archiveCertDigests = archiveMeta.certSha256Digests,
                installedPackageName = installedMeta.packageName,
                installedVersionCode = installedMeta.versionCode,
                installedCertDigests = installedMeta.certSha256Digests,
                expectedSha256 = updateInfo.expectedSha256,
                actualSha256 = downloadedSha256,
                archiveVersionName = archiveMeta.versionName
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
            onProgress(
                DownloadProgressSnapshot(
                    percent = 100,
                    bytesDownloaded = finalFile.length(),
                    totalBytes = finalFile.length(),
                    isIndeterminate = false,
                    phase = DownloadPhase.READY
                )
            )
            ApkPrepareResult.ReadyToInstall(
                installIntent = installIntent,
                sha256 = downloadedSha256,
                verifiedVersionName = archiveMeta.versionName,
                verifiedVersionCode = archiveMeta.versionCode
            )
        } catch (c: CancellationException) {
            partFile.delete()
            throw c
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
