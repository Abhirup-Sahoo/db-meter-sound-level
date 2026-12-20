package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val lru = object : LruCache<String, ImageBitmap>(48) {}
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
    fallbackLabel: String = "Sound research"
) {
    val url = thumbnailUrl?.trim()?.takeIf { RssFeedParser.isValidHttpUrl(it) }
    val isDark = isAppDarkTheme()

    val bitmapState = produceState<ImageBitmap?>(
        initialValue = url?.let { NewsThumbnailMemoryCache.lru.get(it) },
        key1 = url
    ) {
        if (url == null || value != null || NewsThumbnailMemoryCache.isRecentlyFailed(url)) return@produceState
        val decoded = withContext(NewsThumbnailMemoryCache.decodeDispatcher) { decodeScaledThumbnail(url) }
        if (decoded != null) {
            NewsThumbnailMemoryCache.lru.put(url, decoded)
            value = decoded
        } else {
            NewsThumbnailMemoryCache.markFailed(url)
        }
    }

    val loaded = bitmapState.value
    if (loaded == null) {
        Box(modifier = modifier.background(
            Brush.linearGradient(
                if (isDark) listOf(Color(0xFF10293C), Color(0xFF17454D), Color(0xFF18283C))
                else listOf(Color(0xFFE4F2F2), Color(0xFFC7E3E5), Color(0xFFE8EEF5))
            )
        ), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = if (isDark) 0.12f else 0.05f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFF53D7D0))
                Text(
                    fallbackLabel.uppercase(),
                    color = if (isDark) Color.White else Color(0xFF173346),
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Sound research",
                    color = if (isDark) Color(0xFFB9CFDA) else Color(0xFF436273),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    return try {
        val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 3500
            readTimeout = 3500
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "dBMeter-Android/1.4.9")
        }
        try {
            if (conn.responseCode !in 200..299) return null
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
            bmp.asImageBitmap()
        } finally {
            conn.disconnect()
        }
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
