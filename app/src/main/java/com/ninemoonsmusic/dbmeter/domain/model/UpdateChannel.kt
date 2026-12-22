package com.ninemoonsmusic.dbmeter.domain.model

enum class UpdateChannel(val apiName: String, val displayName: String) {
    RELEASE("Release", "Release — Stable"),
    BETA("Beta", "Beta — Early Access");

    val isPrerelease: Boolean
        get() = this == BETA

    val shortBadgeLabel: String
        get() = when (this) {
            RELEASE -> "Stable"
            BETA -> "Beta"
        }

    val installedBadgeLabel: String
        get() = when (this) {
            RELEASE -> "Stable Release"
            BETA -> "Beta Prerelease"
        }

    val activeBadgeText: String
        get() = when (this) {
            RELEASE -> "RELEASE ACTIVE"
            BETA -> "BETA ACTIVE"
        }

    val switchActionLabel: String
        get() = when (this) {
            RELEASE -> "Switch to Beta"
            BETA -> "Switch to Release"
        }

    val destinationChannel: UpdateChannel
        get() = when (this) {
            RELEASE -> BETA
            BETA -> RELEASE
        }

    fun allowsReleaseChannel(releaseChannelName: String?): Boolean {
        val isPrerelease = releaseChannelName.equals("Beta", ignoreCase = true) ||
            releaseChannelName.equals("Prerelease", ignoreCase = true)
        return when (this) {
            RELEASE -> !isPrerelease
            BETA -> true
        }
    }

    companion object {
        fun fromApiName(value: String?): UpdateChannel =
            entries.firstOrNull { it.apiName.equals(value?.trim(), ignoreCase = true) } ?: RELEASE

        fun fromGitHubPrerelease(isPrerelease: Boolean): UpdateChannel =
            if (isPrerelease) BETA else RELEASE
    }
}
