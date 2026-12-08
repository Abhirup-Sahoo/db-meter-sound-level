package com.ninemoonsmusic.dbmeter.ui.intro

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ninemoonsmusic.dbmeter.R
import com.ninemoonsmusic.dbmeter.ui.glass.rememberPrefersReducedMotion
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val IntroNavyBackground = Color(0xFF080E1A)
private val IntroDeepNavy = Color(0xFF050A14)
private const val TAG = "StartupIntro"

/**
 * Full-screen midnight-navy Liquid Glass cold-start intro.
 *
 * - Plays the approved `res/raw/intro_animation.mp4` video when available and hardware-decodable.
 * - Falls back automatically to the 4-stage native Compose Liquid Glass animation if the video asset
 *   is missing or fails to decode.
 * - Respects Android system reduced-motion settings cleanly.
 * - Provides an always-accessible `"Skip Intro"` glass capsule without delaying initialization.
 */
@Composable
fun StartupIntroOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reducedMotion = rememberPrefersReducedMotion()

    val videoResId = remember(context) {
        context.resources.getIdentifier("intro_animation", "raw", context.packageName)
    }
    var decoderFailed by remember { mutableStateOf(false) }
    var userSkipped by remember { mutableStateOf(false) }
    var isVideoRenderingReady by remember { mutableStateOf(false) }
    var completionDispatched by remember { mutableStateOf(false) }

    val finishIntro: () -> Unit = remember(onFinished) {
        {
            if (!completionDispatched) {
                completionDispatched = true
                StartupIntroSession.markCompleted()
                onFinished()
            }
        }
    }

    val mode = StartupIntroPolicy.resolvePlaybackMode(
        hasVideoAsset = videoResId != 0,
        decoderFailed = decoderFailed,
        reducedMotionEnabled = reducedMotion,
        userSkipped = userSkipped
    )

    LaunchedEffect(mode) {
        when (mode) {
            IntroPlaybackMode.SKIPPED -> finishIntro()
            IntroPlaybackMode.REDUCED_MOTION -> {
                delay(StartupIntroPolicy.REDUCED_MOTION_DURATION_MS)
                finishIntro()
            }
            IntroPlaybackMode.VIDEO -> {
                delay(StartupIntroPolicy.VIDEO_SAFETY_TIMEOUT_MS)
                finishIntro()
            }
            IntroPlaybackMode.COMPOSE_FALLBACK -> Unit
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IntroNavyBackground, IntroDeepNavy)
                )
            )
    ) {
        // Stable dark-navy poster layer visible immediately before first video frame decodes
        AnimatedVisibility(
            visible = mode != IntroPlaybackMode.VIDEO || !isVideoRenderingReady,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(240))
        ) {
            if (mode == IntroPlaybackMode.COMPOSE_FALLBACK) {
                ComposeLiquidGlassIntro(
                    onAnimationFinished = finishIntro,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ReducedMotionPosterIntro(
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (mode == IntroPlaybackMode.VIDEO && videoResId != 0) {
            IntroVideoSurface(
                rawResId = videoResId,
                onFirstFrameRendered = { isVideoRenderingReady = true },
                onVideoCompleted = finishIntro,
                onDecoderError = { reason ->
                    Log.w(TAG, "Intro video playback fallback triggered: $reason")
                    decoderFailed = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isVideoRenderingReady) 1f else 0f)
            )
        }

        // Top-right Liquid Glass Skip Intro pill
        val skipShape = RoundedCornerShape(24.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 14.dp, end = 16.dp)
                .clip(skipShape)
                .background(Color(0x6612223C), skipShape)
                .border(1.dp, ElectricCyan.copy(alpha = 0.42f), skipShape)
                .clickable { userSkipped = true }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Skip Intro",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                ),
                color = Color.White
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Skip Intro",
                tint = ElectricCyan,
                modifier = Modifier.size(15.dp)
            )
        }

        // Subtle footer branding bar during fallback/reduced-motion intro
        if (mode != IntroPlaybackMode.VIDEO || !isVideoRenderingReady) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 26.dp)
            ) {
                Text(
                    text = "dB METER – SOUND LEVEL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    ),
                    color = Color.White.copy(alpha = 0.62f)
                )
            }
        }
    }
}

@Composable
private fun IntroVideoSurface(
    rawResId: Int,
    onFirstFrameRendered: () -> Unit,
    onVideoCompleted: () -> Unit,
    onDecoderError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var activeSurfaceRef by remember { mutableStateOf<Surface?>(null) }

    DisposableEffect(rawResId) {
        onDispose {
            runCatching {
                mediaPlayerRef?.stop()
            }
            runCatching {
                mediaPlayerRef?.release()
            }
            mediaPlayerRef = null
            runCatching {
                activeSurfaceRef?.release()
            }
            activeSurfaceRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val surface = Surface(surfaceTexture)
                        activeSurfaceRef = surface
                        try {
                            val afd = context.resources.openRawResourceFd(rawResId)
                                ?: run {
                                    onDecoderError("openRawResourceFd returned null")
                                    return
                                }
                            val player = MediaPlayer()
                            mediaPlayerRef = player
                            afd.use { descriptor ->
                                player.setDataSource(
                                    descriptor.fileDescriptor,
                                    descriptor.startOffset,
                                    descriptor.length
                                )
                            }
                            player.setSurface(surface)
                            player.isLooping = false
                            player.setVolume(0f, 0f)
                            player.setOnVideoSizeChangedListener { mp, videoW, videoH ->
                                applyCenterCropMatrix(
                                    textureView = this@apply,
                                    viewWidth = this@apply.width.toFloat(),
                                    viewHeight = this@apply.height.toFloat(),
                                    videoWidth = videoW.toFloat(),
                                    videoHeight = videoH.toFloat()
                                )
                            }
                            player.setOnPreparedListener { mp ->
                                applyCenterCropMatrix(
                                    textureView = this@apply,
                                    viewWidth = this@apply.width.toFloat(),
                                    viewHeight = this@apply.height.toFloat(),
                                    videoWidth = mp.videoWidth.toFloat(),
                                    videoHeight = mp.videoHeight.toFloat()
                                )
                                mp.start()
                                onFirstFrameRendered()
                            }
                            player.setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                    onFirstFrameRendered()
                                }
                                false
                            }
                            player.setOnCompletionListener {
                                onVideoCompleted()
                            }
                            player.setOnErrorListener { _, what, extra ->
                                onDecoderError("MediaPlayer error what=$what extra=$extra")
                                true
                            }
                            player.prepareAsync()
                        } catch (t: Throwable) {
                            onDecoderError(t.message ?: t.javaClass.simpleName)
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val mp = mediaPlayerRef ?: return
                        applyCenterCropMatrix(
                            textureView = this@apply,
                            viewWidth = width.toFloat(),
                            viewHeight = height.toFloat(),
                            videoWidth = mp.videoWidth.toFloat(),
                            videoHeight = mp.videoHeight.toFloat()
                        )
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        runCatching { mediaPlayerRef?.release() }
                        mediaPlayerRef = null
                        runCatching { activeSurfaceRef?.release() }
                        activeSurfaceRef = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private fun applyCenterCropMatrix(
    textureView: TextureView,
    viewWidth: Float,
    viewHeight: Float,
    videoWidth: Float,
    videoHeight: Float
) {
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0f || videoHeight <= 0f) return
    val scaleX = viewWidth / videoWidth
    val scaleY = viewHeight / videoHeight
    val scale = max(scaleX, scaleY)
    val scaledWidth = scale * videoWidth
    val scaledHeight = scale * videoHeight
    val matrix = Matrix().apply {
        setScale(scaledWidth / viewWidth, scaledHeight / viewHeight, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}

@Composable
private fun ReducedMotionPosterIntro(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x4400E5FF), Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.42f
                ),
                radius = size.minDimension * 0.42f,
                center = center
            )
        }
        Image(
            painter = painterResource(id = R.drawable.ic_db_meter_logo),
            contentDescription = "dB Meter – Sound Level",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(124.dp)
                .clip(RoundedCornerShape(30.dp))
        )
    }
}

/**
 * 4-stage native Compose Liquid Glass animated fallback intro (0.0–3.8s):
 * 1) 0.0–0.8s: Midnight navy cyan spotlight + acoustic ripple
 * 2) 0.8–1.8s: Circular sound waveform + optical reflections
 * 3) 1.8–2.8s: Luminous green/cyan/yellow/orange/red decibel gauge + needle
 * 4) 2.8–3.8s: Center brand emblem settle
 */
@Composable
private fun ComposeLiquidGlassIntro(
    onAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val elapsedAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        elapsedAnim.animateTo(
            targetValue = StartupIntroPolicy.COMPOSE_INTRO_DURATION_MS.toFloat(),
            animationSpec = tween(
                durationMillis = StartupIntroPolicy.COMPOSE_INTRO_DURATION_MS.toInt(),
                easing = LinearEasing
            )
        )
        onAnimationFinished()
    }

    val state = StartupIntroPolicy.timelineAt(elapsedAnim.value.toLong())

    val gaugeColors = remember {
        listOf(
            Color(0xFF00E676),
            Color(0xFF00E5FF),
            Color(0xFFFFD54F),
            Color(0xFFFF9100),
            Color(0xFFFF5252)
        )
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)

            // Phase 1 (0.0–0.8s): Cyan illumination & expanding acoustic ripple
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricCyan.copy(alpha = 0.28f * state.centerGlowAlpha),
                        Color(0xFF1A4B84).copy(alpha = 0.14f * state.centerGlowAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.48f
                ),
                radius = minDim * 0.48f,
                center = center
            )
            if (state.rippleProgress > 0f && state.logoRevealAlpha < 1f) {
                val rippleAlpha = (1f - state.rippleProgress * 0.65f) * 0.55f
                drawCircle(
                    color = ElectricCyan.copy(alpha = rippleAlpha),
                    radius = minDim * (0.12f + 0.28f * state.rippleProgress),
                    center = center,
                    style = Stroke(width = 2.5f.dp.toPx())
                )
            }

            // Phase 2 (0.8–1.8s): Circular acoustic waveform + optical glass ring reflection
            if (state.waveformRingProgress > 0f) {
                val ringRadius = minDim * 0.30f
                val bars = 36
                for (i in 0 until bars) {
                    val fraction = i.toFloat() / bars.toFloat()
                    if (fraction > state.waveformRingProgress) break
                    val angleRad = (fraction * 2.0 * PI) - (PI / 2.0)
                    val amp = 10f.dp.toPx() * (0.4f + 0.6f * kotlin.math.abs(sin(angleRad * 3.0 + state.waveformRingProgress * 6.0)).toFloat())
                    val start = Offset(
                        x = center.x + (ringRadius - amp * 0.4f) * cos(angleRad).toFloat(),
                        y = center.y + (ringRadius - amp * 0.4f) * sin(angleRad).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (ringRadius + amp * 0.6f) * cos(angleRad).toFloat(),
                        y = center.y + (ringRadius + amp * 0.6f) * sin(angleRad).toFloat()
                    )
                    drawLine(
                        color = ElectricCyan.copy(alpha = 0.65f),
                        start = start,
                        end = end,
                        strokeWidth = 3f.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Phase 3 (1.8–2.8s): Semicircular luminous decibel gauge segments + needle
            if (state.gaugeSegmentProgress > 0f) {
                val arcRadius = minDim * 0.25f
                val arcRect = Size(arcRadius * 2f, arcRadius * 2f)
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val visibleSegments = (gaugeColors.size * state.gaugeSegmentProgress).coerceAtMost(gaugeColors.size.toFloat())
                gaugeColors.forEachIndexed { idx, segmentColor ->
                    val segAlpha = (visibleSegments - idx).coerceIn(0f, 1f)
                    if (segAlpha > 0f) {
                        val startAngle = 150f + idx * 48f
                        drawArc(
                            color = segmentColor.copy(alpha = 0.9f * segAlpha),
                            startAngle = startAngle,
                            sweepAngle = 40f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcRect,
                            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                val needleDeg = 150f + (240f * state.needleAngleFraction)
                val needleRad = needleDeg * (PI / 180.0)
                val needleEnd = Offset(
                    x = center.x + (arcRadius * 0.78f) * cos(needleRad).toFloat(),
                    y = center.y + (arcRadius * 0.78f) * sin(needleRad).toFloat()
                )
                drawLine(
                    color = Color(0xFFFF9100),
                    start = center,
                    end = needleEnd,
                    strokeWidth = 3.5f.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Phase 4 (2.8–3.8s): Centered official dB Meter emblem settle
        if (state.logoRevealAlpha > 0.02f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(state.logoRevealAlpha)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_db_meter_logo),
                    contentDescription = "dB Meter – Sound Level",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(28.dp))
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "dB Meter",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = Color.White
                )
            }
        }
    }
}
