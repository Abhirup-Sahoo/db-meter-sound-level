package com.ninemoonsmusic.dbmeter.data.update

import com.ninemoonsmusic.dbmeter.domain.model.UpdateChannel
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

enum class UpdateEligibility {
    UPDATE_AVAILABLE,
    ALREADY_UP_TO_DATE,
    BLOCK_DOWNGRADE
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
     * Checks if this remote release is newer than the locally installed build
     * from PackageManager (`currentVersionCode`).
     */
    fun isNewerThan(currentVersionCode: Int, @Suppress("UNUSED_PARAMETER") currentVersionName: String? = null): Boolean {
        if (versionCode <= 0) return false
        return evaluateEligibility(currentVersionCode.toLong(), versionCode.toLong()) == UpdateEligibility.UPDATE_AVAILABLE
    }

    companion object {
        private val EXPLICIT_VERSION_CODE_BODY_REGEX =
            Regex("""(?:version\s*code|build)\s*[:=#-]?\s*(\d{1,6})""", RegexOption.IGNORE_CASE)
        private val TAG_BUILD_SUFFIX_REGEX = Regex("""\+(\d{1,6})\b""")
        private val SHA256_TAGGED_REGEX =
            Regex("""sha-?256\s*[:=]\s*([a-fA-F0-9]{64})""", RegexOption.IGNORE_CASE)
        private val SHA256_STAND_ALONE_REGEX = Regex("""\b([a-fA-F0-9]{64})\b""")
        private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)]\(([^)]+)\)""")
        private val INLINE_BOLD_UNDERSCORE_REGEX = Regex("""(\*\*|__)""")
        private val INLINE_CODE_REGEX = Regex("""`+""")
        private val LEADING_BULLET_REGEX = Regex("""^\s*(?:[-*•]+|\d+[.)])\s+""")

        private val METADATA_LINE_PREFIXES = listOf(
            "version name",
            "version code",
            "package name",
            "release channel",
            "minimum sdk",
            "min sdk",
            "target sdk",
            "release apk",
            "apk size",
            "apk file",
            "sha-256",
            "sha256",
            "signing certificate"
        )

        /**
         * Authoritative numeric build comparison (`candidateVersionCode > installedVersionCode`).
         * Never compares version strings lexicographically or trusts BuildConfig over PackageManager.
         */
        fun evaluateEligibility(installedVersionCode: Long, candidateVersionCode: Long): UpdateEligibility {
            return when {
                candidateVersionCode <= 0L -> UpdateEligibility.BLOCK_DOWNGRADE
                candidateVersionCode > installedVersionCode -> UpdateEligibility.UPDATE_AVAILABLE
                candidateVersionCode == installedVersionCode -> UpdateEligibility.ALREADY_UP_TO_DATE
                else -> UpdateEligibility.BLOCK_DOWNGRADE
            }
        }

        /**
         * Cleans Markdown markers (`**`, `__`, `` ` ``, headings, links) and escaped sequences
         * into plain readable text safe for Compose UI rendering.
         */
        fun sanitizeReleaseNoteText(raw: String): String {
            var text = raw.trim()
            if (text.isBlank()) return ""
            text = text
                .replace("\\r\\n", " ")
                .replace("\\n", " ")
                .replace("\\\"", "\"")
            text = MARKDOWN_LINK_REGEX.replace(text, "$1")
            text = LEADING_BULLET_REGEX.replace(text, "")
            text = INLINE_BOLD_UNDERSCORE_REGEX.replace(text, "")
            text = INLINE_CODE_REGEX.replace(text, "")
            text = text.replace(Regex("""^\s*#+\s*"""), "")
            text = text.replace(Regex("""^\s*>\s*"""), "")
            // Strip stray single italic asterisks wrapping words (`*word*`)
            text = text.replace(Regex("""\*([^*\n]+)\*"""), "$1")
            return text.replace(Regex("""\s{2,}"""), " ").trim()
        }

        /**
         * Parses structured release notes from GitHub Markdown bodies without exposing
         * raw Markdown formatting, metadata headers (`Version Name`, `SHA-256`), or raw JSON.
         */
        fun parseReleaseNotes(body: String): Triple<List<String>, List<String>, List<String>> {
            if (body.isBlank()) return Triple(emptyList(), emptyList(), emptyList())
            val trimmed = body.trim()
            if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                return Triple(emptyList(), emptyList(), emptyList())
            }

            val newItems = mutableListOf<String>()
            val improvedItems = mutableListOf<String>()
            val fixedItems = mutableListOf<String>()
            var activeBucket: MutableList<String>? = null

            body.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isBlank()) return@forEach

                // Skip top-level markdown title or horizontal rule lines
                if (line.startsWith("# ") || line == "---" || line == "***") return@forEach

                val cleanHeaderCandidate = sanitizeReleaseNoteText(line)
                    .trimEnd(':')
                    .lowercase(Locale.ROOT)

                when {
                    cleanHeaderCandidate in setOf("new", "added", "whats new", "what's new", "features", "highlights") ||
                        cleanHeaderCandidate.startsWith("added ") || cleanHeaderCandidate.startsWith("new ") -> {
                        activeBucket = newItems
                        return@forEach
                    }
                    cleanHeaderCandidate in setOf("improved", "changed", "enhancements", "performance") ||
                        cleanHeaderCandidate.startsWith("improved ") || cleanHeaderCandidate.startsWith("changed ") -> {
                        activeBucket = improvedItems
                        return@forEach
                    }
                    cleanHeaderCandidate in setOf("fixed", "bug fixes", "bugs", "security", "fixes") ||
                        cleanHeaderCandidate.startsWith("fixed ") || cleanHeaderCandidate.startsWith("security ") -> {
                        activeBucket = fixedItems
                        return@forEach
                    }
                }

                val sanitized = sanitizeReleaseNoteText(line)
                if (sanitized.isBlank()) return@forEach
                val lower = sanitized.lowercase(Locale.ROOT)

                // Never surface header metadata (`Version Name:`, `Version Code:`, `SHA-256:`, etc.) as changelog bullets
                if (METADATA_LINE_PREFIXES.any { prefix -> lower.startsWith("$prefix:") || lower.startsWith("$prefix ") }) {
                    return@forEach
                }
                if (SHA256_STAND_ALONE_REGEX.matches(sanitized)) return@forEach
                // Guard against leaked JSON key lines inside malformed manifests
                if (sanitized.startsWith("\"") && sanitized.contains("\":")) return@forEach

                if (activeBucket != null) {
                    activeBucket?.add(sanitized)
                } else if (line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ")) {
                    newItems.add(sanitized)
                }
            }
            return Triple(newItems, improvedItems, fixedItems)
        }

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
                            sanitizeReleaseNoteText(arr.optString(i, "")).takeIf { it.isNotBlank() }?.let(changelogNew::add)
                        }
                    }
                    changelogObj.optJSONArray("improved")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            sanitizeReleaseNoteText(arr.optString(i, "")).takeIf { it.isNotBlank() }?.let(changelogImproved::add)
                        }
                    }
                    changelogObj.optJSONArray("fixed")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            sanitizeReleaseNoteText(arr.optString(i, "")).takeIf { it.isNotBlank() }?.let(changelogFixed::add)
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

            val allowPrereleases = releaseChannel.equals("Beta", ignoreCase = true)

            val compatibleWithApk = mutableListOf<Pair<SemanticVersion, AppUpdateInfo>>()
            var highestSeenWithoutApk: SemanticVersion? = null
            var anyCandidateForChannel = false

            for (i in 0 until array.length()) {
                val rel = array.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue

                // GitHub's release API supplies this field. Require it so a missing or malformed
                // flag can never let an unclassified prerelease leak into the stable channel.
                if (!rel.has("prerelease")) continue
                val isPrerelease = rel.optBoolean("prerelease", true)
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
                    versionCode = explicitCode ?: 0,
                    versionName = versionNameClean,
                    releaseChannel = UpdateChannel.fromGitHubPrerelease(isPrerelease).apiName,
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

            // Pick highest release by versionCode first when explicit, then semantic version
            val best = compatibleWithApk.maxWithOrNull { a, b ->
                val vcCmp = a.second.versionCode.compareTo(b.second.versionCode)
                if (vcCmp != 0) vcCmp else a.first.compareTo(b.first)
            }!!

            val bestInfo = best.second
            if (!allowPrereleases && bestInfo.hasExplicitVersionCode &&
                bestInfo.versionCode < currentVersionCode
            ) {
                return GitHubReleasesParseResult.NoCompatibleRelease(
                    "The latest stable release is Build ${bestInfo.versionCode}, below your installed Build $currentVersionCode. Android blocks APK downgrades. To return to stable now, export or back up your data, uninstall this app, then install the stable APK; uninstalling clears app data. Otherwise, wait for a stable build at least as new as the one installed."
                )
            }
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
    }
}
