/*
 * Copyright (c) 2026 lzq20121022-tech (Reference WebGL2 spring, touch-glow, and optical glass pipeline:
 * https://github.com/lzq20121022-tech/the-best-liquid-glass, MIT License)
 * Native Android Kotlin + Jetpack Compose + AGSL GraphicsLayer adaptation by Nine Moons Music.
 */
package com.ninemoonsmusic.dbmeter.ui.liquidglass

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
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
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.glass.rememberPrefersReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Hardware-backed Glass backdrop holding a shared [GraphicsLayer] (`RenderNode` on API 29+)
 * plus a non-Snapshot frame counter and acyclic [invalidateDraw] notification list so
 * live scrolling pages can update downstream glass surfaces without triggering recomposition.
 */
@Stable
class NativeGlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal var version by mutableIntStateOf(0)
    @Volatile
    internal var frameId: Long = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var notifyPosted = false
    private val redrawCallbacks = mutableListOf<() -> Unit>()
    private val dispatchRedraw = Runnable {
        notifyPosted = false
        for (i in 0 until redrawCallbacks.size) {
            redrawCallbacks[i].invoke()
        }
    }

    internal fun addRedrawCallback(callback: () -> Unit) {
        if (!redrawCallbacks.contains(callback)) {
            redrawCallbacks.add(callback)
        }
    }

    internal fun removeRedrawCallback(callback: () -> Unit) {
        redrawCallbacks.remove(callback)
    }

    internal fun notifyRedraw() {
        if (!notifyPosted && redrawCallbacks.isNotEmpty()) {
            notifyPosted = true
            mainHandler.post(dispatchRedraw)
        }
    }
}

val LocalNativeGlassBackdrop = staticCompositionLocalOf<NativeGlassBackdrop?> { null }

@Composable
fun rememberNativeGlassBackdrop(): NativeGlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { NativeGlassBackdrop(layer) }
}

private class NativeBackdropRecordCache {
    var recordedSize: IntSize = IntSize.Zero
    var recordedKey: Any? = Any()
}

/**
 * Records the Layer-0 background ONCE per layout size or [stateKey] (theme) change so
 * downstream Regular, Clear, and Crystal AGSL glass elements sample rich detail without
 * paying per-frame full-screen FBO re-recording costs during 10 Hz meter updates.
 */
fun Modifier.nativeGlassBackdropStatic(
    backdrop: NativeGlassBackdrop,
    stateKey: Any? = null
): Modifier = composed {
    val cache = remember { NativeBackdropRecordCache() }
    this
        .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            val w = ceil(size.width).toInt().coerceAtLeast(1)
            val h = ceil(size.height).toInt().coerceAtLeast(1)
            val currentSize = IntSize(w, h)
            if (cache.recordedSize != currentSize || cache.recordedKey != stateKey) {
                backdrop.layer.record { this@drawWithContent.drawContent() }
                cache.recordedSize = currentSize
                cache.recordedKey = stateKey
                backdrop.version++
                backdrop.frameId++
            }
            drawLayer(backdrop.layer)
        }
}

private class LiveStripState {
    var rootOrigin: Offset = Offset.Zero
}

/**
 * Captures the live scene directly behind the floating navigation dock without wrapping the entire
 * screen in a full-screen offscreen FBO. When [enabled] is false (e.g., full-screen News or Intro),
 * draws page content directly with zero offscreen overhead. When [bottomCaptureHeight] is specified,
 * draws page content directly to the window and records only the bottom strip (`bottomCaptureHeight`)
 * into [backdrop.layer] so offscreen gauges/cards above the dock are culled automatically.
 */
fun Modifier.nativeGlassBackdropLive(
    backdrop: NativeGlassBackdrop,
    enabled: Boolean = true,
    bottomCaptureHeight: Dp = Dp.Unspecified
): Modifier = composed {
    if (!enabled) return@composed this
    val stripState = remember { LiveStripState() }
    this
        .onGloballyPositioned { coords ->
            stripState.rootOrigin = coords.positionInRoot()
            if (bottomCaptureHeight == Dp.Unspecified) {
                backdrop.origin = stripState.rootOrigin
            }
        }
        .drawWithContent {
            val w = ceil(size.width).toInt().coerceAtLeast(1)
            val h = ceil(size.height).toInt().coerceAtLeast(1)
            if (bottomCaptureHeight == Dp.Unspecified) {
                backdrop.origin = stripState.rootOrigin
                backdrop.layer.record(IntSize(w, h)) {
                    this@drawWithContent.drawContent()
                }
                backdrop.frameId++
                drawLayer(backdrop.layer)
                backdrop.notifyRedraw()
            } else {
                // Draw the entire screen directly to window without full-screen FBO stall
                this@drawWithContent.drawContent()
                val stripH = ceil(bottomCaptureHeight.toPx()).toInt().coerceIn(1, h)
                val stripTopY = (h - stripH).coerceAtLeast(0).toFloat()
                backdrop.origin = Offset(stripState.rootOrigin.x, stripState.rootOrigin.y + stripTopY)
                backdrop.layer.record(IntSize(w, stripH)) {
                    translate(0f, -stripTopY) {
                        this@drawWithContent.drawContent()
                    }
                }
                backdrop.frameId++
                backdrop.notifyRedraw()
            }
        }
}

/**
 * Registers this node to redraw whenever [backdrop] records a new frame from underlying content.
 */
fun Modifier.liquidGlassInvalidateTarget(
    backdrop: NativeGlassBackdrop?
): Modifier = if (backdrop == null) this else this then GlassInvalidateElement(backdrop)

private data class GlassInvalidateElement(
    val backdrop: NativeGlassBackdrop
) : ModifierNodeElement<GlassInvalidateNode>() {
    override fun create(): GlassInvalidateNode = GlassInvalidateNode(backdrop)
    override fun update(node: GlassInvalidateNode) {
        node.updateBackdrop(backdrop)
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlassInvalidateTarget"
    }
}

private class GlassInvalidateNode(
    private var backdrop: NativeGlassBackdrop
) : Modifier.Node(), DrawModifierNode {
    private val callback: () -> Unit = { invalidateDraw() }

    override fun onAttach() {
        backdrop.addRedrawCallback(callback)
    }

    fun updateBackdrop(next: NativeGlassBackdrop) {
        if (next !== backdrop) {
            backdrop.removeRedrawCallback(callback)
            backdrop = next
            if (isAttached) {
                backdrop.addRedrawCallback(callback)
            }
        }
    }

    override fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.draw() {
        drawContent()
    }

    override fun onDetach() {
        backdrop.removeRedrawCallback(callback)
    }
}

/**
 * Layer-0 Optical Acoustic Wallpaper Canvas.
 *
 * Supplies rich organic cyan/teal/violet liquid color blooms paired with subtle harmonic curves
 * and faint radial acoustic guides so Crystal/Clear/Regular rims physically bend, refract,
 * and chromatically disperse background lines without reducing typography contrast.
 */
@Composable
fun NativeLiquidGlassBackground(
    dark: Boolean,
    modifier: Modifier = Modifier
) {
    val baseBg = if (dark) NativeLiquidGlassTokens.DarkBackdropBase else NativeLiquidGlassTokens.LightBackdropBase
    val cyan = if (dark) NativeLiquidGlassTokens.CyanAccent else NativeLiquidGlassTokens.LightCyanAccent
    val teal = NativeLiquidGlassTokens.TealAccent
    val violet = NativeLiquidGlassTokens.VioletAccent

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height

                val topRightCenter = Offset(w * 0.82f, h * 0.16f)
                val topRightRadius = maxOf(w, h) * 0.56f
                val topRightBrush = Brush.radialGradient(
                    colors = listOf(
                        cyan.copy(alpha = if (dark) 0.24f else 0.19f),
                        teal.copy(alpha = if (dark) 0.10f else 0.08f),
                        Color.Transparent
                    ),
                    center = topRightCenter,
                    radius = topRightRadius
                )

                val midLeftCenter = Offset(w * 0.14f, h * 0.48f)
                val midLeftRadius = maxOf(w, h) * 0.52f
                val midLeftBrush = Brush.radialGradient(
                    colors = listOf(
                        violet.copy(alpha = if (dark) 0.20f else 0.14f),
                        cyan.copy(alpha = if (dark) 0.07f else 0.05f),
                        Color.Transparent
                    ),
                    center = midLeftCenter,
                    radius = midLeftRadius
                )

                val bottomRightCenter = Offset(w * 0.68f, h * 0.86f)
                val bottomRightRadius = maxOf(w, h) * 0.50f
                val bottomRightBrush = Brush.radialGradient(
                    colors = listOf(
                        teal.copy(alpha = if (dark) 0.20f else 0.15f),
                        violet.copy(alpha = if (dark) 0.08f else 0.05f),
                        Color.Transparent
                    ),
                    center = bottomRightCenter,
                    radius = bottomRightRadius
                )

                // Harmonic optical lines behind lenses so Snell rim refraction & chromatic dispersion shine
                val ribbonColor = cyan.copy(alpha = if (dark) 0.105f else 0.115f)
                val violetRibbonColor = violet.copy(alpha = if (dark) 0.08f else 0.08f)
                val ribbonStroke = Stroke(width = 1.6.dp.toPx())
                val fineStroke = Stroke(width = 1.0.dp.toPx())

                val ribbons = List(6) { band ->
                    val baseY = h * (0.14f + band * 0.15f)
                    val amp = h * (0.025f + (band % 2) * 0.012f)
                    Path().apply {
                        var x = -16f
                        moveTo(x, baseY)
                        while (x <= w + 24f) {
                            val phase = (x / w.coerceAtLeast(1f)) * 2.5f * PI.toFloat() + band * 1.15f
                            lineTo(x, baseY + amp * sin(phase))
                            x += 20f
                        }
                    }
                }

                val contourCenter = Offset(w * 0.50f, h * 0.34f)
                val contourRadii = List(5) { idx -> (w * (0.20f + idx * 0.13f)) }

                onDrawBehind {
                    drawRect(color = baseBg)
                    drawCircle(brush = topRightBrush, radius = topRightRadius, center = topRightCenter)
                    drawCircle(brush = midLeftBrush, radius = midLeftRadius, center = midLeftCenter)
                    drawCircle(brush = bottomRightBrush, radius = bottomRightRadius, center = bottomRightCenter)

                    ribbons.forEachIndexed { idx, path ->
                        drawPath(
                            path = path,
                            color = if (idx % 2 == 0) ribbonColor else violetRibbonColor,
                            style = ribbonStroke
                        )
                    }

                    contourRadii.forEach { radius ->
                        drawCircle(
                            color = ribbonColor.copy(alpha = ribbonColor.alpha * 0.65f),
                            radius = radius,
                            center = contourCenter,
                            style = fineStroke
                        )
                    }
                }
            }
    )
}

/**
 * Per-element interactive touch glow, spring press state, and gesture-driven jelly distortion controller.
 */
@Stable
class LiquidTouchState internal constructor() {
    val glowX: Animatable<Float, AnimationVector1D> = Animatable(0f)
    val glowY: Animatable<Float, AnimationVector1D> = Animatable(0f)
    val glowIntensity: Animatable<Float, AnimationVector1D> = Animatable(0f)
    var jellyAngleRad by mutableFloatStateOf(0f)
    val jellyStretch: Animatable<Float, AnimationVector1D> = Animatable(0f)

    fun onPress(at: Offset, scope: CoroutineScope) {
        val glide = glowIntensity.value > 0.05f
        scope.launch { if (glide) glowX.animateTo(at.x, GlowFollowSpec) else glowX.snapTo(at.x) }
        scope.launch { if (glide) glowY.animateTo(at.y, GlowFollowSpec) else glowY.snapTo(at.y) }
        scope.launch { glowIntensity.animateTo(1f, GlowInSpec) }
    }

    fun onDragDelta(at: Offset, delta: Offset, jellyMul: Float, scope: CoroutineScope) {
        scope.launch { glowX.animateTo(at.x, GlowFollowSpec) }
        scope.launch { glowY.animateTo(at.y, GlowFollowSpec) }
        val speed = hypot(delta.x, delta.y)
        if (speed > 0.5f && jellyMul > 0.01f) {
            jellyAngleRad = atan2(delta.y, delta.x)
            val target = (speed * 0.008f * jellyMul).coerceAtMost(NativeLiquidGlassTokens.MaxJellyStretch)
            scope.launch { jellyStretch.animateTo(target, JellySpec) }
        }
    }

    fun onRelease(scope: CoroutineScope) {
        scope.launch { glowIntensity.animateTo(0f, GlowOutSpec) }
        scope.launch { jellyStretch.animateTo(0f, JellySpringBackSpec) }
    }

    companion object {
        private val GlowFollowSpec = spring<Float>(dampingRatio = 0.88f, stiffness = 850f)
        private val GlowInSpec = tween<Float>(durationMillis = 85)
        private val GlowOutSpec = tween<Float>(durationMillis = 360)
        private val JellySpec = spring<Float>(dampingRatio = 0.72f, stiffness = 500f)
        private val JellySpringBackSpec = spring<Float>(dampingRatio = 0.58f, stiffness = 360f)
    }
}

@Composable
fun rememberLiquidTouchState(): LiquidTouchState = remember { LiquidTouchState() }

@Composable
fun Modifier.liquidTouchFeedback(
    touchState: LiquidTouchState,
    jellyMultiplier: Float = 1f,
    enabled: Boolean = true
): Modifier {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberPrefersReducedMotion()
    if (!enabled || reducedMotion) return this
    return this.pointerInput(touchState, jellyMultiplier) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var prev = down.position
            touchState.onPress(prev, scope)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val pos = change.position
                val delta = pos - prev
                prev = pos
                touchState.onDragDelta(pos, delta, jellyMultiplier, scope)
            }
            touchState.onRelease(scope)
        }
    }
}

@Stable
class NativeGlassSelectionPlate internal constructor() {
    var selectionRect: Rect = Rect.Zero
    var selectionOn: Float = 0f
    var selectionColor: Color = NativeLiquidGlassTokens.CyanAccent
}

/**
 * Hardware-backed Optical Glass Painter supporting API 33+ AGSL Snell refraction,
 * API 31–32 RenderEffect frosted fallback, and API 24–30 optical multi-pass Canvas fallback.
 */
@Stable
internal class NativeLiquidGlassPainter(
    private val layer: GraphicsLayer?,
    private val page: GraphicsLayer?,
    private val enableAgsl: Boolean
) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal val selectionPlate = NativeGlassSelectionPlate()

    private val programs: NativeAgslExecutor? =
        if (enableAgsl && Build.VERSION.SDK_INT >= 33 && SharedNativeAgslPrograms.compileResult.isSuccess) {
            runCatching { NativeAgslExecutor() }.getOrNull()
        } else {
            null
        }

    private val fallbackCache = NativeFallbackCache()

    fun DrawScope.drawGlass(
        backdrop: NativeGlassBackdrop?,
        spec: NativeGlassSpec,
        cornerRadiusPx: Float,
        dark: Boolean,
        touchState: LiquidTouchState?,
        accentColor: Color?
    ) {
        if (size.width <= 0f || size.height <= 0f) return
        val shape = Rect(Offset.Zero, size)
        val exec = programs
        if (Build.VERSION.SDK_INT >= 33 && exec != null && backdrop != null && layer != null && page != null) {
            with(exec) {
                drawAgsl(
                    layer = layer,
                    page = page,
                    backdrop = backdrop,
                    origin = origin,
                    spec = spec,
                    shape = shape,
                    cornerRadiusPx = cornerRadiusPx,
                    dark = dark,
                    touchState = touchState,
                    selection = selectionPlate
                )
            }
        } else {
            drawProgressiveFallback(
                cache = fallbackCache,
                layer = layer,
                backdrop = backdrop,
                origin = origin,
                spec = spec,
                shape = shape,
                cornerRadiusPx = cornerRadiusPx,
                dark = dark,
                touchState = touchState,
                selection = selectionPlate,
                accentColor = accentColor
            )
        }
    }
}

@Composable
internal fun rememberNativeGlassPainter(useLiveBackdrop: Boolean): NativeLiquidGlassPainter {
    val hasAgsl = useLiveBackdrop && Build.VERSION.SDK_INT >= 33
    val hasRenderEffect = useLiveBackdrop && Build.VERSION.SDK_INT >= 31
    val layer = if (hasRenderEffect) rememberGraphicsLayer() else null
    val page = if (hasAgsl) rememberGraphicsLayer() else null
    return remember(layer, page, hasAgsl) {
        NativeLiquidGlassPainter(layer = layer, page = page, enableAgsl = hasAgsl)
    }
}

@RequiresApi(33)
private class NativeAgslExecutor {
    // Each painter owns a dedicated RuntimeShader instance (Skia shares compiled bytecode under the hood)
    // so concurrent composables never overwrite each other's per-element uniform state.
    private val shader = run {
        SharedNativeAgslPrograms.compileResult.getOrThrow()
        android.graphics.RuntimeShader(NativeLiquidGlassBodyShader)
    }
    private val lastUniforms = FloatArray(72)
    private var uniformCursor = 0
    private var uniformsDirty = true
    private var cachedEffect: androidx.compose.ui.graphics.RenderEffect? = null

    private var pageSize = IntSize.Zero
    private var pageAt = Offset.Unspecified
    private var pageSource: GraphicsLayer? = null
    private var pageVersion = -1
    private var pageFrameId = -1L
    private var pageDark: Boolean? = null
    private var lastFrostPx = -1f
    private var frostEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var bodyLayerSize = IntSize.Zero

    private var lastDispValue = -1f
    private var cachedWeights = NativeLiquidGlassTokens.buildFiveTapSpectralWeights(0.10f)

    private fun note(v: Float) {
        val safe = if (v.isFinite()) v else 0f
        if (lastUniforms[uniformCursor] != safe) {
            lastUniforms[uniformCursor] = safe
            uniformsDirty = true
        }
        uniformCursor++
    }

    private fun set4(name: String, a: Float, b: Float, c: Float, d: Float) {
        note(a); note(b); note(c); note(d)
        shader.setFloatUniform(name, a, b, c, d)
    }

    private fun set2(name: String, a: Float, b: Float) {
        note(a); note(b)
        shader.setFloatUniform(name, a, b)
    }

    fun DrawScope.drawAgsl(
        layer: GraphicsLayer,
        page: GraphicsLayer,
        backdrop: NativeGlassBackdrop,
        origin: Offset,
        spec: NativeGlassSpec,
        shape: Rect,
        cornerRadiusPx: Float,
        dark: Boolean,
        touchState: LiquidTouchState?,
        selection: NativeGlassSelectionPlate
    ) {
        val frostPx = spec.frost.toPx()
        // Only bypass the second RenderEffect.createBlurEffect FBO for clear-center dock/droplet optics (<= 2.2.dp),
        // keeping CLEAR (3.dp) and REGULAR (9.dp) cards on their existing cached RenderEffect path.
        val needsBlurFbo = spec.frost > 2.2.dp && frostPx > 0.5f
        val effectiveFrostPx = if (needsBlurFbo) frostPx else 0f
        val bendPx = spec.thickness.toPx() * spec.refractionScale
        val room = ceil(max(bendPx * 0.72f, spec.bezel.toPx() * 0.68f) + effectiveFrostPx * 2.5f + 8f)
        val recSize = IntSize(
            ceil(size.width + 2f * room).toInt().coerceAtLeast(1),
            ceil(size.height + 2f * room).toInt().coerceAtLeast(1)
        )

        if (effectiveFrostPx != lastFrostPx) {
            lastFrostPx = effectiveFrostPx
            frostEffect = if (needsBlurFbo) {
                RenderEffect.createBlurEffect(effectiveFrostPx, effectiveFrostPx, Shader.TileMode.CLAMP).asComposeRenderEffect()
            } else {
                null
            }
        }
        if (needsBlurFbo) {
            page.renderEffect = frostEffect
        }

        val at = origin - backdrop.origin
        val contentChanged = backdrop.version != pageVersion || backdrop.frameId != pageFrameId
        if (needsBlurFbo) {
            if (recSize != pageSize || at != pageAt || backdrop.layer !== pageSource || contentChanged || pageDark != dark) {
                val baseFill = if (dark) NativeLiquidGlassTokens.DarkBackdropBase else NativeLiquidGlassTokens.LightBackdropBase
                page.record(recSize) {
                    drawRect(color = baseFill)
                    translate(room - at.x, room - at.y) {
                        drawLayer(backdrop.layer)
                    }
                }
                pageSize = recSize
                pageAt = at
                pageSource = backdrop.layer
                pageVersion = backdrop.version
                pageFrameId = backdrop.frameId
                pageDark = dark
            }
        }

        if (spec.dispersion != lastDispValue) {
            lastDispValue = spec.dispersion
            cachedWeights = NativeLiquidGlassTokens.buildFiveTapSpectralWeights(spec.dispersion)
        }

        val angleRad = spec.lightAngleDeg * (PI.toFloat() / 180f)
        val lx = cos(angleRad)
        val ly = sin(angleRad)
        val dispActive = if (spec.dispersion > 0.005f && spec.dispersionSamples > 1) 1f else 0f

        uniformCursor = 0
        set2("origin", room, room)
        set4("bounds", shape.left, shape.top, shape.right, shape.bottom)
        set2("radii", cornerRadiusPx, spec.cornerExponent)
        set4(
            "jelly",
            touchState?.jellyAngleRad ?: 0f,
            touchState?.jellyStretch?.value ?: 0f,
            spec.zoom,
            if (spec.noInvert) 1f else 0f
        )
        set4("optics", spec.ior, spec.bezel.toPx(), spec.thickness.toPx(), spec.baseSlab.toPx())
        set4("optics2", spec.refractionScale, spec.profile.id.toFloat(), spec.dispersion, dispActive)
        set4("mat", spec.saturation, spec.brightness, spec.veil, spec.adaptIntensity)
        set4("tint", spec.tint.red, spec.tint.green, spec.tint.blue, spec.tintAmount)
        set4("lightDir", lx, ly, spec.rimIntensity, spec.rimWidth.toPx())
        set4("glareCfg", spec.glareIntensity, spec.glareReach.toPx(), spec.glareConvergence, spec.glareFar)
        set4("rimCfg", spec.rimFar, spec.fresnel, spec.contactShadow, if (dark) 1f else 0f)
        set4(
            "glow",
            touchState?.glowX?.value ?: 0f,
            touchState?.glowY?.value ?: 0f,
            (size.minDimension * 0.45f).coerceAtLeast(24f),
            touchState?.glowIntensity?.value ?: 0f
        )
        set4("selRect", selection.selectionRect.left, selection.selectionRect.top, selection.selectionRect.right, selection.selectionRect.bottom)
        set4("selStyle", selection.selectionOn, selection.selectionColor.red, selection.selectionColor.green, selection.selectionColor.blue)

        set4("disp0", cachedWeights[0], cachedWeights[1], cachedWeights[2], cachedWeights[3])
        set4("disp1", cachedWeights[4], cachedWeights[5], cachedWeights[6], cachedWeights[7])
        set4("disp2", cachedWeights[8], cachedWeights[9], cachedWeights[10], cachedWeights[11])
        set4("disp3", cachedWeights[12], cachedWeights[13], cachedWeights[14], cachedWeights[15])
        set4("disp4", cachedWeights[16], cachedWeights[17], cachedWeights[18], cachedWeights[19])

        val wasUniformsDirty = uniformsDirty
        if (cachedEffect == null || uniformsDirty) {
            uniformsDirty = false
            cachedEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
        layer.renderEffect = cachedEffect
        val layerNeedsRecord = recSize != bodyLayerSize || contentChanged || wasUniformsDirty || (!needsBlurFbo && at != pageAt)
        if (layerNeedsRecord) {
            if (needsBlurFbo) {
                layer.record(recSize) { drawLayer(page) }
            } else {
                val baseFill = if (dark) NativeLiquidGlassTokens.DarkBackdropBase else NativeLiquidGlassTokens.LightBackdropBase
                layer.record(recSize) {
                    drawRect(color = baseFill)
                    translate(room - at.x, room - at.y) {
                        drawLayer(backdrop.layer)
                    }
                }
                pageAt = at
                pageSource = backdrop.layer
                pageVersion = backdrop.version
                pageFrameId = backdrop.frameId
                pageDark = dark
            }
            bodyLayerSize = recSize
        }
        translate(-room, -room) { drawLayer(layer) }
    }
}

private class NativeFallbackCache {
    val clipPath = Path()
    private var clipShape: Rect = Rect.Zero
    private var clipRadius: Float = -1f

    private var cachedShape: Rect = Rect.Zero
    private var cachedDark: Boolean? = null
    private var cachedPreset: NativeLiquidGlassPreset? = null
    private var cachedAccent: Color? = null
    private var cachedBlur: Boolean? = null

    var bodyBrush: Brush? = null
    var fresnelRimBrush: Brush? = null
    var contactBrush: Brush? = null
    var specularGlareBrush: Brush? = null

    private var lastFrostPx = -1f
    var blurEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var recSize = IntSize.Zero
    private var recAt = Offset.Unspecified
    private var recSrc: GraphicsLayer? = null
    private var recVer = -1
    private var recFrameId = -1L
    private var recDark: Boolean? = null

    fun pathFor(shape: Rect, radius: Float): Path {
        if (shape != clipShape || radius != clipRadius) {
            clipShape = shape
            clipRadius = radius
            clipPath.rewind()
            clipPath.addRoundRect(RoundRect(shape, CornerRadius(radius)))
        }
        return clipPath
    }

    @RequiresApi(31)
    fun blurFor(frostPx: Float): androidx.compose.ui.graphics.RenderEffect? {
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

    fun shouldRecord(
        s: IntSize,
        at: Offset,
        src: GraphicsLayer,
        ver: Int,
        frameId: Long,
        dark: Boolean
    ): Boolean {
        if (s == recSize && at == recAt && src === recSrc && ver == recVer && frameId == recFrameId && dark == recDark) return false
        recSize = s; recAt = at; recSrc = src; recVer = ver; recFrameId = frameId; recDark = dark
        return true
    }

    fun ensureBrushes(
        shape: Rect,
        dark: Boolean,
        spec: NativeGlassSpec,
        accentColor: Color?,
        hasBlur: Boolean
    ) {
        if (bodyBrush != null && cachedShape == shape && cachedDark == dark && cachedPreset == spec.preset && cachedAccent == accentColor && cachedBlur == hasBlur) {
            return
        }
        cachedShape = shape
        cachedDark = dark
        cachedPreset = spec.preset
        cachedAccent = accentColor
        cachedBlur = hasBlur

        val topAlpha = when {
            hasBlur -> (spec.tintAmount + 0.10f).coerceIn(0.18f, 0.72f)
            spec.preset == NativeLiquidGlassPreset.CRYSTAL -> if (dark) 0.44f else 0.38f
            spec.preset == NativeLiquidGlassPreset.CLEAR -> if (dark) 0.60f else 0.70f
            else -> if (dark) 0.80f else 0.86f
        }
        val bottomAlpha = (topAlpha - 0.08f).coerceAtLeast(0.12f)
        val topCol = if (accentColor != null) lerp(spec.tint, accentColor, if (dark) 0.14f else 0.10f) else spec.tint

        bodyBrush = Brush.verticalGradient(
            colors = listOf(topCol.copy(alpha = topAlpha), spec.tint.copy(alpha = bottomAlpha)),
            startY = shape.top,
            endY = shape.bottom
        )

        val glarePeak = if (dark) 0.24f * spec.glareIntensity else 0.65f * spec.glareIntensity
        specularGlareBrush = Brush.linearGradient(
            0.0f to Color.White.copy(alpha = glarePeak),
            0.42f to Color.White.copy(alpha = glarePeak * 0.25f),
            1.0f to Color.Transparent,
            start = shape.topLeft,
            end = Offset(shape.right * 0.72f, shape.bottom * 0.60f)
        )

        val rimHighlight = if (dark) {
            Color.White.copy(alpha = (0.34f * spec.rimIntensity).coerceIn(0.15f, 0.55f))
        } else {
            Color.White.copy(alpha = (0.85f * spec.rimIntensity).coerceIn(0.45f, 0.95f))
        }
        val prismMid = if (spec.dispersion >= 0.08f) {
            NativeLiquidGlassTokens.CyanAccent.copy(alpha = if (dark) 0.42f else 0.34f)
        } else {
            (accentColor ?: Color.White).copy(alpha = if (dark) 0.22f else 0.26f)
        }
        val prismEnd = if (spec.preset == NativeLiquidGlassPreset.CRYSTAL) {
            NativeLiquidGlassTokens.VioletAccent.copy(alpha = if (dark) 0.40f else 0.30f)
        } else {
            (if (dark) Color.White else Color(0xFF10243C)).copy(alpha = if (dark) 0.16f else 0.24f)
        }

        fresnelRimBrush = Brush.linearGradient(
            0.0f to rimHighlight,
            0.48f to prismMid,
            1.0f to prismEnd,
            start = shape.topLeft,
            end = shape.bottomRight
        )

        val contactColor = if (dark) Color.Black.copy(alpha = 0.28f) else Color(0xFF0E2036).copy(alpha = 0.16f)
        contactBrush = Brush.verticalGradient(
            listOf(Color.Transparent, contactColor),
            startY = shape.top + shape.height * 0.55f,
            endY = shape.bottom
        )
    }
}

private fun DrawScope.drawProgressiveFallback(
    cache: NativeFallbackCache,
    layer: GraphicsLayer?,
    backdrop: NativeGlassBackdrop?,
    origin: Offset,
    spec: NativeGlassSpec,
    shape: Rect,
    cornerRadiusPx: Float,
    dark: Boolean,
    touchState: LiquidTouchState?,
    selection: NativeGlassSelectionPlate,
    accentColor: Color?
) {
    val corner = CornerRadius(cornerRadiusPx)
    val hasBlurBackdrop = Build.VERSION.SDK_INT >= 31 && backdrop != null && layer != null && spec.frost > 0.5.dp

    if (hasBlurBackdrop) {
        val checkedBackdrop = backdrop!!
        val checkedLayer = layer!!
        val frostPx = spec.frost.toPx().coerceIn(2f, 20.dp.toPx())
        checkedLayer.renderEffect = cache.blurFor(frostPx)
        val at = origin - checkedBackdrop.origin
        val intSize = IntSize(ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))
        if (cache.shouldRecord(intSize, at, checkedBackdrop.layer, checkedBackdrop.version, checkedBackdrop.frameId, dark)) {
            val baseFill = if (dark) NativeLiquidGlassTokens.DarkBackdropBase else NativeLiquidGlassTokens.LightBackdropBase
            checkedLayer.record(intSize) {
                drawRect(color = baseFill)
                translate(-at.x, -at.y) { drawLayer(checkedBackdrop.layer) }
            }
        }
        clipPath(cache.pathFor(shape, cornerRadiusPx)) {
            drawLayer(checkedLayer)
        }
    }

    cache.ensureBrushes(shape, dark, spec, accentColor, hasBlurBackdrop)
    cache.bodyBrush?.let {
        drawRoundRect(brush = it, topLeft = shape.topLeft, size = shape.size, cornerRadius = corner)
    }
    cache.specularGlareBrush?.let {
        drawRoundRect(brush = it, topLeft = shape.topLeft, size = shape.size, cornerRadius = corner)
    }
    cache.contactBrush?.let {
        drawRoundRect(brush = it, topLeft = shape.topLeft, size = shape.size, cornerRadius = corner)
    }

    if (selection.selectionOn > 0.01f && selection.selectionRect.width > 1f) {
        val sr = selection.selectionRect
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(
                    selection.selectionColor.copy(alpha = 0.42f * selection.selectionOn),
                    selection.selectionColor.copy(alpha = 0.22f * selection.selectionOn)
                ),
                startY = sr.top,
                endY = sr.bottom
            ),
            topLeft = sr.topLeft,
            size = sr.size,
            cornerRadius = CornerRadius(sr.height / 2f)
        )
    }

    val glowAlpha = touchState?.glowIntensity?.value ?: 0f
    if (glowAlpha > 0.01f) {
        clipPath(cache.pathFor(shape, cornerRadiusPx)) {
            drawRoundRect(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.22f * glowAlpha), Color.Transparent),
                    center = Offset(touchState?.glowX?.value ?: 0f, touchState?.glowY?.value ?: 0f),
                    radius = (size.minDimension * 0.55f).coerceAtLeast(32f)
                ),
                topLeft = shape.topLeft,
                size = shape.size,
                cornerRadius = corner
            )
        }
    }

    val rimStroke = spec.hairlineWidth.toPx().coerceAtLeast(1f)
    val halfStroke = rimStroke / 2f
    cache.fresnelRimBrush?.let {
        drawRoundRect(
            brush = it,
            topLeft = Offset(halfStroke, halfStroke),
            size = Size((size.width - rimStroke).coerceAtLeast(1f), (size.height - rimStroke).coerceAtLeast(1f)),
            cornerRadius = corner,
            style = Stroke(width = rimStroke)
        )
    }
}
