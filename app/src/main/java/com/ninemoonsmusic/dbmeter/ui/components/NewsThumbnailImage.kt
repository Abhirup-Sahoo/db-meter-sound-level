package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
 * Reserves a stable placeholder slot whenever [thumbnailUrl] is valid so News list scrolling
 * never relayouts/jumps when bitmaps finish decoding, and caches failures briefly to prevent
 * repeated network retries during fast LazyColumn flings.
 */
@Composable
fun NewsThumbnailImage(
    thumbnailUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    if (!RssFeedParser.isValidHttpUrl(thumbnailUrl)) return
    val url = thumbnailUrl!!.trim()
    val isDark = isAppDarkTheme()

    val bitmapState = produceState<ImageBitmap?>(
        initialValue = NewsThumbnailMemoryCache.lru.get(url),
        key1 = url
    ) {
        if (value != null || NewsThumbnailMemoryCache.isRecentlyFailed(url)) return@produceState
        val decoded = withContext(NewsThumbnailMemoryCache.decodeDispatcher) {
            decodeScaledThumbnail(url)
        }
        if (decoded != null) {
            NewsThumbnailMemoryCache.lru.put(url, decoded)
            value = decoded
        } else {
            NewsThumbnailMemoryCache.markFailed(url)
        }
    }

    val loaded = bitmapState.value
    if (loaded == null) {
        Box(
            modifier = modifier.background(
                if (isDark) Color(0x3316263A) else Color(0x33DCE6F2)
            )
        )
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
