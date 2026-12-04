package com.ninemoonsmusic.dbmeter.data.update

import com.ninemoonsmusic.dbmeter.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale

sealed class UpdateCheckResult {
    data class UpdateAvailable(val updateInfo: AppUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersionCode: Int, val currentVersionName: String) : UpdateCheckResult()
    data class NoUpdateAvailable(val message: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Hardened release update discovery client pinned to the authoritative GitHub repository.
 */
class AppUpdateService(
    private val connectTimeoutMs: Int = 10000,
    private val readTimeoutMs: Int = 15000,
    private val allowLocalhostHttp: Boolean = false
) {
    suspend fun checkForUpdates(
        urlStr: String = AUTHORITATIVE_RELEASES_URL,
        currentVersionCode: Int,
        currentVersionName: String,
        releaseChannel: String = BuildConfig.RELEASE_CHANNEL
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (urlStr.isBlank()) {
            return@withContext UpdateCheckResult.Error("Update endpoint is not configured.")
        }
        if (!isAllowedApiUrl(urlStr, allowLocalhostHttp)) {
            return@withContext UpdateCheckResult.Error("Blocked unapproved or non-HTTPS update source URL.")
        }

        var connection: HttpURLConnection? = null
        val outcome: UpdateCheckResult = try {
            var currentUrl = URL(urlStr)
            var redirectsRemaining = MAX_REDIRECTS
            var loopResult: UpdateCheckResult? = null

            while (loopResult == null) {
                connection?.disconnect()
                connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "dBMeter-Android/$currentVersionName")
                }

                val responseCode = connection.responseCode
                if (responseCode in REDIRECT_CODES && redirectsRemaining > 0) {
                    val location = connection.getHeaderField("Location")
                    if (location.isNullOrBlank()) {
                        loopResult = UpdateCheckResult.Error("Update server returned redirect without Location header.")
                        continue
                    }
                    val resolved = URL(currentUrl, location)
                    val allowRedirectHttp = allowLocalhostHttp && currentUrl.protocol.equals("http", ignoreCase = true)
                    if (!isAllowedApiUrl(resolved.toString(), allowRedirectHttp)) {
                        loopResult = UpdateCheckResult.Error("Blocked insecure or unapproved redirect target.")
                        continue
                    }
                    currentUrl = resolved
                    redirectsRemaining--
                    continue
                }

                when (responseCode) {
                    HttpURLConnection.HTTP_OK -> Unit
                    403 -> {
                        val remaining = connection.getHeaderField("X-RateLimit-Remaining")
                        val message = if (remaining == "0") {
                            "GitHub API rate limit reached. Please try again later."
                        } else {
                            "Update service denied access (HTTP 403)."
                        }
                        loopResult = UpdateCheckResult.Error(message)
                        continue
                    }
                    404 -> {
                        loopResult = UpdateCheckResult.Error("Update release endpoint unavailable (HTTP 404).")
                        continue
                    }
                    429 -> {
                        loopResult = UpdateCheckResult.Error("Too many update requests (HTTP 429). Please try again later.")
                        continue
                    }
                    in 500..599 -> {
                        loopResult = UpdateCheckResult.Error("Update server temporarily unavailable (HTTP $responseCode).")
                        continue
                    }
                    else -> {
                        loopResult = UpdateCheckResult.Error("Update server returned HTTP $responseCode.")
                        continue
                    }
                }

                if (connection.contentLengthLong > MAX_METADATA_BYTES) {
                    loopResult = UpdateCheckResult.Error("Update metadata exceeds maximum allowed size.")
                    continue
                }

                val responseText = readBoundedUtf8(connection.inputStream, MAX_METADATA_BYTES)
                if (responseText == null) {
                    loopResult = UpdateCheckResult.Error("Update metadata exceeds maximum allowed size.")
                    continue
                }

                loopResult = when (
                    val parsed = AppUpdateInfo.fromGitHubReleasesJson(
                        jsonStr = responseText,
                        releaseChannel = releaseChannel,
                        currentVersionCode = currentVersionCode,
                        currentVersionName = currentVersionName,
                        allowLocalhostHttp = allowLocalhostHttp
                    )
                ) {
                    is GitHubReleasesParseResult.UpdateAvailable ->
                        UpdateCheckResult.UpdateAvailable(parsed.updateInfo)
                    is GitHubReleasesParseResult.UpToDate ->
                        UpdateCheckResult.UpToDate(currentVersionCode, currentVersionName)
                    is GitHubReleasesParseResult.NoCompatibleRelease ->
                        UpdateCheckResult.NoUpdateAvailable(parsed.reason)
                    GitHubReleasesParseResult.InvalidJson ->
                        UpdateCheckResult.Error("Invalid update metadata received from server.")
                }
            }
            loopResult
        } catch (_: SocketTimeoutException) {
            UpdateCheckResult.Error("Connection timed out while checking for updates.")
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error("No internet connection or unable to reach GitHub.")
        } catch (e: Exception) {
            UpdateCheckResult.Error("Update check failed: ${e.localizedMessage ?: "Network error"}")
        } finally {
            connection?.disconnect()
        }
        outcome
    }

    private fun readBoundedUtf8(input: InputStream, maxBytes: Int): String? {
        input.use { stream ->
            val buffer = ByteArray(8192)
            val output = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    return null
                }
                output.write(buffer, 0, read)
            }
            return output.toString(Charsets.UTF_8.name())
        }
    }

    companion object {
        const val REPOSITORY_OWNER = "Abhirup-Sahoo"
        const val REPOSITORY_NAME = "db-meter-sound-level"
        const val AUTHORITATIVE_RELEASES_URL =
            "https://api.github.com/repos/$REPOSITORY_OWNER/$REPOSITORY_NAME/releases"

        const val MAX_METADATA_BYTES = 1024 * 1024
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(
            HttpURLConnection.HTTP_MOVED_PERM,
            HttpURLConnection.HTTP_MOVED_TEMP,
            HttpURLConnection.HTTP_SEE_OTHER,
            307,
            308
        )
        private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "10.0.2.2")
        private val APPROVED_API_HOSTS = setOf("api.github.com")
        private val APPROVED_DOWNLOAD_HOSTS = setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "raw.githubusercontent.com"
        )

        fun isAllowedApiUrl(urlStr: String, allowLocalhostHttp: Boolean = false): Boolean {
            if (urlStr.isBlank()) return false
            return try {
                val url = URL(urlStr.trim())
                val scheme = url.protocol.lowercase(Locale.ROOT)
                val host = url.host?.lowercase(Locale.ROOT).orEmpty()
                if (host.isBlank()) return false
                when (scheme) {
                    "https" -> host in APPROVED_API_HOSTS &&
                        url.path.startsWith("/repos/$REPOSITORY_OWNER/$REPOSITORY_NAME/")
                    "http" -> allowLocalhostHttp && host in LOOPBACK_HOSTS
                    else -> false
                }
            } catch (_: Exception) {
                false
            }
        }

        fun isAllowedDownloadUrl(urlStr: String, allowLocalhostHttp: Boolean = false): Boolean {
            if (urlStr.isBlank()) return false
            return try {
                val url = URL(urlStr.trim())
                val scheme = url.protocol.lowercase(Locale.ROOT)
                val host = url.host?.lowercase(Locale.ROOT).orEmpty()
                if (host.isBlank()) return false
                when (scheme) {
                    "https" -> when (host) {
                        "github.com" -> url.path.startsWith("/$REPOSITORY_OWNER/$REPOSITORY_NAME/releases")
                        in APPROVED_DOWNLOAD_HOSTS -> true
                        else -> false
                    }
                    "http" -> allowLocalhostHttp && host in LOOPBACK_HOSTS
                    else -> false
                }
            } catch (_: Exception) {
                false
            }
        }

        fun isAllowedUrl(urlStr: String, allowLocalhostHttp: Boolean = false): Boolean =
            isAllowedDownloadUrl(urlStr, allowLocalhostHttp)
    }
}
