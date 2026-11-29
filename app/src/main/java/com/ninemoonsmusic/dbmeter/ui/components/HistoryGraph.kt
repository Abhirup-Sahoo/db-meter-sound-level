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
import com.ninemoonsmusic.dbmeter.data.repository.HistoryPeriod
import com.ninemoonsmusic.dbmeter.domain.model.HistorySample
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue

/**
 * Liquid Glass History Graph.
 * Visualizes rolling decibel trends across 1m, 5m, and 15m intervals inside a frosted compose-glass panel.
 */
@Composable
fun HistoryGraph(
    samples: List<HistorySample>,
    period: HistoryPeriod,
    modifier: Modifier = Modifier
) {
    val gridLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val textPaintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    val yMin = 30.0f
    val yMax = 110.0f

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
                    val paddingBottom = 20.dp.toPx()

                    val chartWidth = (width - paddingLeft - paddingRight).coerceAtLeast(1f)
                    val chartHeight = (height - paddingTop - paddingBottom).coerceAtLeast(1f)
                    val yRange = yMax - yMin

                    val gridStrokeWidth = 1.dp.toPx()
                    val gridLabelOffsetX = paddingLeft - 5.dp.toPx()
                    val gridLabelOffsetY = 3.dp.toPx()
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
                        val currentSamples = samples
                        val currentPeriod = period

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

                        if (currentSamples.size >= 2) {
                            val nowMs = System.currentTimeMillis()
                            val windowMs = currentPeriod.seconds * 1000L
                            val startMs = nowMs - windowMs

                            fun timeToX(tMs: Long): Float {
                                val progress = ((tMs - startMs).toFloat() / windowMs.toFloat()).coerceIn(0.0f, 1.0f)
                                return paddingLeft + chartWidth * progress
                            }

                            linePath.rewind()
                            fillPath.rewind()

                            val firstX = timeToX(currentSamples.first().timestampMs)
                            val firstY = dbToY(currentSamples.first().db)

                            linePath.moveTo(firstX, firstY)
                            fillPath.moveTo(firstX, height - paddingBottom)
                            fillPath.lineTo(firstX, firstY)

                            var lastX = firstX
                            var lastY = firstY

                            for (i in 1 until currentSamples.size) {
                                val currentX = timeToX(currentSamples[i].timestampMs)
                                val currentY = dbToY(currentSamples[i].db)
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
