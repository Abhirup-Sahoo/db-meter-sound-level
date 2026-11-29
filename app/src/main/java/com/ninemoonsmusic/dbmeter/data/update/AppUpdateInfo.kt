package com.ninemoonsmusic.dbmeter.data.update

import org.json.JSONObject

/**
 * Data model representing remote application release metadata.
 */
data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseChannel: String = "Beta",
    val releaseDate: String = "",
    val downloadUrl: String = "",
    val releasePageUrl: String = "",
    val apkSizeMb: Double = 0.0,
    val isMandatory: Boolean = false,
    val minSdk: Int = 24,
    val changelogNew: List<String> = emptyList(),
    val changelogImproved: List<String> = emptyList(),
    val changelogFixed: List<String> = emptyList()
) {
    /**
     * Checks if this remote release is newer than the locally installed version code.
     */
    fun isNewerThan(currentVersionCode: Int): Boolean {
        return versionCode > currentVersionCode
    }

    companion object {
        fun fromJson(jsonStr: String): AppUpdateInfo? {
            if (jsonStr.isBlank()) return null
            return try {
                val obj = JSONObject(jsonStr)
                if (!obj.has("versionCode") || !obj.has("versionName")) {
                    return null
                }

                val versionCode = obj.getInt("versionCode")
                val versionName = obj.getString("versionName")
                val releaseChannel = obj.optString("releaseChannel", "Beta")
                val releaseDate = obj.optString("releaseDate", "")
                val downloadUrl = obj.optString("downloadUrl", "")
                val releasePageUrl = obj.optString("releasePageUrl", "")
                val apkSizeMb = obj.optDouble("apkSizeMb", 0.0)
                val isMandatory = obj.optBoolean("isMandatory", false)
                val minSdk = obj.optInt("minSdk", 24)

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
                    changelogNew = changelogNew,
                    changelogImproved = changelogImproved,
                    changelogFixed = changelogFixed
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
