package com.ninemoonsmusic.dbmeter.data.news

import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import com.ninemoonsmusic.dbmeter.domain.news.NewsSource

/**
 * Curated registry of verified, publicly accessible RSS/Atom acoustic, environmental noise,
 * audio technology, and public-health news endpoints.
 *
 * Every URL in this registry requires zero API keys and respects source copyright by storing
 * headlines, metadata, and brief summaries only alongside direct attribution links.
 */
object SoundNewsSourceRegistry {

    val verifiedSources: List<NewsSource> = listOf(
        NewsSource(
            id = "sciencedaily_acoustics",
            name = "ScienceDaily Acoustics",
            organization = "ScienceDaily",
            feedUrl = "https://www.sciencedaily.com/rss/matter_energy/acoustics.xml",
            siteUrl = "https://www.sciencedaily.com/news/matter_energy/acoustics/",
            region = "Global",
            defaultCategory = NewsCategory.ACOUSTIC_RESEARCH,
            requiresTopicFilter = false
        ),
        NewsSource(
            id = "sciencedaily_hearing",
            name = "ScienceDaily Hearing & Exposure",
            organization = "ScienceDaily",
            feedUrl = "https://www.sciencedaily.com/rss/health_medicine/hearing_loss.xml",
            siteUrl = "https://www.sciencedaily.com/news/health_medicine/hearing_loss/",
            region = "Global",
            defaultCategory = NewsCategory.PUBLIC_HEALTH_EXPOSURE,
            requiresTopicFilter = false
        ),
        NewsSource(
            id = "physorg_acoustics",
            name = "Phys.org Acoustics",
            organization = "Science X / Phys.org",
            feedUrl = "https://phys.org/rss-feed/physics-news/acoustics/",
            siteUrl = "https://phys.org/physics-news/acoustics/",
            region = "Global",
            defaultCategory = NewsCategory.ACOUSTIC_RESEARCH,
            requiresTopicFilter = true
        ),
        NewsSource(
            id = "acoustics_today",
            name = "Acoustics Today",
            organization = "Acoustical Society of America",
            feedUrl = "https://acousticstoday.org/feed/",
            siteUrl = "https://acousticstoday.org/",
            region = "Global",
            defaultCategory = NewsCategory.ENVIRONMENTAL_SOUND,
            requiresTopicFilter = false
        ),
        NewsSource(
            id = "asa_news",
            name = "Acoustical Society of America",
            organization = "Acoustical Society of America",
            feedUrl = "https://acousticalsociety.org/feed/",
            siteUrl = "https://acousticalsociety.org/",
            region = "United States / Global",
            defaultCategory = NewsCategory.SOUND_TECHNOLOGY,
            requiresTopicFilter = false
        ),
        NewsSource(
            id = "nature_acoustics",
            name = "Nature Acoustics",
            organization = "Nature Portfolio",
            feedUrl = "https://www.nature.com/subjects/acoustics.rss",
            siteUrl = "https://www.nature.com/subjects/acoustics",
            region = "Global",
            defaultCategory = NewsCategory.ACOUSTIC_RESEARCH,
            requiresTopicFilter = false
        ),
        NewsSource(
            id = "mix_online",
            name = "Mix Audio Technology",
            organization = "Mix",
            feedUrl = "https://www.mixonline.com/feed",
            siteUrl = "https://www.mixonline.com/",
            region = "Global",
            defaultCategory = NewsCategory.AUDIO_INNOVATION,
            requiresTopicFilter = false
        ),
        NewsSource(
            id = "eea_news",
            name = "European Environment Agency",
            organization = "European Environment Agency",
            feedUrl = "https://www.eea.europa.eu/en/newsroom/news/rss.xml",
            siteUrl = "https://www.eea.europa.eu/en/topics/in-depth/noise",
            region = "Europe",
            defaultCategory = NewsCategory.GOVERNMENT_REPORTS,
            requiresTopicFilter = true
        ),
        NewsSource(
            id = "who_news",
            name = "World Health Organization",
            organization = "WHO",
            feedUrl = "https://www.who.int/rss-feeds/news-english.xml",
            siteUrl = "https://www.who.int/news",
            region = "Global",
            defaultCategory = NewsCategory.PUBLIC_HEALTH_EXPOSURE,
            requiresTopicFilter = true
        ),
        NewsSource(
            id = "cdc_public_health",
            name = "CDC Public Health Releases",
            organization = "Centers for Disease Control and Prevention",
            feedUrl = "https://tools.cdc.gov/api/v2/resources/media/132608.rss",
            siteUrl = "https://www.cdc.gov/niosh/topics/noise/",
            region = "United States",
            defaultCategory = NewsCategory.GOVERNMENT_REPORTS,
            requiresTopicFilter = true
        )
    )
}
