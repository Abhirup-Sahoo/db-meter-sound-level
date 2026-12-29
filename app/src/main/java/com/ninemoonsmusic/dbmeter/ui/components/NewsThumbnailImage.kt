package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.data.news.RssFeedParser
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

private object NewsThumbnailMemoryCache {
    private const val NEGATIVE_TTL_MS = 5 * 60 * 1000L
    val lru: LruCache<String, ImageBitmap> = LruCache(48)
    val ogImageCache = ConcurrentHashMap<String, String>()
    private val failedUntilMs = ConcurrentHashMap<String, Long>()

    @OptIn(ExperimentalCoroutinesApi::class)
    val decodeDispatcher = Dispatchers.IO.limitedParallelism(3)

    fun isRecentlyFailed(url: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val expiry = failedUntilMs[url] ?: return false
        if (nowMs >= expiry) {
            failedUntilMs.remove(url)
            return false
        }
        return true
    }

    fun markFailed(url: String, nowMs: Long = System.currentTimeMillis()) {
        if (failedUntilMs.size > 128) failedUntilMs.clear()
        failedUntilMs[url] = nowMs + NEGATIVE_TTL_MS
    }
}

/**
 * Lightweight, off-main-thread cached HTTPS thumbnail loader for Global Sound News articles.
 * Reserves a stable editorial fallback slot when a story image is missing or unavailable so list scrolling
 * never relayouts/jumps when bitmaps finish decoding, and caches failures briefly to prevent
 * repeated network retries during fast LazyColumn flings.
 */
@Composable
fun NewsThumbnailImage(
    thumbnailUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackLabel: String = "Sound research",
    articleUrl: String? = null
) {
    val directUrl = thumbnailUrl?.trim()?.takeIf { RssFeedParser.isSafePublicHttpsUrl(it) }
    val safeArticleUrl = articleUrl?.trim()?.takeIf { RssFeedParser.isSafePublicHttpsUrl(it) }
    val lookupKey = directUrl ?: safeArticleUrl
    val isDark = isAppDarkTheme()

    val bitmapState = produceState<ImageBitmap?>(
        initialValue = directUrl?.let { NewsThumbnailMemoryCache.lru.get(it) }
            ?: safeArticleUrl?.let { NewsThumbnailMemoryCache.ogImageCache[it]?.let { og -> NewsThumbnailMemoryCache.lru.get(og) } },
        key1 = lookupKey
    ) {
        val cachedNow = directUrl?.let { NewsThumbnailMemoryCache.lru.get(it) }
            ?: safeArticleUrl?.let { NewsThumbnailMemoryCache.ogImageCache[it]?.let { og -> NewsThumbnailMemoryCache.lru.get(og) } }
        value = cachedNow
        if (lookupKey == null || cachedNow != null || NewsThumbnailMemoryCache.isRecentlyFailed(lookupKey)) return@produceState
        val resolvedImageUrl = directUrl ?: withContext(NewsThumbnailMemoryCache.decodeDispatcher) {
            safeArticleUrl?.let { fetchSafeOgImageUrl(it) }
        }
        if (resolvedImageUrl == null) {
            NewsThumbnailMemoryCache.markFailed(lookupKey)
            return@produceState
        }
        NewsThumbnailMemoryCache.lru.get(resolvedImageUrl)?.let { cachedBmp ->
            value = cachedBmp
            return@produceState
        }
        val decoded = withContext(NewsThumbnailMemoryCache.decodeDispatcher) { decodeScaledThumbnail(resolvedImageUrl) }
        if (decoded != null) {
            NewsThumbnailMemoryCache.lru.put(resolvedImageUrl, decoded)
            value = decoded
        } else {
            NewsThumbnailMemoryCache.markFailed(lookupKey)
        }
    }

    val loaded = bitmapState.value
    if (loaded == null) {
        BoxWithConstraints(
            modifier = modifier.background(
                Brush.linearGradient(
                    if (isDark) listOf(Color(0xFF0E2538), Color(0xFF133E4A), Color(0xFF19273E))
                    else listOf(Color(0xFFE0F1F3), Color(0xFFC3E1E6), Color(0xFFE5EDF7))
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            val isCompactSlot = maxWidth < 110.dp || maxHeight < 96.dp
            val isTightCompact = maxWidth <= 68.dp
            if (isCompactSlot) {
                Box(
                    modifier = Modifier
                        .size(if (isTightCompact) 38.dp else 44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color(0x2E00D9EC) else Color(0x24007A8C),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (isDark) Color(0xFF53E2DC) else Color(0xFF006D7D),
                        modifier = Modifier.size(if (isTightCompact) 22.dp else 26.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDark) Color(0x2E00D9EC) else Color(0x24007A8C),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFF53E2DC) else Color(0xFF006D7D),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = fallbackLabel.uppercase(),
                        color = if (isDark) Color.White else Color(0xFF123044),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isDark) Color(0x33000000) else Color(0x180F172A))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                    Text(
                        text = "Acoustic & Sound Report",
                        color = if (isDark) Color(0xFFBDD4E0) else Color(0xFF3E5E70),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

private fun decodeScaledThumbnail(imageUrl: String): ImageBitmap? {
    if (!RssFeedParser.isSafePublicHttpsUrl(imageUrl)) return null
    return try {
        var currentUrl = imageUrl.trim()
        var redirectsRemaining = 2
        while (true) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "dBMeter-Android/${BuildConfig.VERSION_NAME}")
            }
            try {
                val code = conn.responseCode
                if (code in 301..308 && redirectsRemaining > 0) {
                    val location = conn.getHeaderField("Location") ?: return null
                    val resolved = URL(URL(currentUrl), location).toString()
                    if (!RssFeedParser.isSafePublicHttpsUrl(resolved)) return null
                    currentUrl = resolved
                    redirectsRemaining--
                    continue
                }
                if (code !in 200..299) return null
                val contentType = conn.contentType?.lowercase().orEmpty()
                if (contentType.isNotEmpty() && !contentType.startsWith("image/")) return null
                val bytes = conn.inputStream.use { input ->
                    val buf = ByteArray(4096)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > 1_500_000) return null
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 240, 160)
                }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
                bmp.prepareToDraw()
                return bmp.asImageBitmap()
            } finally {
                conn.disconnect()
            }
        }
        @Suppress("UNREACHABLE_CODE")
        null
    } catch (_: Exception) {
        null
    }
}

private fun fetchSafeOgImageUrl(articleUrl: String): String? {
    NewsThumbnailMemoryCache.ogImageCache[articleUrl]?.let { return it }
    if (!RssFeedParser.isSafePublicHttpsUrl(articleUrl)) return null
    return try {
        var currentUrl = articleUrl
        var redirectsRemaining = 2
        while (true) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "dBMeter-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "text/html")
            }
            try {
                val code = conn.responseCode
                if (code in 301..308 && redirectsRemaining > 0) {
                    val location = conn.getHeaderField("Location") ?: return null
                    val resolved = URL(URL(currentUrl), location).toString()
                    if (!RssFeedParser.isSafePublicHttpsUrl(resolved)) return null
                    currentUrl = resolved
                    redirectsRemaining--
                    continue
                }
                if (code !in 200..299) return null
                val contentType = conn.contentType?.lowercase().orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("html")) return null
                // Bounded read of the HTML <head> (max 128 KB, stops as soon as </head> is seen)
                val htmlHead = conn.inputStream.use { input ->
                    val buf = ByteArray(4096)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    while (total < 131_072) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                        val snapshot = out.toString(Charsets.UTF_8.name())
                        if (snapshot.contains("</head>", ignoreCase = true)) {
                            return@use snapshot
                        }
                    }
                    out.toString(Charsets.UTF_8.name())
                }
                val extracted = RssFeedParser.extractOgImageUrl(htmlHead, currentUrl) ?: return null
                if (NewsThumbnailMemoryCache.ogImageCache.size > 160) {
                    NewsThumbnailMemoryCache.ogImageCache.clear()
                }
                NewsThumbnailMemoryCache.ogImageCache[articleUrl] = extracted
                return extracted
            } finally {
                conn.disconnect()
            }
        }
        @Suppress("UNREACHABLE_CODE")
        null
    } catch (_: Exception) {
        null
    }
}

private fun computeSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfH = height / 2
        val halfW = width / 2
        while (halfH / inSampleSize >= reqHeight && halfW / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize.coerceAtLeast(1)
}
