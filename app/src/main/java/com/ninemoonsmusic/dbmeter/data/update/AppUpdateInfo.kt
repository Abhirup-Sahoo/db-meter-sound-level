package com.ninemoonsmusic.dbmeter.data.update

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val prerelease: String = ""
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        if (prerelease.isEmpty() && other.prerelease.isEmpty()) return 0
        if (prerelease.isEmpty()) return 1 // Stable > prerelease
        if (other.prerelease.isEmpty()) return -1
        return prerelease.lowercase(Locale.ROOT).compareTo(other.prerelease.lowercase(Locale.ROOT))
    }

    companion object {
        private val SEMVER_REGEX = Regex("""(\d+)\.(\d+)(?:\.(\d+))?(?:-([a-zA-Z0-9.-]+))?""")

        fun parse(raw: String?): SemanticVersion? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            val match = SEMVER_REGEX.find(cleaned) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val prerelease = match.groupValues[4]
            return SemanticVersion(major, minor, patch, prerelease)
        }
    }
}

sealed class GitHubReleasesParseResult {
    data class UpdateAvailable(val updateInfo: AppUpdateInfo) : GitHubReleasesParseResult()
    data class UpToDate(val latestVersionName: String? = null) : GitHubReleasesParseResult()
    data class NoCompatibleRelease(val reason: String) : GitHubReleasesParseResult()
    data object InvalidJson : GitHubReleasesParseResult()
}

/**
 * Data model representing remote application release metadata.
 */
data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseChannel: String = "Release",
    val releaseDate: String = "",
    val downloadUrl: String = "",
    val releasePageUrl: String = "",
    val apkSizeMb: Double = 0.0,
    val isMandatory: Boolean = false,
    val minSdk: Int = 24,
    val expectedSha256: String? = null,
    val assetName: String = "",
    val hasExplicitVersionCode: Boolean = true,
    val changelogNew: List<String> = emptyList(),
    val changelogImproved: List<String> = emptyList(),
    val changelogFixed: List<String> = emptyList()
) {
    /**
     * Checks if this remote release is newer than the locally installed build.
     */
    fun isNewerThan(currentVersionCode: Int, currentVersionName: String? = null): Boolean {
        if (hasExplicitVersionCode && versionCode > 0) {
            if (versionCode != currentVersionCode) {
                return versionCode > currentVersionCode
            }
            return false
        }
        val remoteSem = SemanticVersion.parse(versionName)
        val localSem = SemanticVersion.parse(currentVersionName)
        if (remoteSem != null && localSem != null) {
            return remoteSem > localSem
        }
        return versionCode > currentVersionCode
    }

    companion object {
        private val EXPLICIT_VERSION_CODE_BODY_REGEX =
            Regex("""(?:version\s*code|build)\s*[:=#-]?\s*(\d{1,6})""", RegexOption.IGNORE_CASE)
        private val TAG_BUILD_SUFFIX_REGEX = Regex("""\+(\d{1,6})\b""")
        private val SHA256_TAGGED_REGEX =
            Regex("""sha-?256\s*[:=]\s*([a-fA-F0-9]{64})""", RegexOption.IGNORE_CASE)
        private val SHA256_STAND_ALONE_REGEX = Regex("""\b([a-fA-F0-9]{64})\b""")

        /**
         * Parses a legacy single-object JSON manifest (`update_info.json` compatibility).
         */
        fun fromJson(jsonStr: String): AppUpdateInfo? {
            if (jsonStr.isBlank()) return null
            return try {
                val obj = JSONObject(jsonStr)
                if (!obj.has("versionCode") || !obj.has("versionName")) {
                    return null
                }

                val versionCode = obj.getInt("versionCode")
                val versionName = obj.getString("versionName")
                if (versionCode <= 0 || SemanticVersion.parse(versionName) == null) {
                    return null
                }

                val releaseChannel = obj.optString("releaseChannel", "Beta")
                val releaseDate = obj.optString("releaseDate", "")
                val downloadUrl = obj.optString("downloadUrl", "")
                val releasePageUrl = obj.optString("releasePageUrl", "")
                val apkSizeMb = obj.optDouble("apkSizeMb", 0.0)
                val isMandatory = obj.optBoolean("isMandatory", false)
                val minSdk = obj.optInt("minSdk", 24)
                val expectedSha256 = obj.optString("sha256", "").takeIf { it.length == 64 }

                val changelogObj = obj.optJSONObject("changelog")
                val changelogNew = mutableListOf<String>()
                val changelogImproved = mutableListOf<String>()
                val changelogFixed = mutableListOf<String>()

                if (changelogObj != null) {
                    changelogObj.optJSONArray("new")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            changelogNew.add(arr.getString(i))
                        }
                    }
                    changelogObj.optJSONArray("improved")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            changelogImproved.add(arr.getString(i))
                        }
                    }
                    changelogObj.optJSONArray("fixed")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            changelogFixed.add(arr.getString(i))
                        }
                    }
                }

                AppUpdateInfo(
                    versionCode = versionCode,
                    versionName = versionName,
                    releaseChannel = releaseChannel,
                    releaseDate = releaseDate,
                    downloadUrl = downloadUrl,
                    releasePageUrl = releasePageUrl,
                    apkSizeMb = apkSizeMb,
                    isMandatory = isMandatory,
                    minSdk = minSdk,
                    expectedSha256 = expectedSha256,
                    hasExplicitVersionCode = true,
                    changelogNew = changelogNew,
                    changelogImproved = changelogImproved,
                    changelogFixed = changelogFixed
                )
            } catch (_: Exception) {
                null
            }
        }

        /**
         * Parses GitHub Releases API `/releases` JSON array and selects the highest compatible
         * non-draft release matching [releaseChannel] policy that provides a valid HTTPS APK asset.
         */
        fun fromGitHubReleasesJson(
            jsonStr: String,
            releaseChannel: String,
            currentVersionCode: Int,
            currentVersionName: String,
            allowLocalhostHttp: Boolean = false
        ): GitHubReleasesParseResult {
            val trimmed = jsonStr.trim()
            if (trimmed.isEmpty()) return GitHubReleasesParseResult.InvalidJson

            // Support legacy object payload cleanly for local test fixtures if not a JSON array
            if (trimmed.startsWith("{")) {
                val legacy = fromJson(trimmed) ?: return GitHubReleasesParseResult.InvalidJson
                if (legacy.downloadUrl.isNotBlank() &&
                    !AppUpdateService.isAllowedDownloadUrl(legacy.downloadUrl, allowLocalhostHttp)
                ) {
                    return GitHubReleasesParseResult.NoCompatibleRelease("Update download URL is not from an approved source.")
                }
                return if (legacy.isNewerThan(currentVersionCode, currentVersionName)) {
                    GitHubReleasesParseResult.UpdateAvailable(legacy)
                } else {
                    GitHubReleasesParseResult.UpToDate(legacy.versionName)
                }
            }

            val array = try {
                JSONArray(trimmed)
            } catch (_: Exception) {
                return GitHubReleasesParseResult.InvalidJson
            }

            if (array.length() == 0) {
                return GitHubReleasesParseResult.NoCompatibleRelease("No published releases available yet.")
            }

            val allowPrereleases = releaseChannel.equals("Beta", ignoreCase = true) ||
                releaseChannel.equals("Prerelease", ignoreCase = true)

            val compatibleWithApk = mutableListOf<Pair<SemanticVersion, AppUpdateInfo>>()
            var highestSeenWithoutApk: SemanticVersion? = null
            var anyCandidateForChannel = false

            for (i in 0 until array.length()) {
                val rel = array.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue

                val isPrerelease = rel.optBoolean("prerelease", false)
                if (isPrerelease && !allowPrereleases) {
                    continue
                }
                anyCandidateForChannel = true

                val tagName = rel.optString("tag_name", "")
                val releaseTitle = rel.optString("name", "")
                val semVer = SemanticVersion.parse(tagName) ?: SemanticVersion.parse(releaseTitle) ?: continue
                val body = rel.optString("body", "")

                val explicitCode = extractVersionCode(tagName, releaseTitle, body)
                val apkAsset = selectBestApkAsset(rel.optJSONArray("assets"), allowLocalhostHttp)
                if (apkAsset == null) {
                    if (highestSeenWithoutApk == null || semVer > highestSeenWithoutApk) {
                        highestSeenWithoutApk = semVer
                    }
                    continue
                }

                val versionNameClean = "${semVer.major}.${semVer.minor}.${semVer.patch}" +
                    if (semVer.prerelease.isNotEmpty()) "-${semVer.prerelease}" else ""
                val publishedAt = rel.optString("published_at", "").take(10)
                val htmlUrl = rel.optString("html_url", "")
                val sizeMb = apkAsset.sizeBytes.toDouble() / (1024.0 * 1024.0)
                val sha256 = extractSha256(body, apkAsset.name)
                val (newItems, improvedItems, fixedItems) = parseReleaseNotes(body)

                val info = AppUpdateInfo(
                    versionCode = explicitCode ?: (currentVersionCode + 1),
                    versionName = versionNameClean,
                    releaseChannel = if (isPrerelease) "Beta" else "Release",
                    releaseDate = publishedAt,
                    downloadUrl = apkAsset.downloadUrl,
                    releasePageUrl = htmlUrl,
                    apkSizeMb = sizeMb,
                    isMandatory = body.contains("[mandatory]", ignoreCase = true),
                    minSdk = 24,
                    expectedSha256 = sha256,
                    assetName = apkAsset.name,
                    hasExplicitVersionCode = explicitCode != null,
                    changelogNew = newItems,
                    changelogImproved = improvedItems,
                    changelogFixed = fixedItems
                )
                compatibleWithApk.add(semVer to info)
            }

            if (compatibleWithApk.isEmpty()) {
                val msg = when {
                    !anyCandidateForChannel -> "No compatible $releaseChannel update available."
                    highestSeenWithoutApk != null -> "No downloadable APK asset attached to published release."
                    else -> "No update available."
                }
                return GitHubReleasesParseResult.NoCompatibleRelease(msg)
            }

            // Pick highest version across compatible releases
            val best = compatibleWithApk.maxWithOrNull { a, b ->
                val cmp = a.first.compareTo(b.first)
                if (cmp != 0) cmp else a.second.versionCode.compareTo(b.second.versionCode)
            }!!

            val bestInfo = best.second
            return if (bestInfo.isNewerThan(currentVersionCode, currentVersionName)) {
                GitHubReleasesParseResult.UpdateAvailable(bestInfo)
            } else {
                GitHubReleasesParseResult.UpToDate(bestInfo.versionName)
            }
        }

        private data class ApkAsset(
            val name: String,
            val downloadUrl: String,
            val sizeBytes: Long
        )

        private fun selectBestApkAsset(assets: JSONArray?, allowLocalhostHttp: Boolean): ApkAsset? {
            if (assets == null || assets.length() == 0) return null
            val candidates = mutableListOf<ApkAsset>()
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val contentType = asset.optString("content_type", "")
                val url = asset.optString("browser_download_url", "")
                val size = asset.optLong("size", 0L)
                val isApk = name.endsWith(".apk", ignoreCase = true) ||
                    contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
                if (!isApk) continue
                if (!AppUpdateService.isAllowedDownloadUrl(url, allowLocalhostHttp)) continue
                candidates.add(ApkAsset(name, url, size))
            }
            // Prefer release APK over debug APK if both exist
            return candidates.firstOrNull { !it.name.contains("debug", ignoreCase = true) }
                ?: candidates.firstOrNull()
        }

        private fun extractVersionCode(tagName: String, releaseName: String, body: String): Int? {
            TAG_BUILD_SUFFIX_REGEX.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
            EXPLICIT_VERSION_CODE_BODY_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
            EXPLICIT_VERSION_CODE_BODY_REGEX.find(releaseName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
            return null
        }

        private fun extractSha256(body: String, assetName: String): String? {
            if (body.isBlank()) return null
            SHA256_TAGGED_REGEX.find(body)?.groupValues?.getOrNull(1)?.let {
                return it.lowercase(Locale.ROOT)
            }
            if (assetName.isNotBlank()) {
                val assetLine = body.lineSequence().firstOrNull { it.contains(assetName, ignoreCase = true) }
                if (assetLine != null) {
                    SHA256_STAND_ALONE_REGEX.find(assetLine)?.groupValues?.getOrNull(1)?.let {
                        return it.lowercase(Locale.ROOT)
                    }
                }
            }
            return null
        }

        private fun parseReleaseNotes(body: String): Triple<List<String>, List<String>, List<String>> {
            if (body.isBlank()) return Triple(emptyList(), emptyList(), emptyList())
            val newItems = mutableListOf<String>()
            val improvedItems = mutableListOf<String>()
            val fixedItems = mutableListOf<String>()
            var activeBucket = newItems

            body.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isBlank()) return@forEach
                val normalizedHeader = line.trimStart('#', '*', ' ').lowercase(Locale.ROOT)
                when {
                    normalizedHeader.startsWith("added") || normalizedHeader.startsWith("new") -> {
                        activeBucket = newItems
                        return@forEach
                    }
                    normalizedHeader.startsWith("improved") || normalizedHeader.startsWith("changed") -> {
                        activeBucket = improvedItems
                        return@forEach
                    }
                    normalizedHeader.startsWith("fixed") || normalizedHeader.startsWith("security") -> {
                        activeBucket = fixedItems
                        return@forEach
                    }
                }
                val cleaned = line.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()
                if (cleaned.isNotBlank() && !cleaned.startsWith("#") && !SHA256_STAND_ALONE_REGEX.matches(cleaned)) {
                    activeBucket.add(cleaned)
                }
            }
            return Triple(newItems, improvedItems, fixedItems)
        }
    }
}
