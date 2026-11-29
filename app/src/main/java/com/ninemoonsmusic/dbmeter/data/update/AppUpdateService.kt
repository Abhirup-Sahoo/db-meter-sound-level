package com.ninemoonsmusic.dbmeter.data.update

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
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Service to check remote release sources for application updates.
 */
class AppUpdateService(
    private val connectTimeoutMs: Int = 10000,
    private val readTimeoutMs: Int = 10000,
    private val allowLocalhostHttp: Boolean = false
) {
    suspend fun checkForUpdates(
        urlStr: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (urlStr.isBlank()) {
            return@withContext UpdateCheckResult.Error("Update source URL is not configured.")
        }
        if (!isAllowedUrl(urlStr, allowLocalhostHttp)) {
            return@withContext UpdateCheckResult.Error("Insecure or invalid update source URL. HTTPS is required.")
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
                    setRequestProperty("Accept", "application/json")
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
                    // Never allow HTTPS -> HTTP downgrade on redirects, even if localhost HTTP was enabled initially.
                    val allowRedirectHttp = allowLocalhostHttp && currentUrl.protocol.equals("http", ignoreCase = true)
                    if (!isAllowedUrl(resolved.toString(), allowRedirectHttp)) {
                        loopResult = UpdateCheckResult.Error("Blocked insecure redirect target from update server.")
                        continue
                    }
                    currentUrl = resolved
                    redirectsRemaining--
                    continue
                }

                if (responseCode != HttpURLConnection.HTTP_OK) {
                    loopResult = UpdateCheckResult.Error("Update server returned HTTP $responseCode")
                    continue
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

                val updateInfo = AppUpdateInfo.fromJson(responseText)
                loopResult = when {
                    updateInfo == null ->
                        UpdateCheckResult.Error("Invalid or corrupted update metadata received from server.")
                    updateInfo.isNewerThan(currentVersionCode) ->
                        UpdateCheckResult.UpdateAvailable(updateInfo)
                    else ->
                        UpdateCheckResult.UpToDate(currentVersionCode, currentVersionName)
                }
            }
            loopResult
        } catch (_: SocketTimeoutException) {
            UpdateCheckResult.Error("Connection timed out while checking for updates.")
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error("Unable to reach update server. Please check your internet connection.")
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
        const val MAX_METADATA_BYTES = 512 * 1024
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(
            HttpURLConnection.HTTP_MOVED_PERM,
            HttpURLConnection.HTTP_MOVED_TEMP,
            HttpURLConnection.HTTP_SEE_OTHER,
            307,
            308
        )
        private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "10.0.2.2")

        fun isAllowedUrl(urlStr: String, allowLocalhostHttp: Boolean = false): Boolean {
            if (urlStr.isBlank()) return false
            return try {
                val url = URL(urlStr.trim())
                val scheme = url.protocol.lowercase(Locale.ROOT)
                val host = url.host?.lowercase(Locale.ROOT).orEmpty()
                if (host.isBlank()) return false
                when (scheme) {
                    "https" -> true
                    "http" -> allowLocalhostHttp && host in LOOPBACK_HOSTS
                    else -> false
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
