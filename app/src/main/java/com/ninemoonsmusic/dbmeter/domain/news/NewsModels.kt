package com.ninemoonsmusic.dbmeter.domain.news

enum class NewsCategory(val displayName: String) {
    GLOBAL_NOISE_POLLUTION("Global Noise Pollution"),
    ENVIRONMENTAL_SOUND("Environmental Sound"),
    ACOUSTIC_RESEARCH("Acoustic Research"),
    SOUND_TECHNOLOGY("Sound Technology"),
    AUDIO_INNOVATION("Audio Innovation"),
    PUBLIC_HEALTH_EXPOSURE("Public Health & Noise Exposure"),
    GOVERNMENT_REPORTS("Government Environmental Reports")
}

data class NewsSource(
    val id: String,
    val name: String,
    val organization: String,
    val feedUrl: String,
    val siteUrl: String,
    val region: String? = null,
    val defaultCategory: NewsCategory,
    val requiresTopicFilter: Boolean = false
)

data class NewsArticle(
    val id: String,
    val headline: String,
    val summary: String,
    val originalUrl: String,
    val canonicalUrl: String,
    val sourceId: String,
    val sourceName: String,
    val region: String? = null,
    val publishedAtMs: Long,
    val publishedDateLabel: String,
    val category: NewsCategory,
    val thumbnailUrl: String? = null,
    val lastFetchedMs: Long
)

data class NewsFetchOutcome(
    val articles: List<NewsArticle>,
    val succeededSources: Int,
    val failedSources: Int,
    val fetchedAtMs: Long
)
