package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.news.NewsCacheManager
import com.ninemoonsmusic.dbmeter.data.news.RssFeedParser
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import com.ninemoonsmusic.dbmeter.domain.news.NewsSource
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SoundNewsTest {

    private val researchSource = NewsSource(
        id = "test_acoustics",
        name = "Test Acoustics",
        organization = "Acoustics Lab",
        feedUrl = "https://example.org/rss.xml",
        siteUrl = "https://example.org",
        region = "Global",
        defaultCategory = NewsCategory.ACOUSTIC_RESEARCH,
        requiresTopicFilter = false
    )

    private val broadAgencySource = NewsSource(
        id = "test_agency",
        name = "Health Agency",
        organization = "WHO",
        feedUrl = "https://example.org/agency.xml",
        siteUrl = "https://example.org",
        region = "Europe",
        defaultCategory = NewsCategory.GOVERNMENT_REPORTS,
        requiresTopicFilter = true
    )

    @Test
    fun parseValidRssAndSanitizeHtmlAndDeduplicateCanonicalUrls() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Acoustics Feed</title>
                <item>
                  <title>Urban Noise Pollution Study &amp; Traffic Limits</title>
                  <link>https://example.org/articles/noise-study?utm_source=rss&amp;utm_medium=feed</link>
                  <description>&lt;p&gt;New &lt;b&gt;urban noise&lt;/b&gt; limits cut nighttime decibel peaks.&lt;/p&gt;&lt;script&gt;alert(1)&lt;/script&gt;</description>
                  <pubDate>Tue, 08 Dec 2026 10:00:00 +0000</pubDate>
                </item>
                <item>
                  <title>Urban Noise Pollution Study &amp; Traffic Limits</title>
                  <link>https://example.org/articles/noise-study/</link>
                  <description>Duplicate link with trailing slash.</description>
                  <pubDate>Tue, 08 Dec 2026 10:00:00 +0000</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val result = RssFeedParser.parse(xml, researchSource, fetchedAtMs = 1_700_000_000_000L)
        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(1, items.size)
        val first = items.first()
        assertEquals("Urban Noise Pollution Study & Traffic Limits", first.headline)
        assertFalse(first.summary.contains("<script"))
        assertFalse(first.summary.contains("<b>"))
        assertEquals("https://example.org/articles/noise-study", first.canonicalUrl)
        assertEquals(NewsCategory.GLOBAL_NOISE_POLLUTION, first.category)
        assertTrue(first.publishedAtMs > 0L)
    }

    @Test
    fun parseValidAtomAndHandleMissingOptionalFieldsAndBadDates() {
        val atom = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Audio Research Atom</title>
              <entry>
                <title>Next-Gen Ultrasonic Beamforming Acoustic Sensor</title>
                <link rel="alternate" href="https://example.org/mems-mic" />
                <updated>not-a-valid-date</updated>
              </entry>
              <entry>
                <title></title>
                <link href="https://example.org/missing-title" />
              </entry>
              <entry>
                <title>Invalid URL Link Entry</title>
                <link href="javascript:alert(1)" />
              </entry>
            </feed>
        """.trimIndent()

        val result = RssFeedParser.parse(atom, researchSource, fetchedAtMs = 1_700_000_000_000L)
        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals(0L, item.publishedAtMs)
        assertEquals("Recent", item.publishedDateLabel)
        assertTrue(item.summary.contains("Open the original source article"))
        assertEquals(NewsCategory.SOUND_TECHNOLOGY, item.category)
    }

    @Test
    fun parseMalformedAndEmptyXml_failsSafelyWithoutCrashing() {
        val malformed = RssFeedParser.parse("<rss><channel><item><title>Broken", researchSource)
        assertTrue(malformed.isFailure)

        val empty = RssFeedParser.parse("   ", researchSource)
        assertTrue(empty.isSuccess)
        assertTrue(empty.getOrThrow().isEmpty())
    }

    @Test
    fun parseXxePayloadAndUnsafeUrls_areBlocked() {
        val xxe = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [
              <!ENTITY xxe SYSTEM "file:///etc/passwd">
            ]>
            <rss version="2.0"><channel>
              <item>
                <title>Acoustic Research &xxe;</title>
                <link>https://example.org/noise-study</link>
                <description>Noise pollution analysis.</description>
              </item>
            </channel></rss>
        """.trimIndent()
        assertTrue(RssFeedParser.parse(xxe, researchSource).isFailure)

        assertTrue(RssFeedParser.isSafePublicHttpsUrl("https://cdn.example.org/image.png"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("http://cdn.example.org/image.png"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://localhost/img.png"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://127.0.0.1/img.png"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://169.254.169.254/latest/meta-data/"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://192.168.1.1/admin.png"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://10.0.0.1/internal.png"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://172.16.0.1/internal.png"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://user:pass@example.org/img.png"))
        assertFalse(RssFeedParser.isHttpUrlSafeCheckFallback("file:///etc/passwd"))
    }

    private fun RssFeedParser.isHttpUrlSafeCheckFallback(url: String): Boolean = isValidHttpUrl(url)

    @Test
    fun broadAgencyFilter_excludesOffTopicAndTruncatesLongSummaries() {
        val longDesc = "Acoustic exposure and hearing protection research ".repeat(15)
        val xml = """
            <rss version="2.0"><channel>
              <item>
                <title>Tax Policy Update Unrelated Story</title>
                <link>https://example.org/tax</link>
                <description>Annual financial tax updates.</description>
              </item>
              <item>
                <title>Occupational Hearing Loss Directive Report</title>
                <link>https://example.org/hearing-directive</link>
                <description>$longDesc</description>
              </item>
            </channel></rss>
        """.trimIndent()

        val items = RssFeedParser.parse(xml, broadAgencySource).getOrThrow()
        assertEquals(1, items.size)
        assertEquals("Occupational Hearing Loss Directive Report", items.first().headline)
        assertTrue(items.first().summary.length <= 240)
        assertTrue(items.first().summary.endsWith("…"))
    }

    @Test
    fun relevanceFilter_rejectsGeneralMusicPromotionAndKeepsAcousticResearch() {
        assertFalse(
            RssFeedParser.isRelevantSoundResearchStory(
                "Books, Music and the Old Man on the Porch",
                "I don't need any more data points in my life; I just want a menu."
            )
        )
        assertFalse(
            RssFeedParser.isRelevantSoundResearchStory(
                "Live Music Society Announces 2026 Small Venue Grant Recipients",
                "The organization will distribute grants to independent music venues."
            )
        )
        assertFalse(
            RssFeedParser.isRelevantSoundResearchStory(
                "L-Acoustics Moves into Nissan Stadium",
                "An audio company installs a new loudspeaker system at a sports venue."
            )
        )
        assertTrue(
            RssFeedParser.isRelevantSoundResearchStory(
                "Finding answers through the noise: Analyzing the hum of data centers",
                "Researchers analyze industrial noise and measure sound levels around data centers."
            )
        )
    }

    @Test
    fun categoryClassifier_usesWordBoundariesSoYearDoesNotBecomeHearingNews() {
        val category = RssFeedParser.classifyCategory(
            headline = "Live Music Society Announces Venue Grant Recipients",
            summary = "Recipients are selected each year for independent music venues.",
            fallback = NewsCategory.AUDIO_INNOVATION
        )
        assertEquals(NewsCategory.AUDIO_INNOVATION, category)
        assertEquals(
            NewsCategory.PUBLIC_HEALTH_EXPOSURE,
            RssFeedParser.classifyCategory(
                headline = "Hearing loss research examines long-term exposure",
                summary = "A study compares reported noise exposure.",
                fallback = NewsCategory.ACOUSTIC_RESEARCH
            )
        )
    }

    @Test
    fun newsCacheManager_persistsReadsExpiryAndCorruptRecovery() {
        val tempDir = Files.createTempDirectory("news_cache_test").toFile()
        val cacheFile = File(tempDir, "news_cache.json")
        val manager = NewsCacheManager(cacheFile, cacheTtlMs = 1000L)

        val xml = """
            <rss version="2.0"><channel><item>
              <title>Acoustic Ocean Monitoring Progress</title>
              <link>https://example.org/ocean-sound</link>
              <description>Marine soundscape telemetry helps protect whales.</description>
              <pubDate>2026-12-08</pubDate>
            </item></channel></rss>
        """.trimIndent()
        val parsed = RssFeedParser.parse(xml, researchSource, fetchedAtMs = 5000L).getOrThrow()
        manager.writeCache(parsed, updatedAtMs = 5000L)

        val fresh = manager.readCache(nowMs = 5500L)
        assertNotNull(fresh)
        assertFalse(fresh!!.isExpired)
        assertEquals(1, fresh.articles.size)
        assertEquals(NewsCategory.ENVIRONMENTAL_SOUND, fresh.articles.first().category)

        val expired = manager.readCache(nowMs = 7000L)
        assertNotNull(expired)
        assertTrue(expired!!.isExpired)

        cacheFile.writeText("{not-valid-json")
        assertNull(manager.readCache(nowMs = 7500L))
        tempDir.deleteRecursively()
    }

    @Test
    fun sourceRegistry_usesHttpsOnlyAndExcludesAntiBotNatureEndpoint() {
        val sources = com.ninemoonsmusic.dbmeter.data.news.SoundNewsSourceRegistry.verifiedSources
        assertTrue("Expected at least 8 verified RSS sources", sources.size >= 8)
        assertTrue(sources.all { it.feedUrl.startsWith("https://") })
        assertTrue(sources.none { it.id == "nature_acoustics" })
    }
}
