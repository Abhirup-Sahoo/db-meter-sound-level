package com.ninemoonsmusic.dbmeter.data.news

import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import com.ninemoonsmusic.dbmeter.domain.news.NewsSource
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.net.URI
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure JVM-testable RSS 2.0 / RDF / Atom parser with HTML sanitization, canonical URL
 * deduplication, safe date parsing, and acoustic/environmental topic filtering.
 */
object RssFeedParser {

    private const val MAX_SUMMARY_CHARS = 240
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val SCRIPT_STYLE_REGEX = Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val NUMERIC_ENTITY_REGEX = Regex("&#(\\d+);")
    private val HEX_ENTITY_REGEX = Regex("&#x([0-9a-fA-F]+);")

    private val DIRECT_SOUND_RESEARCH_TOPIC = Regex(
        "\\b(?:noise pollution|environmental noise|noise exposure|decibels?|dba|dbspl|hearing loss|hearing protection|tinnitus|audiology|auditory|cochlear|ultrasound|ultrasonic|infrasound|soundscape|ecoacoustic|sonar|sound pressure|occupational noise|traffic noise|aircraft noise)\\b",
        RegexOption.IGNORE_CASE
    )
    private val ACOUSTIC_TOPIC = Regex("\\bacoustics?\\b", RegexOption.IGNORE_CASE)
    private val NOISE_TOPIC = Regex("\\b(?:noise|hum|vibration)\\b", RegexOption.IGNORE_CASE)
    private val RESEARCH_CUE = Regex(
        "\\b(?:research|study|studies|scientists?|researchers?|measured|measuring|monitoring|analysis|analy[sz](?:e|es|ing|ed|is)|findings?|evidence|experiment|exposure|health|impact|reduction|reduce|mitigation|mapping|survey|data centers?|datacentres?|industrial|traffic|aircraft)\\b",
        RegexOption.IGNORE_CASE
    )
    private val NOISE_CATEGORY = Regex("\\b(?:noise pollution|urban noise|traffic noise|aircraft noise|city noise|quiet area)\\b")
    private val GOVERNMENT_CATEGORY = Regex("\\b(?:eea|who|cdc|niosh|epa|regulation|guideline|directive|assessment|policy|government report|annual report|briefing)\\b")
    private val HEALTH_CATEGORY = Regex("\\b(?:hearing|tinnitus|ear|auditory|cochlear|health exposure|decibel exposure)\\b")
    private val AUDIO_INNOVATION_CATEGORY = Regex("\\b(?:speaker|microphone|codec|dsp|spatial audio|headphones|mixing|immersive|console)\\b")
    private val SOUND_TECH_CATEGORY = Regex("\\b(?:sensor|sonar|metamaterial|transducer|beamforming|ultrasound|device|technology)\\b")
    private val ENVIRONMENT_CATEGORY = Regex("\\b(?:ocean|wildlife|ecoacoustic|birdsong|marine|environmental sound|soundscape)\\b")

    private val TRACKING_QUERY_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "mc_cid", "mc_eid", "ref"
    )

    private val DATE_FORMAT_PATTERNS = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "dd MMM yyyy HH:mm:ss Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd"
    )

    fun parse(
        xmlContent: String,
        source: NewsSource,
        fetchedAtMs: Long = System.currentTimeMillis()
    ): Result<List<NewsArticle>> {
        if (xmlContent.isBlank()) {
            return Result.success(emptyList())
        }
        return runCatching {
            val trimmed = xmlContent.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { isExpandEntityReferences = false }
            }
            val builder = factory.newDocumentBuilder()
            val document = builder.parse(ByteArrayInputStream(trimmed.toByteArray(Charsets.UTF_8)))
            val root = document.documentElement ?: return@runCatching emptyList()

            val parsed = mutableListOf<NewsArticle>()
            val seenKeys = HashSet<String>()

            when (root.localName?.lowercase(Locale.US) ?: root.tagName.lowercase(Locale.US)) {
                "feed" -> {
                    val entries = childElementsByLocalName(root, "entry")
                    for (entry in entries) {
                        parseAtomEntry(entry, source, fetchedAtMs)?.let { article ->
                            if (seenKeys.add(article.canonicalUrl)) {
                                parsed.add(article)
                            }
                        }
                    }
                }
                else -> {
                    val itemNodes = collectElementsByLocalName(root, "item")
                    for (item in itemNodes) {
                        parseRssItem(item, source, fetchedAtMs)?.let { article ->
                            if (seenKeys.add(article.canonicalUrl)) {
                                parsed.add(article)
                            }
                        }
                    }
                }
            }
            parsed
        }
    }

    private fun parseRssItem(
        item: Element,
        source: NewsSource,
        fetchedAtMs: Long
    ): NewsArticle? {
        val rawTitle = firstChildText(item, "title")
        val headline = sanitizeText(rawTitle, maxLength = 180)
        if (headline.isBlank()) return null

        val linkCandidate = firstChildText(item, "link").ifBlank {
            val guid = firstChildText(item, "guid")
            if (isValidHttpUrl(guid)) guid else ""
        }
        if (!isValidHttpUrl(linkCandidate)) return null

        val rawDesc = firstChildText(item, "description")
            .ifBlank { firstChildText(item, "encoded") }
        val cleanPreview = sanitizeText(rawDesc, maxLength = MAX_SUMMARY_CHARS)
            .takeIf { it.isNotBlank() && !it.equals(headline, ignoreCase = true) }
        val summary = cleanPreview ?: DEFAULT_PREVIEW_FALLBACK

        if (!isRelevantSoundResearchStory(headline, cleanPreview.orEmpty())) {
            return null
        }

        val rawDate = firstChildText(item, "pubDate")
            .ifBlank { firstChildText(item, "date") }
            .ifBlank { firstChildText(item, "published") }
        val publishedMs = parseTimestampMs(rawDate)
        val thumbnailUrl = extractRssThumbnail(item, baseUrl = linkCandidate, rawHtml = rawDesc)

        return buildArticle(
            headline = headline,
            summary = summary,
            classificationSummary = cleanPreview.orEmpty(),
            originalUrl = linkCandidate.trim(),
            source = source,
            publishedMs = publishedMs,
            thumbnailUrl = thumbnailUrl,
            fetchedAtMs = fetchedAtMs
        )
    }

    private fun parseAtomEntry(
        entry: Element,
        source: NewsSource,
        fetchedAtMs: Long
    ): NewsArticle? {
        val rawTitle = firstChildText(entry, "title")
        val headline = sanitizeText(rawTitle, maxLength = 180)
        if (headline.isBlank()) return null

        var linkUrl = ""
        val linkElements = childElementsByLocalName(entry, "link")
        for (linkEl in linkElements) {
            val rel = linkEl.getAttribute("rel").lowercase(Locale.US)
            val href = linkEl.getAttribute("href").trim()
            if (isValidHttpUrl(href) && (rel.isEmpty() || rel == "alternate")) {
                linkUrl = href
                break
            }
        }
        if (!isValidHttpUrl(linkUrl)) return null

        val rawSummary = firstChildText(entry, "summary")
            .ifBlank { firstChildText(entry, "content") }
        val cleanPreview = sanitizeText(rawSummary, maxLength = MAX_SUMMARY_CHARS)
            .takeIf { it.isNotBlank() && !it.equals(headline, ignoreCase = true) }
        val summary = cleanPreview ?: DEFAULT_PREVIEW_FALLBACK

        if (!isRelevantSoundResearchStory(headline, cleanPreview.orEmpty())) {
            return null
        }

        val rawDate = firstChildText(entry, "updated")
            .ifBlank { firstChildText(entry, "published") }
        val publishedMs = parseTimestampMs(rawDate)
        val thumbnailUrl = extractRssThumbnail(entry, baseUrl = linkUrl, rawHtml = rawSummary)

        return buildArticle(
            headline = headline,
            summary = summary,
            classificationSummary = cleanPreview.orEmpty(),
            originalUrl = linkUrl,
            source = source,
            publishedMs = publishedMs,
            thumbnailUrl = thumbnailUrl,
            fetchedAtMs = fetchedAtMs
        )
    }

    private fun buildArticle(
        headline: String,
        summary: String,
        classificationSummary: String = summary,
        originalUrl: String,
        source: NewsSource,
        publishedMs: Long,
        thumbnailUrl: String?,
        fetchedAtMs: Long
    ): NewsArticle {
        val canonical = canonicalizeUrl(originalUrl)
        val stableId = stableArticleId(canonical)
        val category = classifyCategory(headline, classificationSummary, source.defaultCategory)
        val dateLabel = formatDateLabel(publishedMs)

        return NewsArticle(
            id = stableId,
            headline = headline,
            summary = summary,
            originalUrl = originalUrl,
            canonicalUrl = canonical,
            sourceId = source.id,
            sourceName = source.name,
            region = source.region,
            publishedAtMs = publishedMs,
            publishedDateLabel = dateLabel,
            category = category,
            thumbnailUrl = thumbnailUrl,
            lastFetchedMs = fetchedAtMs
        )
    }

    fun sanitizeText(raw: String, maxLength: Int? = null): String {
        if (raw.isBlank()) return ""
        val noScripts = SCRIPT_STYLE_REGEX.replace(raw, " ")
        val noTags = HTML_TAG_REGEX.replace(noScripts, " ")
        val decoded = decodeHtmlEntities(noTags)
        val collapsed = WHITESPACE_REGEX.replace(decoded, " ").trim()
        if (maxLength == null || collapsed.length <= maxLength) return collapsed
        val slice = collapsed.substring(0, maxLength - 1).trimEnd()
        val lastSpace = slice.lastIndexOf(' ')
        return if (lastSpace > maxLength / 2) {
            slice.substring(0, lastSpace) + "…"
        } else {
            "$slice…"
        }
    }

    fun buildConciseSummary(rawDescription: String, headline: String): String {
        val clean = sanitizeText(rawDescription, maxLength = MAX_SUMMARY_CHARS)
        return if (clean.isNotBlank() && !clean.equals(headline, ignoreCase = true)) {
            clean
        } else {
            DEFAULT_PREVIEW_FALLBACK
        }
    }

    private const val DEFAULT_PREVIEW_FALLBACK =
        "Summary unavailable in feed preview. Open the original source article to read the full story."

    fun canonicalizeUrl(rawUrl: String): String {
        return try {
            val uri = URI(rawUrl.trim())
            val scheme = (uri.scheme ?: "https").lowercase(Locale.US)
            val host = (uri.host ?: "").lowercase(Locale.US)
            val path = (uri.path ?: "").trimEnd('/')
            val filteredQuery = uri.query
                ?.split('&')
                ?.filter { pair ->
                    val key = pair.substringBefore('=').lowercase(Locale.US)
                    key.isNotEmpty() && key !in TRACKING_QUERY_PARAMS
                }
                ?.joinToString("&")
                ?.takeIf { it.isNotEmpty() }
            URI(scheme, null, host, -1, if (path.isEmpty()) "/" else path, filteredQuery, null).toString()
        } catch (_: Exception) {
            rawUrl.trim().lowercase(Locale.US)
        }
    }

    fun isValidHttpUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val trimmed = rawUrl.trim()
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US)
            (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank() && uri.userInfo.isNullOrEmpty()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Strict HTTPS-only validator for background image fetches that blocks cleartext,
     * embedded credentials, localhost, loopback, link-local, and RFC-1918 private hosts.
     */
    fun isSafePublicHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return try {
            val uri = URI(rawUrl.trim())
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            if (scheme != "https") return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase(Locale.US)?.trimEnd('.') ?: return false
            if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
            if (host == "::1" || host == "[::1]" || host == "0.0.0.0") return false
            val ipv4 = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").matchEntire(host)
            if (ipv4 != null) {
                val o1 = ipv4.groupValues[1].toIntOrNull() ?: return false
                val o2 = ipv4.groupValues[2].toIntOrNull() ?: return false
                if (o1 == 10 || o1 == 127 || o1 == 0) return false
                if (o1 == 169 && o2 == 254) return false
                if (o1 == 192 && o2 == 168) return false
                if (o1 == 172 && o2 in 16..31) return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun parseTimestampMs(rawDate: String?): Long {
        if (rawDate.isNullOrBlank()) return 0L
        val cleaned = rawDate.trim()
        for (pattern in DATE_FORMAT_PATTERNS) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = true
                }
                val date = parser.parse(cleaned)
                if (date != null && date.time > 0L) {
                    return date.time
                }
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun formatDateLabel(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Recent"
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
        return formatter.format(Date(timestampMs))
    }

    fun classifyCategory(
        headline: String,
        summary: String,
        fallback: NewsCategory
    ): NewsCategory {
        val text = "$headline $summary".lowercase(Locale.US)
        return when {
            NOISE_CATEGORY.containsMatchIn(text) -> NewsCategory.GLOBAL_NOISE_POLLUTION
            GOVERNMENT_CATEGORY.containsMatchIn(text) -> NewsCategory.GOVERNMENT_REPORTS
            HEALTH_CATEGORY.containsMatchIn(text) -> NewsCategory.PUBLIC_HEALTH_EXPOSURE
            AUDIO_INNOVATION_CATEGORY.containsMatchIn(text) -> NewsCategory.AUDIO_INNOVATION
            SOUND_TECH_CATEGORY.containsMatchIn(text) -> NewsCategory.SOUND_TECHNOLOGY
            ENVIRONMENT_CATEGORY.containsMatchIn(text) -> NewsCategory.ENVIRONMENTAL_SOUND
            else -> fallback
        }
    }

    fun deduplicateAndSort(articles: List<NewsArticle>): List<NewsArticle> {
        val bestByCanonical = LinkedHashMap<String, NewsArticle>()
        for (article in articles) {
            val existing = bestByCanonical[article.canonicalUrl]
            if (existing == null || article.publishedAtMs > existing.publishedAtMs) {
                bestByCanonical[article.canonicalUrl] = article
            }
        }
        return bestByCanonical.values.sortedWith(
            compareByDescending<NewsArticle> { it.publishedAtMs }
                .thenBy { it.headline }
        )
    }

    fun isRelevantSoundResearchStory(headline: String, summary: String): Boolean {
        val text = "$headline $summary"
        return DIRECT_SOUND_RESEARCH_TOPIC.containsMatchIn(text) ||
            (ACOUSTIC_TOPIC.containsMatchIn(text) && RESEARCH_CUE.containsMatchIn(text)) ||
            (NOISE_TOPIC.containsMatchIn(text) && RESEARCH_CUE.containsMatchIn(text) &&
                Regex("\\b(?:sound|acoustic|noise|hum|vibration|level|decibel|environmental)\\b", RegexOption.IGNORE_CASE)
                    .containsMatchIn(text))
    }

    private fun stableArticleId(canonicalUrl: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(canonicalUrl.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun decodeHtmlEntities(input: String): String {
        var result = input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&rdquo;", "”")
            .replace("&ldquo;", "“")

        result = NUMERIC_ENTITY_REGEX.replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0x10FFFF) {
                String(Character.toChars(code))
            } else {
                " "
            }
        }
        result = HEX_ENTITY_REGEX.replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 32..0x10FFFF) {
                String(Character.toChars(code))
            } else {
                " "
            }
        }
        return result
    }

    private val HTML_IMG_SRC_REGEX = Regex(
        """<img[^>]+?(?:src|data-src)\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val OG_IMAGE_META_REGEX = Regex(
        """<meta[^>]+(?:property|name)\s*=\s*["'](?:og:image|og:image:secure_url|twitter:image(?::src)?)["'][^>]+content\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val OG_IMAGE_META_REVERSED_REGEX = Regex(
        """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["'](?:og:image|og:image:secure_url|twitter:image(?::src)?)["']""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Resolves a possibly relative URL against [baseUrl] and accepts only safe public HTTPS URLs.
     */
    fun resolveSafeImageUrl(candidate: String?, baseUrl: String?): String? {
        if (candidate.isNullOrBlank()) return null
        val cleaned = decodeHtmlEntities(candidate.trim())
            .replace("http://", "https://", ignoreCase = true)
        val resolved = try {
            if (cleaned.startsWith("https://", ignoreCase = true)) {
                cleaned
            } else if (!baseUrl.isNullOrBlank()) {
                URI(baseUrl.trim()).resolve(cleaned).toString()
                    .replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
            } else {
                cleaned
            }
        } catch (_: Exception) {
            return null
        }
        return resolved.takeIf { isSafePublicHttpsUrl(it) }
    }

    /**
     * Extracts a safe public HTTPS Open Graph / Twitter image URL from an article HTML `<head>`.
     */
    fun extractOgImageUrl(html: String, baseUrl: String): String? {
        if (html.isBlank()) return null
        val match = OG_IMAGE_META_REGEX.find(html) ?: OG_IMAGE_META_REVERSED_REGEX.find(html) ?: return null
        return resolveSafeImageUrl(match.groupValues.getOrNull(1), baseUrl)
    }

    private fun extractRssThumbnail(element: Element, baseUrl: String = "", rawHtml: String = ""): String? {
        val mediaThumbnails = collectElementsByLocalName(element, "thumbnail")
        for (thumb in mediaThumbnails) {
            resolveSafeImageUrl(thumb.getAttribute("url"), baseUrl)?.let { return it }
        }
        val mediaContent = collectElementsByLocalName(element, "content")
        for (mc in mediaContent) {
            val medium = mc.getAttribute("medium").lowercase(Locale.US)
            val type = mc.getAttribute("type").lowercase(Locale.US)
            if (medium == "image" || type.startsWith("image/") || medium.isEmpty()) {
                resolveSafeImageUrl(mc.getAttribute("url"), baseUrl)?.let { return it }
            }
        }
        val enclosures = childElementsByLocalName(element, "enclosure")
        for (enc in enclosures) {
            val type = enc.getAttribute("type").lowercase(Locale.US)
            val url = enc.getAttribute("url")
            if ((type.startsWith("image/") || type.isEmpty()) && !isGenericOrTrackingImage(url)) {
                resolveSafeImageUrl(url, baseUrl)?.let { return it }
            }
        }
        // Atom <link rel="enclosure" type="image/..." href="...">
        val links = childElementsByLocalName(element, "link")
        for (link in links) {
            val rel = link.getAttribute("rel").lowercase(Locale.US)
            val type = link.getAttribute("type").lowercase(Locale.US)
            if (rel == "enclosure" && type.startsWith("image/")) {
                resolveSafeImageUrl(link.getAttribute("href"), baseUrl)?.let { return it }
            }
        }
        // Embedded <img src="..."> inside description / content:encoded / summary HTML
        if (rawHtml.isNotBlank()) {
            val decoded = decodeHtmlEntities(rawHtml)
            for (match in HTML_IMG_SRC_REGEX.findAll(decoded)) {
                val src = match.groupValues.getOrNull(1).orEmpty()
                if (isGenericOrTrackingImage(src)) continue
                resolveSafeImageUrl(src, baseUrl)?.let { return it }
            }
        }
        return null
    }

    private fun isGenericOrTrackingImage(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains("pixel") ||
            lower.contains("spacer") ||
            lower.contains("cdc-logo") ||
            lower.contains("default-logo") ||
            lower.contains("placeholder")
    }

    private fun childElementsByLocalName(parent: Element, localName: String): List<Element> {
        val result = mutableListOf<Element>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                val name = el.localName ?: el.tagName.substringAfter(':')
                if (name.equals(localName, ignoreCase = true)) {
                    result.add(el)
                }
            }
        }
        return result
    }

    private fun collectElementsByLocalName(root: Element, localName: String): List<Element> {
        val result = mutableListOf<Element>()
        fun walk(el: Element) {
            val name = el.localName ?: el.tagName.substringAfter(':')
            if (name.equals(localName, ignoreCase = true)) {
                result.add(el)
            }
            val children = el.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node.nodeType == Node.ELEMENT_NODE) {
                    walk(node as Element)
                }
            }
        }
        walk(root)
        return result
    }

    private fun firstChildText(parent: Element, localName: String): String {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                val name = el.localName ?: el.tagName.substringAfter(':')
                if (name.equals(localName, ignoreCase = true)) {
                    return el.textContent ?: ""
                }
            }
        }
        return ""
    }
}
