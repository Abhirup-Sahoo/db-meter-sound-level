package com.ninemoonsmusic.dbmeter.ui.components

import android.graphics.Paint
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.LevelYellow
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue

/**
 * Liquid Glass Realtime Decibel Area Chart.
 * Renders a rolling waveform inside a translucent frosted compose-glass panel (`GlassCard`)
 * with sharp grid labels, cached brushes/paths, and a luminous tip node.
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
    val gridLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val textPaintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    GlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        engravedInk = false
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val width = size.width
                    val height = size.height
                    val paddingLeft = 40.dp.toPx()
                    val paddingRight = 14.dp.toPx()
                    val paddingTop = 14.dp.toPx()
                    val paddingBottom = 18.dp.toPx()

                    val chartWidth = (width - paddingLeft - paddingRight).coerceAtLeast(1f)
                    val chartHeight = (height - paddingTop - paddingBottom).coerceAtLeast(1f)
                    val yRange = (yMax - yMin).coerceAtLeast(1.0f)

                    val gridStrokeWidth = 1.dp.toPx()
                    val gridLabelOffsetX = paddingLeft - 5.dp.toPx()
                    val gridLabelOffsetY = 3.dp.toPx()
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    val lineStroke = Stroke(width = 2.5f.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val tipGlowRadius = 9.dp.toPx()
                    val tipRadius = 5.dp.toPx()
                    val tipHighlightRadius = 2.dp.toPx()

                    val textPaint = Paint().apply {
                        color = textPaintColor
                        textSize = 9.sp.toPx()
                        textAlign = Paint.Align.RIGHT
                        isAntiAlias = true
                    }

                    val fillBrush = Brush.verticalGradient(
                        colors = listOf(
                            ElectricCyan.copy(alpha = 0.35f),
                            OceanBlue.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        startY = paddingTop,
                        endY = height - paddingBottom
                    )
                    val lineBrush = Brush.horizontalGradient(
                        colors = listOf(
                            OceanBlue.copy(alpha = 0.8f),
                            ElectricCyan
                        ),
                        startX = paddingLeft,
                        endX = width - paddingRight
                    )

                    val linePath = Path()
                    val fillPath = Path()

                    fun dbToY(db: Float): Float {
                        val clamped = db.coerceIn(yMin, yMax)
                        val normalized = (clamped - yMin) / yRange
                        return paddingTop + chartHeight * (1.0f - normalized)
                    }

                    onDrawBehind {
                        val samples = history
                        val currentMinDb = minDb
                        val currentAvgDb = avgDb
                        val currentMaxDb = maxDb

                        if (showGrid) {
                            var step = yMin
                            while (step <= yMax) {
                                val y = dbToY(step)
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(paddingLeft, y),
                                    end = Offset(width - paddingRight, y),
                                    strokeWidth = gridStrokeWidth
                                )
                                drawContext.canvas.nativeCanvas.drawText(
                                    "${step.toInt()} dB",
                                    gridLabelOffsetX,
                                    y + gridLabelOffsetY,
                                    textPaint
                                )
                                step += 20.0f
                            }
                        }

                        if (currentMinDb > 0.0f && currentMaxDb > 0.0f) {
                            drawLine(
                                color = LevelGreen.copy(alpha = 0.55f),
                                start = Offset(paddingLeft, dbToY(currentMinDb)),
                                end = Offset(width - paddingRight, dbToY(currentMinDb)),
                                strokeWidth = gridStrokeWidth,
                                pathEffect = dashEffect
                            )
                            drawLine(
                                color = LevelYellow.copy(alpha = 0.55f),
                                start = Offset(paddingLeft, dbToY(currentAvgDb)),
                                end = Offset(width - paddingRight, dbToY(currentAvgDb)),
                                strokeWidth = gridStrokeWidth,
                                pathEffect = dashEffect
                            )
                            drawLine(
                                color = LevelOrange.copy(alpha = 0.55f),
                                start = Offset(paddingLeft, dbToY(currentMaxDb)),
                                end = Offset(width - paddingRight, dbToY(currentMaxDb)),
                                strokeWidth = gridStrokeWidth,
                                pathEffect = dashEffect
                            )
                        }

                        if (samples.size >= 2) {
                            val stepX = chartWidth / (samples.size - 1)
                            linePath.rewind()
                            fillPath.rewind()

                            var lastX = paddingLeft
                            var lastY = dbToY(samples.first())

                            linePath.moveTo(lastX, lastY)
                            fillPath.moveTo(lastX, height - paddingBottom)
                            fillPath.lineTo(lastX, lastY)

                            for (i in 1 until samples.size) {
                                val currentX = paddingLeft + (i * stepX)
                                val currentY = dbToY(samples[i])
                                val midX = (lastX + currentX) / 2.0f
                                val midY = (lastY + currentY) / 2.0f

                                linePath.quadraticTo(lastX, lastY, midX, midY)
                                fillPath.quadraticTo(lastX, lastY, midX, midY)

                                lastX = currentX
                                lastY = currentY
                            }

                            linePath.lineTo(lastX, lastY)
                            fillPath.lineTo(lastX, lastY)
                            fillPath.lineTo(lastX, height - paddingBottom)
                            fillPath.close()

                            drawPath(path = fillPath, brush = fillBrush)
                            drawPath(path = linePath, brush = lineBrush, style = lineStroke)

                            drawCircle(
                                color = ElectricCyan.copy(alpha = 0.35f),
                                radius = tipGlowRadius,
                                center = Offset(lastX, lastY)
                            )
                            drawCircle(
                                color = ElectricCyan,
                                radius = tipRadius,
                                center = Offset(lastX, lastY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = tipHighlightRadius,
                                center = Offset(lastX - 1f, lastY - 1f)
                            )
                        }
                    }
                }
        )
    }
}
