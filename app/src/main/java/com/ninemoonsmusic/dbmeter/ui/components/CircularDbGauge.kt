package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.Paint
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.ui.glass.*
import com.ninemoonsmusic.dbmeter.ui.theme.*
import java.util.Locale

private data class GaugeTickSpec(
    val label: String,
    val start: Offset,
    val end: Offset,
    val labelPos: Offset
)

/**
 * Floating Optical Lens-Like Liquid Glass Circular Decibel Gauge.
 *
 * Uses [GlassGaugeSurface] (`GlassMaterial.lens`) with live rim refraction, dispersion,
 * TiltKeyLight reflections, and cached Canvas dial geometry for zero per-frame allocations.
 */
@Composable
fun CircularDbGauge(
    currentDb: Float,
    category: NoiseCategory,
    modifier: Modifier = Modifier,
    minDbScale: Float = 0.0f,
    maxDbScale: Float = 120.0f
) {
    val startAngle = 145.0f
    val totalSweepAngle = 250.0f

    val arcColors = remember {
        listOf(
            LevelGreen,
            LevelCyan,
            LevelBlue,
            LevelYellow,
            LevelAmber,
            LevelOrange,
            LevelRed
        )
    }

    val isDark = isAppDarkTheme()
    val badgeMaterial = remember(isDark, category) { GlassMaterial.restrained(isDark, category.color) }
    val lamp = rememberGlassLamp()
    val trackOutlineColor = if (isDark) Color(0x28FFFFFF) else Color(0x1E000000)
    val tickLineColor = if (isDark) Color(0x45FFFFFF) else Color(0x36000000)
    val textTickColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    // Full optical circular dome
    Box(
        modifier = modifier.size(236.dp),
        contentAlignment = Alignment.Center
    ) {
        // Real compose-glass Circular Lens Slab (isolated from animatedDb ticks)
        GlassGaugeSurface(
            modifier = Modifier.size(226.dp),
            accentColor = category.color,
            backdrop = LocalAmbientGlassBackdrop.current,
            dark = isDark,
            lamp = lamp,
            lighting = { s ->
                val inset = s.minDimension * 0.14f
                selection = Rect(inset, inset, s.width - inset, s.height - inset)
                selectionOn = 0.12f
                selectionColor = category.color
            }
        ) {}

        // Cached Acoustic Dial Overlay + Digital Readout (reads animatedDb without touching GlassGaugeSurface)
        GaugeDialAndReadout(
            targetDb = currentDb,
            category = category,
            minDbScale = minDbScale,
            maxDbScale = maxDbScale,
            startAngle = startAngle,
            totalSweepAngle = totalSweepAngle,
            arcColors = arcColors,
            isDark = isDark,
            badgeMaterial = badgeMaterial,
            trackOutlineColor = trackOutlineColor,
            tickLineColor = tickLineColor,
            textTickColor = textTickColor
        )
    }
}

@Composable
private fun BoxScope.GaugeDialAndReadout(
    targetDb: Float,
    category: NoiseCategory,
    minDbScale: Float,
    maxDbScale: Float,
    startAngle: Float,
    totalSweepAngle: Float,
    arcColors: List<Color>,
    isDark: Boolean,
    badgeMaterial: GlassMaterial,
    trackOutlineColor: Color,
    tickLineColor: Color,
    textTickColor: Int
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val animatedDb by animateFloatAsState(
        targetValue = targetDb.coerceIn(minDbScale, maxDbScale),
        animationSpec = if (reducedMotion) tween(0) else tween(durationMillis = 90, easing = FastOutSlowInEasing),
        label = "animatedDbGauge"
    )
    val animatedDbProvider = { animatedDb }

        // Cached Acoustic Dial Overlay (rebuilt only on layout/theme changes, zero per-frame allocs)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width / 2.0f, size.height / 2.0f)
                    val strokeWidth = 14.dp.toPx()
                    val radius = (size.minDimension - strokeWidth - 26.dp.toPx()) / 2.0f
                    val arcTopLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2.0f, radius * 2.0f)
                    val outerRimPad = 6.dp.toPx()
                    val outerTopLeft = Offset(center.x - radius - outerRimPad, center.y - radius - outerRimPad)
                    val outerSize = Size((radius + outerRimPad) * 2f, (radius + outerRimPad) * 2f)
                    val innerSpecPad = 4.dp.toPx()
                    val specTopLeft = Offset(center.x - radius + innerSpecPad, center.y - radius + innerSpecPad)
                    val specSize = Size((radius - innerSpecPad) * 2f, (radius - innerSpecPad) * 2f)

                    val outerGlowStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    val arcStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    val specStroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    val tickStrokeWidth = 1.6.dp.toPx()

                    val sweepBrush = Brush.sweepGradient(arcColors, center)
                    val specularBrush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x52FFFFFF),
                            Color(0x14FFFFFF),
                            Color.Transparent
                        ),
                        start = Offset(center.x - radius, center.y - radius),
                        end = Offset(center.x + radius, center.y)
                    )

                    val tickPaint = Paint().apply {
                        color = textTickColor
                        textSize = 8.5f.sp.toPx()
                        textAlign = Paint.Align.CENTER
                        isAntiAlias = true
                    }

                    val ticks = List(7) { i ->
                        val stepDb = i * 20
                        val tickFraction = stepDb / maxDbScale
                        val angleDeg = startAngle + (totalSweepAngle * tickFraction)
                        val angleRad = Math.toRadians(angleDeg.toDouble())
                        val innerRadius = radius - (strokeWidth / 2.0f) - 5.dp.toPx()
                        val outerRadius = radius - (strokeWidth / 2.0f) - 11.dp.toPx()
                        val labelRadius = radius - (strokeWidth / 2.0f) - 20.dp.toPx()
                        val cosA = Math.cos(angleRad).toFloat()
                        val sinA = Math.sin(angleRad).toFloat()
                        GaugeTickSpec(
                            label = stepDb.toString(),
                            start = Offset(center.x + innerRadius * cosA, center.y + innerRadius * sinA),
                            end = Offset(center.x + outerRadius * cosA, center.y + outerRadius * sinA),
                            labelPos = Offset(center.x + labelRadius * cosA, center.y + labelRadius * sinA + 3.dp.toPx())
                        )
                    }

                    val haloRadius = 12.dp.toPx()
                    val beadRadius = 6.5.dp.toPx()
                    val specDotRadius = 2.6.dp.toPx()
                    val specOffsetPx = 1.5.dp.toPx()

                    onDrawBehind {
                        val activeCategory = category
                        val currentAnimatedDb = animatedDbProvider()
                        val fraction = ((currentAnimatedDb - minDbScale) / (maxDbScale - minDbScale)).coerceIn(0.0f, 1.0f)
                        val currentSweepAngle = totalSweepAngle * fraction

                        // Outer ambient optical rim glow
                        drawArc(
                            color = activeCategory.color.copy(alpha = if (isDark) 0.18f else 0.12f),
                            startAngle = startAngle - 4f,
                            sweepAngle = totalSweepAngle + 8f,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = outerGlowStroke
                        )

                        // Translucent glass track channel
                        drawArc(
                            color = trackOutlineColor,
                            startAngle = startAngle,
                            sweepAngle = totalSweepAngle,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = arcStroke
                        )

                        // Active 7-stage acoustic sweep arc
                        if (currentSweepAngle > 1.0f) {
                            drawArc(
                                brush = sweepBrush,
                                startAngle = startAngle,
                                sweepAngle = currentSweepAngle,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = arcStroke
                            )
                        }

                        // Soft inner dome specular reflection arc
                        drawArc(
                            brush = specularBrush,
                            startAngle = 185f,
                            sweepAngle = 135f,
                            useCenter = false,
                            topLeft = specTopLeft,
                            size = specSize,
                            style = specStroke
                        )

                        // Scale Ticks & Labels (0..120)
                        for (tick in ticks) {
                            drawLine(
                                color = tickLineColor,
                                start = tick.start,
                                end = tick.end,
                                strokeWidth = tickStrokeWidth,
                                cap = StrokeCap.Round
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                tick.label,
                                tick.labelPos.x,
                                tick.labelPos.y,
                                tickPaint
                            )
                        }

                        // Liquid droplet needle bead
                        val needleAngleRad = Math.toRadians((startAngle + currentSweepAngle).toDouble())
                        val needlePointX = (center.x + radius * Math.cos(needleAngleRad)).toFloat()
                        val needlePointY = (center.y + radius * Math.sin(needleAngleRad)).toFloat()

                        drawCircle(
                            color = activeCategory.color.copy(alpha = 0.42f),
                            radius = haloRadius,
                            center = Offset(needlePointX, needlePointY)
                        )
                        drawCircle(
                            color = activeCategory.color,
                            radius = beadRadius,
                            center = Offset(needlePointX, needlePointY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = specDotRadius,
                            center = Offset(needlePointX - specOffsetPx, needlePointY - specOffsetPx)
                        )
                    }
                }
        )

        // Central High-Contrast Digital Readout & Category Badge
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 10.dp)
        ) {
            Text(
                text = "%.1f".format(Locale.US, animatedDbProvider()),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 46.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "dB SPL",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            GlassSurface(
                backdrop = null,
                material = badgeMaterial,
                cornerRadius = 16.dp,
                dark = isDark,
                accentColor = category.color,
                engravedInk = false,
                lighting = { s ->
                    selection = Rect(2f, 2f, s.width - 2f, s.height - 2f)
                    selectionOn = 0.25f
                    selectionColor = category.color
                }
            ) {
                Text(
                    text = category.title.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.0.sp,
                        fontSize = 10.sp
                    ),
                    color = category.color,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
}
