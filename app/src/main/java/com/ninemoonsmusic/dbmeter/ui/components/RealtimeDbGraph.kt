package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassCard
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.MintGreen
import com.ninemoonsmusic.dbmeter.ui.theme.SonicTeal
import com.ninemoonsmusic.dbmeter.ui.theme.SonicViolet
import com.ninemoonsmusic.dbmeter.ui.theme.WarmAmber

/**
 * Native Optical `CLEAR` Liquid Glass Real-Time Acoustic Trace Graph.
 */
@Composable
fun RealtimeDbGraph(
    history: List<Float>,
    minDb: Float,
    avgDb: Float,
    maxDb: Float,
    modifier: Modifier = Modifier,
    showGrid: Boolean = true,
    yMin: Float = 30.0f,
    yMax: Float = 110.0f
) {
    val isDark = isAppDarkTheme()
    val gridColor = if (isDark) Color(0x28FFFFFF) else Color(0x260F172A)
    val labelTextColor = NativeLiquidGlassTokens.secondaryInk(isDark)
    val accentCyan = if (isDark) ElectricCyan else NativeLiquidGlassTokens.LightCyanAccent
    val accentTeal = SonicTeal
    val accentViolet = SonicViolet
    val minLineColor = MintGreen
    val avgLineColor = accentCyan
    val maxLineColor = WarmAmber

    val gridLevels = remember(yMin, yMax) {
        val step = 20.0f
        buildList {
            var level = yMin
            while (level <= yMax + 0.1f) {
                add(level)
                level += step
            }
        }
    }

    NativeLiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp),
        preset = NativeLiquidGlassPreset.CLEAR,
        cornerRadius = NativeLiquidGlassTokens.CardCornerRadius,
        accentColor = accentCyan,
        useLiveBackdrop = true
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val leftPad = 36.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val topPad = 14.dp.toPx()
                        val bottomPad = 14.dp.toPx()
                        val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                        val range = (yMax - yMin).coerceAtLeast(1f)

                        val axisPaint = Paint().apply {
                            color = labelTextColor.toArgb()
                            textSize = 9.5f.sp.toPx()
                            textAlign = Paint.Align.RIGHT
                            isAntiAlias = true
                        }
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                        val waveStroke = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        val waveBrush = Brush.horizontalGradient(
                            colors = listOf(accentTeal, accentCyan, accentViolet),
                            startX = leftPad,
                            endX = leftPad + chartWidth
                        )
                        val fillBrush = Brush.verticalGradient(
                            colors = listOf(
                                accentCyan.copy(alpha = if (isDark) 0.30f else 0.24f),
                                accentViolet.copy(alpha = if (isDark) 0.08f else 0.05f),
                                Color.Transparent
                            ),
                            startY = topPad,
                            endY = topPad + chartHeight
                        )

                        val smoothPath = Path()
                        val fillPath = Path()
                        val pts = ArrayList<Offset>(history.size.coerceAtLeast(2))

                        onDrawBehind {
                            if (showGrid) {
                                gridLevels.forEach { level ->
                                    val normalized = ((level - yMin) / range).coerceIn(0f, 1f)
                                    val y = topPad + chartHeight * (1f - normalized)
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(leftPad, y),
                                        end = Offset(leftPad + chartWidth, y),
                                        strokeWidth = 0.85.dp.toPx()
                                    )
                                    drawContext.canvas.nativeCanvas.drawText(
                                        "${level.toInt()}",
                                        leftPad - 7.dp.toPx(),
                                        y + 3.dp.toPx(),
                                        axisPaint
                                    )
                                }
                            }

                            fun drawRefLine(value: Float, color: Color) {
                                if (value <= 0f) return
                                val normalized = ((value - yMin) / range).coerceIn(0f, 1f)
                                val y = topPad + chartHeight * (1f - normalized)
                                drawLine(
                                    color = color.copy(alpha = 0.58f),
                                    start = Offset(leftPad, y),
                                    end = Offset(leftPad + chartWidth, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            }
                            drawRefLine(minDb, minLineColor)
                            drawRefLine(avgDb, avgLineColor)
                            drawRefLine(maxDb, maxLineColor)

                            if (history.size >= 2) {
                                val stepX = chartWidth / (history.size - 1).coerceAtLeast(1)
                                pts.clear()
                                history.forEachIndexed { idx, value ->
                                    val clamped = value.coerceIn(yMin, yMax)
                                    val normalized = ((clamped - yMin) / range).coerceIn(0f, 1f)
                                    pts.add(Offset(leftPad + idx * stepX, topPad + chartHeight * (1f - normalized)))
                                }

                                smoothPath.reset()
                                fillPath.reset()
                                smoothPath.moveTo(pts.first().x, pts.first().y)
                                fillPath.moveTo(pts.first().x, topPad + chartHeight)
                                fillPath.lineTo(pts.first().x, pts.first().y)

                                for (i in 0 until pts.size - 1) {
                                    val p0 = pts[i]
                                    val p1 = pts[i + 1]
                                    val midX = (p0.x + p1.x) / 2f
                                    val midY = (p0.y + p1.y) / 2f
                                    smoothPath.quadraticTo(p0.x, p0.y, midX, midY)
                                    fillPath.quadraticTo(p0.x, p0.y, midX, midY)
                                }

                                val last = pts.last()
                                smoothPath.lineTo(last.x, last.y)
                                fillPath.lineTo(last.x, last.y)
                                fillPath.lineTo(last.x, topPad + chartHeight)
                                fillPath.close()

                                drawPath(path = fillPath, brush = fillBrush)
                                drawPath(path = smoothPath, brush = waveBrush, style = waveStroke)

                                drawCircle(color = accentCyan.copy(alpha = 0.34f), radius = 8.dp.toPx(), center = last)
                                drawCircle(color = Color.White, radius = 4.2.dp.toPx(), center = last)
                                drawCircle(color = accentCyan, radius = 2.8.dp.toPx(), center = last)
                            }
                        }
                    }
            )
        }
    }
}
