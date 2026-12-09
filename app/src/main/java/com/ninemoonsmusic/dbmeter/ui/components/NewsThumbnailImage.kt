package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.ninemoonsmusic.dbmeter.data.news.RssFeedParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private object NewsThumbnailMemoryCache {
    val lru = object : LruCache<String, ImageBitmap>(16) {}
}

/**
 * Lightweight, off-main-thread cached HTTPS thumbnail loader for Global Sound News articles.
 * Decodes scaled bitmaps strictly on [Dispatchers.IO], never fabricates missing images, and
 * emits nothing when [thumbnailUrl] is null or unreachable.
 */
@Composable
fun NewsThumbnailImage(
    thumbnailUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    if (!RssFeedParser.isValidHttpUrl(thumbnailUrl)) return
    val url = thumbnailUrl!!.trim()

    val bitmapState = produceState<ImageBitmap?>(
        initialValue = NewsThumbnailMemoryCache.lru.get(url),
        key1 = url
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            decodeScaledThumbnail(url)
        }?.also { decoded ->
            NewsThumbnailMemoryCache.lru.put(url, decoded)
        }
    }

    val loaded = bitmapState.value ?: return
    Image(
        bitmap = loaded,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

private fun decodeScaledThumbnail(imageUrl: String): ImageBitmap? {
    return try {
        val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "dBMeter-Android/1.4.5")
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
                inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 320, 200)
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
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
