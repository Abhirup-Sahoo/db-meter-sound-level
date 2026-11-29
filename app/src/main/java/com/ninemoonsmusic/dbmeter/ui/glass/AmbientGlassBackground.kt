package com.ninemoonsmusic.dbmeter.ui.glass

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue
import kotlin.math.PI
import kotlin.math.sin

/**
 * Layer-0 Atmospheric Acoustic Backdrop Canvas.
 *
 * Provides subtle luminous cyan/ocean-blue ambient blooms and delicate harmonic waves
 * beneath scrolling pages so AGSL optical glass rims genuinely bend, magnify, and disperse light
 * without sacrificing typography contrast. Cached via [drawWithCache] to avoid per-frame allocations.
 */
@Composable
fun AmbientGlassBackground(
    dark: Boolean,
    modifier: Modifier = Modifier
) {
    val base = backdropBaseColor(dark)

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height

                val topRightCenter = Offset(w * 0.78f, h * 0.20f)
                val topRightRadius = w * 0.72f
                val topRightBrush = Brush.radialGradient(
                    colors = if (dark) {
                        listOf(
                            ElectricCyan.copy(alpha = 0.14f),
                            ElectricCyan.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            ElectricCyan.copy(alpha = 0.16f),
                            ElectricCyan.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    },
                    center = topRightCenter,
                    radius = topRightRadius
                )

                val midLeftCenter = Offset(w * 0.16f, h * 0.56f)
                val midLeftRadius = w * 0.76f
                val midLeftBrush = Brush.radialGradient(
                    colors = if (dark) {
                        listOf(
                            OceanBlue.copy(alpha = 0.15f),
                            OceanBlue.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            OceanBlue.copy(alpha = 0.14f),
                            OceanBlue.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    },
                    center = midLeftCenter,
                    radius = midLeftRadius
                )

                val lowerRightCenter = Offset(w * 0.72f, h * 0.86f)
                val lowerRightRadius = w * 0.68f
                val lowerRightBrush = Brush.radialGradient(
                    colors = if (dark) {
                        listOf(
                            Color(0xFF0E6E8A).copy(alpha = 0.16f),
                            Color(0xFF1A3A6E).copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            ElectricCyan.copy(alpha = 0.12f),
                            OceanBlue.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    },
                    center = lowerRightCenter,
                    radius = lowerRightRadius
                )

                val strokeColor = if (dark) ElectricCyan.copy(alpha = 0.055f) else OceanBlue.copy(alpha = 0.065f)
                val strokeStyle = Stroke(width = 1.25.dp.toPx())
                val wavePaths = List(3) { band ->
                    val baseY = h * (0.28f + band * 0.26f)
                    val amp = h * (0.032f + band * 0.008f)
                    Path().apply {
                        var x = 0f
                        moveTo(0f, baseY)
                        while (x <= w + 16f) {
                            val phase = (x / w) * 2.4f * PI.toFloat() + band * 0.9f
                            lineTo(x, baseY + amp * sin(phase))
                            x += 16f
                        }
                    }
                }

                onDrawBehind {
                    drawRect(color = base)
                    drawCircle(brush = topRightBrush, radius = topRightRadius, center = topRightCenter)
                    drawCircle(brush = midLeftBrush, radius = midLeftRadius, center = midLeftCenter)
                    drawCircle(brush = lowerRightBrush, radius = lowerRightRadius, center = lowerRightCenter)
                    for (path in wavePaths) {
                        drawPath(path = path, color = strokeColor, style = strokeStyle)
                    }
                }
            }
    )
}
