// Adapted and modified from angelomarzocchi/compose-glass (https://github.com/angelomarzocchi/compose-glass),
// licensed under the Apache License, Version 2.0, for com.ninemoonsmusic.dbmeter (Nine Moons Music).
package com.ninemoonsmusic.dbmeter.ui.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max

/**
 * Per-frame lighting specification for a [GlassSurface] or [GlassPainter].
 */
class GlassLighting internal constructor() {
    var lamp: Offset = Offset.Zero
    var lampOn: Float = 0f
    var lampColor: Color = Color.White
    var lampInk: Color = Color.White
    var selection: Rect = Rect.Zero
    var selectionOn: Float = 0f
    var selectionColor: Color = ElectricCyan
    var selectionInk: Color = Color.White
    var keyLight: Offset = DefaultKeyLight

    internal fun reset() {
        lamp = Offset.Zero
        lampOn = 0f
        lampColor = Color.White
        lampInk = Color.White
        selection = Rect.Zero
        selectionOn = 0f
        selectionColor = ElectricCyan
        selectionInk = Color.White
        keyLight = DefaultKeyLight
    }
}

private const val KeyLightHeight = 0.9f

@RequiresApi(33)
private object SharedAgslTemplates {
    val compileResult: Result<Pair<RuntimeShader, RuntimeShader>> by lazy {
        runCatching { RuntimeShader(GlassBodyShader) to RuntimeShader(GlassInkShader) }
    }
}

/**
 * Diagnostic helper reporting the active glass rendering tier or why full AGSL is unavailable.
 */
fun glassShaderError(): String? {
    if (Build.VERSION.SDK_INT < 33) {
        return "API ${Build.VERSION.SDK_INT}: full AGSL shader glass requires Android 13 (API 33+)"
    }
    return SharedAgslTemplates.compileResult.exceptionOrNull()?.let { it.message ?: it.toString() }
}

/**
 * Returns human-readable active rendering mode for a given [apiLevel] & [shaderError],
 * allowing both live diagnostics and deterministic JVM tier verification.
 */
fun activeGlassTierNameForApi(apiLevel: Int, shaderError: String? = null): String = when {
    apiLevel >= 33 && shaderError == null ->
        "GPU AGSL Optical Glass (Android 13+ API $apiLevel)"
    apiLevel >= 31 ->
        "RenderEffect Frosted Fallback (Android 12 API $apiLevel)"
    else ->
        "Multi-Pass Translucent Fallback (API $apiLevel)"
}

/**
 * Returns human-readable active rendering mode for the current device.
 */
fun activeGlassTierName(): String =
    activeGlassTierNameForApi(Build.VERSION.SDK_INT, glassShaderError())

/**
 * Coordinates progressive GPU Liquid Glass rendering across all Android API levels:
 * - Android 13+ (API 33+): Full compose-glass AGSL shader refraction, chromatic dispersion, rim & ink shaders
 * - Android 12–12L (API 31–32): RenderEffect Gaussian frosted blur over recorded backdrop + hairline rim
 * - Android 7–11 (API 24–30): Clean rounded translucent multi-pass glass with reflective highlights
 */
@Stable
class GlassPainter internal constructor(
    private val layer: GraphicsLayer?,
    private val page: GraphicsLayer?,
    private val enablePrograms: Boolean = false
) {
    internal val lighting = GlassLighting()
    internal var origin by mutableStateOf(Offset.Zero)

    private val programs: Any? =
        if (enablePrograms && Build.VERSION.SDK_INT >= 33 && SharedAgslTemplates.compileResult.isSuccess) {
            runCatching { GlassPrograms() }.getOrNull()
        } else {
            null
        }

    private val fallbackCache = FallbackRenderCache()

    /** Draws the glass slab across [shape] with corner [radius]. */
    fun DrawScope.drawBody(
        backdrop: GlassBackdrop?,
        material: GlassMaterial,
        shape: Rect,
        radius: Float,
        dark: Boolean,
        accentColor: Color? = null,
        overhang: Float = 0f
    ) {
        if (size.width <= 0f || size.height <= 0f || shape.width <= 0f || shape.height <= 0f) return
        val currentPrograms = programs
        if (Build.VERSION.SDK_INT >= 33 && currentPrograms is GlassPrograms && backdrop != null && layer != null && page != null) {
            with(currentPrograms) {
                drawGlass(layer, page, backdrop, origin, material, lighting, shape, radius, dark, overhang)
            }
        } else {
            drawProgressiveFallbackGlass(
                cache = fallbackCache,
                layer = layer,
                backdrop = backdrop,
                origin = origin,
                material = material,
                lighting = lighting,
                shape = shape,
                radius = radius,
                dark = dark,
                accentColor = accentColor
            )
        }
    }

    /** Returns the AGSL engraved-ink [RenderEffect] for the content layer, or null below API 33 or when disabled. */
    fun inkEffect(
        density: Density,
        material: GlassMaterial,
        shape: Rect,
        radius: Float,
        enabled: Boolean = true
    ): androidx.compose.ui.graphics.RenderEffect? {
        if (!enabled || shape.width <= 0f || shape.height <= 0f) return null
        val currentPrograms = programs
        if (Build.VERSION.SDK_INT < 33 || currentPrograms !is GlassPrograms) return null
        return currentPrograms.ink(density, material, lighting, shape, radius)
    }

    fun light(block: GlassLighting.() -> Unit) {
        lighting.reset()
        lighting.block()
    }
}

@Composable
fun rememberGlassPainter(needsBackdropLayer: Boolean = false): GlassPainter {
    val layer = if (needsBackdropLayer && Build.VERSION.SDK_INT >= 31) rememberGraphicsLayer() else null
    val page = if (needsBackdropLayer && Build.VERSION.SDK_INT >= 33) rememberGraphicsLayer() else null
    return remember(layer, page, needsBackdropLayer) {
        GlassPainter(layer = layer, page = page, enablePrograms = needsBackdropLayer)
    }
}

fun Modifier.glassPosition(painter: GlassPainter, trackOrigin: Boolean = true): Modifier =
    if (trackOrigin) onGloballyPositioned { painter.origin = it.positionInRoot() } else this

@RequiresApi(33)
private class GlassPrograms {
    private val sharedPair = SharedAgslTemplates.compileResult.getOrThrow()
    val body = Program(sharedPair.first)
    val ink = Program(sharedPair.second)

    private var pageSize = IntSize.Zero
    private var pageAt = Offset.Unspecified
    private var pageSource: GraphicsLayer? = null
    private var pageVersion = -1
    private var pageDark: Boolean? = null
    private var frostRadius = -1f
    private var frostEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var bodySize = IntSize.Zero

    fun DrawScope.drawGlass(
        layer: GraphicsLayer,
        page: GraphicsLayer,
        backdrop: GlassBackdrop,
        origin: Offset,
        material: GlassMaterial,
        lighting: GlassLighting,
        shape: Rect,
        radius: Float,
        dark: Boolean,
        overhang: Float
    ) {
        val version = backdrop.version
        val bend = material.refraction.toPx()
        val frost = material.frost.toPx()
        val room = ceil(max(-bend, 0f) * (1f + material.dispersion) + frost * 3f + overhang + 2f)
        val recSize = IntSize(
            ceil(size.width + 2f * room).toInt().coerceAtLeast(1),
            ceil(size.height + 2f * room).toInt().coerceAtLeast(1)
        )

        if (frost != frostRadius) {
            frostRadius = frost
            frostEffect = if (frost > 0.5f) {
                RenderEffect.createBlurEffect(frost, frost, Shader.TileMode.CLAMP).asComposeRenderEffect()
            } else {
                null
            }
        }
        page.renderEffect = frostEffect

        val at = origin - backdrop.origin
        if (recSize != pageSize || at != pageAt || backdrop.layer !== pageSource || version != pageVersion || pageDark != dark) {
            page.record(recSize) {
                // Opaque backdrop fill ensures frost blur near screen borders never samples transparent black
                drawRect(color = backdropBaseColor(dark))
                translate(room - at.x, room - at.y) {
                    drawLayer(backdrop.layer)
                }
            }
            pageSize = recSize
            pageAt = at
            pageSource = backdrop.layer
            pageVersion = version
            pageDark = dark
        }

        body.begin()
        body.set("origin", room, room)
        body.set("shape", shape.left, shape.top, shape.right, shape.bottom)
        body.set("radius", radius)
        body.set("bevel", material.bevel.toPx())
        body.set("refraction", bend)
        body.set("falloff", material.falloff)
        body.set("dispersion", material.dispersion)
        body.set("tint", material.tint.red, material.tint.green, material.tint.blue, material.tintAmount)
        body.set("edge", material.edge)
        body.set("rim", material.rim)
        body.set("specular", material.specular)
        body.set("hairline", material.hairline, material.farHairline)
        body.set("lineWidth", material.hairlineWidth.toPx())
        body.set("keyLight", lighting.keyLight.x, lighting.keyLight.y, KeyLightHeight)
        body.set("lamp", lighting.lamp.x, lighting.lamp.y, lighting.lampOn, material.lampReach.toPx())
        body.set("lampColor", lighting.lampColor.red, lighting.lampColor.green, lighting.lampColor.blue)
        body.setSelection(lighting)
        body.set("selColor", lighting.selectionColor.red, lighting.selectionColor.green, lighting.selectionColor.blue)
        body.set("dark", if (dark) 1f else 0f)

        layer.renderEffect = body.effect()
        if (recSize != bodySize) {
            layer.record(recSize) { drawLayer(page) }
            bodySize = recSize
        }
        translate(-room, -room) { drawLayer(layer) }
    }

    fun ink(
        density: Density,
        material: GlassMaterial,
        lighting: GlassLighting,
        shape: Rect,
        radius: Float
    ): androidx.compose.ui.graphics.RenderEffect = with(density) {
        ink.begin()
        ink.set("shape", shape.left, shape.top, shape.right, shape.bottom)
        ink.set("radius", radius)
        ink.set("bevel", material.bevel.toPx())
        ink.set("refraction", material.refraction.toPx() * material.inkDepth)
        ink.set("reflection", material.inkReflection)
        ink.set("lamp", lighting.lamp.x, lighting.lamp.y, lighting.lampOn, material.lampReach.toPx())
        ink.set("lampColor", lighting.lampColor.red, lighting.lampColor.green, lighting.lampColor.blue)
        ink.set("lampInk", lighting.lampInk.red, lighting.lampInk.green, lighting.lampInk.blue)
        ink.setSelection(lighting)
        ink.set("selInk", lighting.selectionInk.red, lighting.selectionInk.green, lighting.selectionInk.blue)
        ink.set("glow", material.inkGlow.toPx())
        ink.effect()
    }

    private fun Program.setSelection(lighting: GlassLighting) {
        val s = lighting.selection
        set("sel", s.left, s.top, s.right, s.bottom)
        set("selOn", if (s.width > 0f && s.height > 0f) lighting.selectionOn else 0f)
    }
}

@RequiresApi(33)
private class Program(private val shader: RuntimeShader) {
    private val last = FloatArray(MaxValues)
    private var count = 0
    private var changed = true
    private var effect: androidx.compose.ui.graphics.RenderEffect? = null

    fun begin() {
        count = 0
    }

    private fun note(value: Float) {
        val safe = if (value.isFinite()) value else 0f
        if (last[count] != safe) {
            last[count] = safe
            changed = true
        }
        count++
    }

    fun set(name: String, a: Float) {
        note(a)
        shader.setFloatUniform(name, a)
    }

    fun set(name: String, a: Float, b: Float) {
        note(a); note(b)
        shader.setFloatUniform(name, a, b)
    }

    fun set(name: String, a: Float, b: Float, c: Float) {
        note(a); note(b); note(c)
        shader.setFloatUniform(name, a, b, c)
    }

    fun set(name: String, a: Float, b: Float, c: Float, d: Float) {
        note(a); note(b); note(c); note(d)
        shader.setFloatUniform(name, a, b, c, d)
    }

    fun effect(): androidx.compose.ui.graphics.RenderEffect {
        val made = effect
        if (made != null && !changed) return made
        changed = false
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
            .asComposeRenderEffect()
            .also { effect = it }
    }

    private companion object {
        const val MaxValues = 64
    }
}

/**
 * Cached geometry, gradients, and Tier 2 blur state so fallback & lightweight glass cards
 * perform zero allocations inside DrawScope and never re-blur static backdrops every frame.
 */
private class FallbackRenderCache {
    val roundedPath = Path()
    private var pathShape: Rect = Rect.Zero
    private var pathRadius: Float = -1f

    // Cached brushes
    private var brushShape: Rect = Rect.Zero
    private var brushDark: Boolean? = null
    private var brushTint: Color = Color.Unspecified
    private var brushAccent: Color? = null
    private var brushHasBlur: Boolean? = null
    private var brushHairline: Float = -1f

    var bodyBrush: Brush? = null
    var sheenBrush: Brush? = null
    var borderBrush: Brush? = null
    var cachedSheenHeight: Float = 0f

    // Tier 2 API 31-32 RenderEffect & offscreen record cache
    private var lastFrostPx: Float = -1f
    var blurEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var recordedSize: IntSize = IntSize.Zero
    private var recordedAt: Offset = Offset.Unspecified
    private var recordedSource: GraphicsLayer? = null
    private var recordedVersion: Int = -1
    private var recordedDark: Boolean? = null

    fun pathFor(shape: Rect, radius: Float): Path {
        if (shape != pathShape || radius != pathRadius) {
            pathShape = shape
            pathRadius = radius
            roundedPath.rewind()
            roundedPath.addRoundRect(RoundRect(shape, CornerRadius(radius)))
        }
        return roundedPath
    }

    fun ensureBrushes(
        shape: Rect,
        sheenHeight: Float,
        dark: Boolean,
        material: GlassMaterial,
        accentColor: Color?,
        hasBlurBackdrop: Boolean
    ) {
        if (bodyBrush != null &&
            brushShape == shape &&
            brushDark == dark &&
            brushTint == material.tint &&
            brushAccent == accentColor &&
            brushHasBlur == hasBlurBackdrop &&
            brushHairline == material.hairline &&
            cachedSheenHeight == sheenHeight
        ) {
            return
        }
        brushShape = shape
        brushDark = dark
        brushTint = material.tint
        brushAccent = accentColor
        brushHasBlur = hasBlurBackdrop
        brushHairline = material.hairline
        cachedSheenHeight = sheenHeight

        val topAlpha = if (hasBlurBackdrop) {
            (material.tintAmount + 0.14f).coerceIn(0.32f, 0.72f)
        } else {
            GlassTokens.surfaceTopAlpha(dark, elevated = accentColor != null)
        }
        val bottomAlpha = if (hasBlurBackdrop) {
            (material.tintAmount + 0.06f).coerceIn(0.24f, 0.66f)
        } else {
            GlassTokens.surfaceBottomAlpha(dark, elevated = accentColor != null)
        }

        bodyBrush = Brush.verticalGradient(
            colors = listOf(
                material.tint.copy(alpha = topAlpha),
                material.tint.copy(alpha = bottomAlpha)
            ),
            startY = shape.top,
            endY = shape.bottom
        )
        sheenBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = GlassTokens.specularSheenAlpha(dark)),
                Color.Transparent
            ),
            startY = shape.top,
            endY = shape.top + sheenHeight
        )
        val borderColors = if (accentColor != null) {
            listOf(
                Color.White.copy(alpha = if (dark) 0.30f else 0.78f),
                accentColor.copy(alpha = if (dark) 0.36f else 0.38f),
                accentColor.copy(alpha = 0.12f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = GlassTokens.edgeHighlightAlpha(dark)),
                Color.White.copy(alpha = if (dark) 0.12f else 0.38f),
                Color.White.copy(alpha = GlassTokens.borderBottomAlpha(dark))
            )
        }
        borderBrush = Brush.verticalGradient(
            colors = borderColors,
            startY = shape.top,
            endY = shape.bottom
        )
    }

    @RequiresApi(31)
    fun ensureBlurEffect(frostPx: Float): androidx.compose.ui.graphics.RenderEffect? {
        if (frostPx != lastFrostPx) {
            lastFrostPx = frostPx
            blurEffect = if (frostPx > 0.5f) {
                RenderEffect.createBlurEffect(frostPx, frostPx, Shader.TileMode.CLAMP).asComposeRenderEffect()
            } else {
                null
            }
        }
        return blurEffect
    }

    fun shouldRecordTier2(
        intSize: IntSize,
        at: Offset,
        source: GraphicsLayer,
        version: Int,
        dark: Boolean
    ): Boolean {
        if (intSize == recordedSize &&
            at == recordedAt &&
            source === recordedSource &&
            version == recordedVersion &&
            dark == recordedDark
        ) {
            return false
        }
        recordedSize = intSize
        recordedAt = at
        recordedSource = source
        recordedVersion = version
        recordedDark = dark
        return true
    }
}

/**
 * Progressive Glass Renderer (Tier 2 API 31–32 cached RenderEffect & Tier 3 / lightweight translucent glass).
 *
 * Strictly zero black rectangular artifacts and zero per-frame Path/Brush/BlurEffect allocations.
 */
private fun DrawScope.drawProgressiveFallbackGlass(
    cache: FallbackRenderCache,
    layer: GraphicsLayer?,
    backdrop: GlassBackdrop?,
    origin: Offset,
    material: GlassMaterial,
    lighting: GlassLighting,
    shape: Rect,
    radius: Float,
    dark: Boolean,
    accentColor: Color?
) {
    val corner = CornerRadius(radius)
    val hasBlurBackdrop = Build.VERSION.SDK_INT >= 31 && backdrop != null && layer != null

    // Tier 2 (API 31–32): Cached RenderEffect blur sampled from backdrop (only re-recorded if layout/backdrop changed)
    if (hasBlurBackdrop && backdrop != null && layer != null) {
        val frostPx = max(material.frost.toPx(), 10.dp.toPx()).coerceAtMost(24.dp.toPx())
        layer.renderEffect = cache.ensureBlurEffect(frostPx)
        val at = origin - backdrop.origin
        val intSize = IntSize(
            ceil(size.width).toInt().coerceAtLeast(1),
            ceil(size.height).toInt().coerceAtLeast(1)
        )
        if (cache.shouldRecordTier2(intSize, at, backdrop.layer, backdrop.version, dark)) {
            layer.record(intSize) {
                drawRect(color = backdropBaseColor(dark))
                translate(-at.x, -at.y) { drawLayer(backdrop.layer) }
            }
        }
        clipPath(cache.pathFor(shape, radius)) {
            drawLayer(layer)
        }
    }

    val sheenHeight = (shape.height * 0.42f).coerceAtMost(26.dp.toPx())
    cache.ensureBrushes(shape, sheenHeight, dark, material, accentColor, hasBlurBackdrop)

    cache.bodyBrush?.let { bodyBrush ->
        drawRoundRect(
            brush = bodyBrush,
            topLeft = shape.topLeft,
            size = shape.size,
            cornerRadius = corner
        )
    }

    cache.sheenBrush?.let { sheenBrush ->
        drawRoundRect(
            brush = sheenBrush,
            topLeft = shape.topLeft,
            size = Size(shape.width, sheenHeight),
            cornerRadius = corner
        )
    }

    // Integrated selection light capsule
    if (lighting.selectionOn > 0f && lighting.selection.width > 0f) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    lighting.selectionColor.copy(alpha = 0.88f * lighting.selectionOn),
                    lighting.selectionColor.copy(alpha = 0.72f * lighting.selectionOn)
                ),
                startY = lighting.selection.top,
                endY = lighting.selection.bottom
            ),
            topLeft = lighting.selection.topLeft,
            size = lighting.selection.size,
            cornerRadius = CornerRadius(lighting.selection.height / 2f)
        )
    }

    // Touch lamp radial illumination clipped strictly to rounded corners
    if (lighting.lampOn > 0f && material.lampReach > 0.dp) {
        clipPath(cache.pathFor(shape, radius)) {
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lighting.lampColor.copy(alpha = 0.22f * lighting.lampOn),
                        Color.Transparent
                    ),
                    center = lighting.lamp,
                    radius = material.lampReach.toPx() * 1.4f
                ),
                topLeft = shape.topLeft,
                size = shape.size,
                cornerRadius = corner
            )
        }
    }

    cache.borderBrush?.let { borderBrush ->
        drawRoundRect(
            brush = borderBrush,
            topLeft = shape.topLeft,
            size = shape.size,
            cornerRadius = corner,
            style = Stroke(width = material.hairlineWidth.toPx().coerceAtLeast(1f))
        )
    }
}

/**
 * Interactive finger light that tracks press & drag gestures inside a glass surface
 * without consuming child clicks or slider drags.
 */
@Stable
class GlassLamp internal constructor() {
    val x: Animatable<Float, AnimationVector1D> = Animatable(0f)
    val y: Animatable<Float, AnimationVector1D> = Animatable(0f)
    val on: Animatable<Float, AnimationVector1D> = Animatable(0f)

    fun press(at: Offset, scope: CoroutineScope) {
        val glide = on.value > 0f
        scope.launch { if (glide) x.animateTo(at.x, LampFollow) else x.snapTo(at.x) }
        scope.launch { if (glide) y.animateTo(at.y, LampFollow) else y.snapTo(at.y) }
        scope.launch { on.animateTo(1f, LampIn) }
    }

    fun move(at: Offset, scope: CoroutineScope) {
        scope.launch { x.animateTo(at.x, LampFollow) }
        scope.launch { y.animateTo(at.y, LampFollow) }
    }

    fun release(scope: CoroutineScope) {
        scope.launch { on.animateTo(0f, LampOut) }
    }

    companion object {
        private val LampFollow = spring<Float>(dampingRatio = 0.9f, stiffness = 900f)
        private val LampIn = tween<Float>(durationMillis = 90)
        private val LampOut = tween<Float>(durationMillis = 420)
    }
}

@Composable
fun rememberGlassLamp(): GlassLamp = remember { GlassLamp() }

@Composable
fun Modifier.glassLampFollowsFinger(lamp: GlassLamp): Modifier {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberPrefersReducedMotion()
    if (reducedMotion) return this
    return this.pointerInput(lamp) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            lamp.press(down.position, scope)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                lamp.move(change.position, scope)
            }
            lamp.release(scope)
        }
    }
}

/**
 * Core compose-glass [GlassSurface] container.
 *
 * Uses [GlassBodyShader] + [GlassInkShader] over [backdrop] on API 33+,
 * RenderEffect blur over [backdrop] on API 31–32, and translucent multi-pass glass on API 24–30.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = LocalAmbientGlassBackdrop.current,
    material: GlassMaterial = GlassMaterial.clear(dark = isAppDarkTheme()),
    cornerRadius: Dp? = 22.dp,
    lamp: GlassLamp? = null,
    dark: Boolean = isAppDarkTheme(),
    accentColor: Color? = null,
    lampInk: Color = Color.Unspecified,
    engravedInk: Boolean = true,
    body: () -> Boolean = { true },
    lighting: (GlassLighting.(Size) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val painter = rememberGlassPainter(needsBackdropLayer = backdrop != null)
    val roomLight = if (backdrop != null) LocalTiltKeyLight.current else null
    val clipShape = if (cornerRadius == null) CircleShape else RoundedCornerShape(cornerRadius)
    val effectiveInk = when {
        lampInk != Color.Unspecified -> lampInk
        dark -> Color.White
        else -> Color(0xFF007A8A)
    }

    fun GlassLighting.applyAll(size: Size) {
        if (roomLight != null) {
            keyLight = roomLight()
        }
        lamp?.let {
            this.lamp = Offset(it.x.value, it.y.value)
            lampOn = it.on.value
        }
        this.lampInk = effectiveInk
        lighting?.invoke(this, size)
    }

    val boxModifier = modifier
        .glassPosition(painter, trackOrigin = backdrop != null)
        .drawBehind {
            if (!body()) return@drawBehind
            val radius = cornerRadius?.toPx()?.coerceAtMost(size.minDimension / 2f)
                ?: (size.minDimension / 2f)
            painter.light { applyAll(size) }
            with(painter) {
                drawBody(
                    backdrop = backdrop,
                    material = material,
                    shape = Rect(Offset.Zero, size),
                    radius = radius,
                    dark = dark,
                    accentColor = accentColor
                )
            }
        }
        .let { m ->
            if (engravedInk && backdrop != null && Build.VERSION.SDK_INT >= 33) {
                m.graphicsLayer {
                    val radius = cornerRadius?.toPx()?.coerceAtMost(size.minDimension / 2f)
                        ?: (size.minDimension / 2f)
                    painter.light { applyAll(size) }
                    renderEffect = painter.inkEffect(this, material, Rect(Offset.Zero, size), radius, enabled = true)
                }
            } else {
                m
            }
        }
        .clip(clipShape)

    Box(
        modifier = boxModifier,
        content = content
    )
}
