// Adapted and modified from angelomarzocchi/compose-glass (https://github.com/angelomarzocchi/compose-glass),
// licensed under the Apache License, Version 2.0, for com.ninemoonsmusic.dbmeter (Nine Moons Music).
package com.ninemoonsmusic.dbmeter.ui.glass

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Periodically captures a downscaled hardware snapshot of [source] every [every] for glass
 * surfaces floating over rapidly changing content without blocking the main render thread.
 *
 * Adapted from angelomarzocchi/compose-glass (Apache License 2.0).
 */
@Composable
fun rememberStillGlassBackdrop(
    source: GlassBackdrop,
    every: Duration = 250.milliseconds,
    scale: Float = 0.5f
): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    val still = remember(layer) { GlassBackdrop(layer) }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current

    LaunchedEffect(source, still) {
        snapshotFlow { source.origin }.collect { still.origin = it }
    }

    LaunchedEffect(source, still, every, scale, density, direction) {
        var shown = IntSize.Zero
        var stills: Any? = null
        try {
            while (true) {
                withFrameNanos { }
                val size = source.layer.size
                if (size.width <= 0 || size.height <= 0) continue
                if (shown != size) {
                    layer.record(density, direction, size) { drawLayer(source.layer) }
                    shown = size
                    still.version++
                }
                if (Build.VERSION.SDK_INT < 29) return@LaunchedEffect
                val reduced = IntSize(
                    (size.width * scale).roundToInt().coerceAtLeast(1),
                    (size.height * scale).roundToInt().coerceAtLeast(1)
                )
                val camera = (stills as? StillRenderer)?.takeIf { it.size == reduced } ?: run {
                    (stills as? StillRenderer)?.close()
                    StillRenderer(reduced).also { stills = it }
                }
                val image = camera.take(density, direction) {
                    scale(scale, scale, pivot = Offset.Zero) { drawLayer(source.layer) }
                }
                if (image != null && source.layer.size == size) {
                    layer.record(density, direction, size) {
                        drawImage(
                            image = image,
                            srcOffset = IntOffset.Zero,
                            srcSize = reduced,
                            dstOffset = IntOffset.Zero,
                            dstSize = size,
                            filterQuality = FilterQuality.Low
                        )
                    }
                    still.version++
                }
                delay(every)
            }
        } finally {
            (stills as? StillRenderer)?.close()
        }
    }
    return still
}

@RequiresApi(29)
private class StillRenderer(val size: IntSize) : AutoCloseable {
    private val reader = ImageReader.newInstance(
        size.width,
        size.height,
        PixelFormat.RGBA_8888,
        MaxImages,
        HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
    )
    private val node = RenderNode("glass-still").apply { setPosition(0, 0, size.width, size.height) }
    private val renderer = HardwareRenderer().apply {
        setSurface(reader.surface)
        setContentRoot(node)
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    private var current: Image? = null
    private var previous: Image? = null

    suspend fun take(density: Density, direction: LayoutDirection, block: DrawScope.() -> Unit): ImageBitmap? {
        while (true) (reader.acquireNextImage() ?: break).close()
        val canvas = node.beginRecording(size.width, size.height)
        try {
            CanvasDrawScope().draw(
                density,
                direction,
                androidx.compose.ui.graphics.Canvas(canvas),
                Size(size.width.toFloat(), size.height.toFloat()),
                block
            )
        } finally {
            node.endRecording()
        }
        renderer.createRenderRequest().setWaitForPresent(false).syncAndDraw()
        val image = withTimeoutOrNull(StillTimeoutMs) { nextImage() } ?: return null
        val buffer = image.hardwareBuffer
        val bitmap = buffer?.let { Bitmap.wrapHardwareBuffer(it, ColorSpace.get(ColorSpace.Named.SRGB)) }
        buffer?.close()
        if (bitmap == null) {
            image.close()
            return null
        }
        previous?.close()
        previous = current
        current = image
        return bitmap.asImageBitmap()
    }

    private suspend fun nextImage(): Image = suspendCancellableCoroutine { done ->
        reader.setOnImageAvailableListener({ r ->
            r.setOnImageAvailableListener(null, null)
            val image = r.acquireNextImage()
            if (image != null && done.isActive) done.resume(image) else image?.close()
        }, mainHandler)
        done.invokeOnCancellation { reader.setOnImageAvailableListener(null, null) }
    }

    override fun close() {
        renderer.destroy()
        current?.close()
        previous?.close()
        reader.close()
    }

    private companion object {
        const val MaxImages = 3
        const val StillTimeoutMs = 500L
    }
}
