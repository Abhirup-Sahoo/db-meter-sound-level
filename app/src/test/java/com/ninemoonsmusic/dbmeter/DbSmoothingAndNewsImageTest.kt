package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.news.RssFeedParser
import com.ninemoonsmusic.dbmeter.domain.model.DbDisplaySmoother
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import com.ninemoonsmusic.dbmeter.domain.news.NewsSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DbSmoothingAndNewsImageTest {

    private val testSource = NewsSource(
        id = "test_src",
        name = "Test Acoustics",
        organization = "Lab",
        feedUrl = "https://example.org/rss.xml",
        siteUrl = "https://example.org",
        region = "Global",
        defaultCategory = NewsCategory.ACOUSTIC_RESEARCH,
        requiresTopicFilter = false
    )

    @Test
    fun dbDisplaySmoother_initializesImmediatelyWithoutRampFromZero() {
        val smoother = DbDisplaySmoother(attackTauMs = 110.0, releaseTauMs = 240.0)
        val first = smoother.update(targetDb = 62.4f, timestampMs = 1000L, reducedMotion = false)
        assertNotNull(first)
        assertEquals(62.4f, first!!, 1e-4f)
    }

    @Test
    fun dbDisplaySmoother_attacksFasterThanReleasesAndResetsWhenIdle() {
        val attackSmoother = DbDisplaySmoother(attackTauMs = 110.0, releaseTauMs = 240.0)
        attackSmoother.update(50f, 1000L)
        val afterAttack = attackSmoother.update(70f, 1100L)!!

        val releaseSmoother = DbDisplaySmoother(attackTauMs = 110.0, releaseTauMs = 240.0)
        releaseSmoother.update(70f, 1000L)
        val afterRelease = releaseSmoother.update(50f, 1100L)!!

        val attackDelta = afterAttack - 50f
        val releaseDelta = 70f - afterRelease
        assertTrue("Expected faster attack than release ($attackDelta vs $releaseDelta)", attackDelta > releaseDelta)
        assertTrue(afterAttack in 50f..70f)
        assertTrue(afterRelease in 50f..70f)

        assertNull(attackSmoother.update(null, 1200L))
        assertNull(attackSmoother.displayedDb)
        assertNull(releaseSmoother.update(0f, 1200L))
        assertNull(releaseSmoother.displayedDb)
    }

    @Test
    fun dbDisplaySmoother_respectsReducedMotion() {
        val smoother = DbDisplaySmoother()
        smoother.update(45f, 1000L, reducedMotion = true)
        assertEquals(85f, smoother.update(85f, 1050L, reducedMotion = true)!!, 1e-4f)
    }

    @Test
    fun rssParser_extractsEmbeddedImgRelativeUrlAndAtomEnclosure() {
        val rss = """
            <rss version="2.0"><channel>
              <item>
                <title>Urban Noise Pollution Mapping Study</title>
                <link>https://news.example.org/2026/noise-map</link>
                <description>&lt;p&gt;&lt;img src="/images/noise-hero.jpg" alt="map"&gt; Acoustic research update.&lt;/p&gt;</description>
                <pubDate>Mon, 28 Dec 2026 09:00:00 +0000</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val parsed = RssFeedParser.parse(rss, testSource).getOrThrow()
        assertEquals(1, parsed.size)
        assertEquals("https://news.example.org/images/noise-hero.jpg", parsed.first().thumbnailUrl)

        val atom = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Marine Soundscape Sensor Array</title>
                <link rel="alternate" href="https://ocean.example.org/story" />
                <link rel="enclosure" type="image/jpeg" href="https://ocean.example.org/photo.jpg" />
                <summary>Acoustic monitoring in deep ocean trenches.</summary>
              </entry>
            </feed>
        """.trimIndent()
        val atomParsed = RssFeedParser.parse(atom, testSource).getOrThrow()
        assertEquals(1, atomParsed.size)
        assertEquals("https://ocean.example.org/photo.jpg", atomParsed.first().thumbnailUrl)
    }

    @Test
    fun ogImageExtraction_handlesStandardReversedRelativeAndRejectsPrivateUrls() {
        val html1 = """<html><head><meta property="og:image" content="/assets/hero.webp"></head></html>"""
        assertEquals("https://example.org/assets/hero.webp", RssFeedParser.extractOgImageUrl(html1, "https://example.org/news/1"))

        val html2 = """<html><head><meta content="https://cdn.example.org/pic.jpg" name="twitter:image"></head></html>"""
        assertEquals("https://cdn.example.org/pic.jpg", RssFeedParser.extractOgImageUrl(html2, "https://example.org/news/1"))

        val privateHtml = """<html><head><meta property="og:image" content="https://192.168.1.5/secret.png"></head></html>"""
        assertNull(RssFeedParser.extractOgImageUrl(privateHtml, "https://example.org/news/1"))

        assertNull(RssFeedParser.resolveSafeImageUrl("javascript:alert(1)", "https://example.org/"))
        assertFalse(RssFeedParser.isSafePublicHttpsUrl("https://127.0.0.1/a.png"))
    }

    @Test
    fun dbDisplaySmoother_convergesOnStableSoundAndHandlesRapidChanges() {
        val smoother = DbDisplaySmoother(attackTauMs = 110.0, releaseTauMs = 240.0)
        smoother.update(40f, 0L)
        var t = 0L
        var value = 40f
        // Rapid jump to 82 dB across 16ms frame ticks
        repeat(60) {
            t += 16L
            value = smoother.update(82f, t)!!
        }
        assertEquals(82f, value, 0.1f)

        // Rapid alternating bursts remain bounded and finite
        var burst = value
        listOf(55f, 92f, 48f, 88f, 60f).forEach { target ->
            t += 32L
            burst = smoother.update(target, t)!!
            assertTrue(burst.isFinite() && burst in 40f..95f)
        }
    }

    @Test
    fun rssParser_doesNotMisclassifyResearchReportAsGovernmentAndSkipsGenericLogo() {
        val category = RssFeedParser.classifyCategory(
            headline = "The mysterious hum heard around the world may finally have an explanation",
            summary = "New acoustic report investigates low-frequency vibration findings from researchers.",
            fallback = NewsCategory.PUBLIC_HEALTH_EXPOSURE
        )
        assertEquals(NewsCategory.PUBLIC_HEALTH_EXPOSURE, category)

        val govCategory = RssFeedParser.classifyCategory(
            headline = "New EEA directive updates urban noise guideline",
            summary = "Policy assessment for city traffic noise.",
            fallback = NewsCategory.ACOUSTIC_RESEARCH
        )
        assertEquals(NewsCategory.GLOBAL_NOISE_POLLUTION, govCategory)

        val rss = """
            <rss version="2.0"><channel>
              <item>
                <title>Noise Exposure Hearing Study</title>
                <link>https://tools.cdc.gov/media/123</link>
                <enclosure url="https://www.cdc.gov/media/images/releases/iconic-images/cdc-logo.jpg" type="image/jpeg" />
                <description>&lt;p&gt;&lt;img src="https://www.cdc.gov/media/images/cdc-logo.jpg"&gt; Research on occupational noise exposure.&lt;/p&gt;</description>
              </item>
            </channel></rss>
        """.trimIndent()
        val parsed = RssFeedParser.parse(rss, testSource).getOrThrow()
        assertEquals(1, parsed.size)
        assertNull(parsed.first().thumbnailUrl)
    }
}
