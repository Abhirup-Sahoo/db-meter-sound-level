// Adapted and modified from angelomarzocchi/compose-glass (https://github.com/angelomarzocchi/compose-glass),
// licensed under the Apache License, Version 2.0, for com.ninemoonsmusic.dbmeter (Nine Moons Music).
package com.ninemoonsmusic.dbmeter.ui.glass

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext

/**
 * Hardware-backed page recording for real GPU Liquid Glass refraction and frost.
 *
 * Adapted from angelomarzocchi/compose-glass (Apache License 2.0).
 * Records its host subtree into [layer] every frame so sibling [GlassSurface] nodes
 * drawn over it can sample, blur, refract, and chromatically disperse what sits beneath.
 */
@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    /** Top-left coordinate of the recorded backdrop in root window pixels. */
    internal var origin by mutableStateOf(Offset.Zero)

    /** Monotonic counter incremented when a still snapshot updates ([rememberStillGlassBackdrop]). */
    internal var version by mutableIntStateOf(0)
}

/** Provides the Layer-0 ambient background backdrop to descendant screens. */
val LocalAmbientGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }
val LocalPrefersReducedMotion = staticCompositionLocalOf<Boolean?> { null }

/**
 * Explicit dark/light theme flag derived from MaterialTheme's active ColorScheme rather than
 * raw system night mode, ensuring in-app Light/Dark/System overrides match glass rendering.
 */
@Composable
fun isAppDarkTheme(): Boolean =
    androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * Respects system Accessibility "Remove animations" / Animator Duration Scale == 0f.
 */
@Composable
fun rememberPrefersReducedMotion(): Boolean {
    LocalPrefersReducedMotion.current?.let { return it }
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val resolver: ContentResolver = context.contentResolver
            Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Allocates and remembers a [GlassBackdrop] tied to a Compose [GraphicsLayer]. */
@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/**
 * Records this composable subtree into [backdrop] and draws it normally.
 * Any [GlassSurface] sampling [backdrop] MUST sit outside this subtree as a sibling drawn after it.
 */
fun Modifier.glassBackdrop(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

private class StaticBackdropCache {
    var recordedSize: IntSize = IntSize.Zero
    var recordedForKey: Any? = Any()
}

/**
 * Records a static Layer-0 ambient subtree into [backdrop] strictly when layout size or [stateKey]
 * changes, preventing redundant full-screen 1080p FBO re-recordings during 10 Hz meter updates or scrolls.
 */
fun Modifier.glassBackdropStatic(backdrop: GlassBackdrop, stateKey: Any? = null): Modifier = composed {
    val cache = remember { StaticBackdropCache() }
    this
        .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            val intWidth = kotlin.math.ceil(size.width).toInt().coerceAtLeast(1)
            val intHeight = kotlin.math.ceil(size.height).toInt().coerceAtLeast(1)
            val currentSize = IntSize(intWidth, intHeight)
            if (cache.recordedSize != currentSize || cache.recordedForKey != stateKey) {
                backdrop.layer.record { this@drawWithContent.drawContent() }
                cache.recordedSize = currentSize
                cache.recordedForKey = stateKey
            }
            drawLayer(backdrop.layer)
        }
}

internal fun backdropBaseColor(dark: Boolean): Color =
    if (dark) Color(0xFF080C13) else Color(0xFFEEF3FA)
