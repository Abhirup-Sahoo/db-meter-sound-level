package com.ninemoonsmusic.dbmeter.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.NoiseAnalyticsSummary
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import com.ninemoonsmusic.dbmeter.ui.components.GlassActionFeedback
import com.ninemoonsmusic.dbmeter.ui.components.GlassButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassCard
import com.ninemoonsmusic.dbmeter.ui.components.OpticInteractionPolicy
import com.ninemoonsmusic.dbmeter.ui.components.SmokedGlassButton
import com.ninemoonsmusic.dbmeter.ui.components.WorkspaceToolbar
import com.ninemoonsmusic.dbmeter.ui.components.rememberLiquidCopyFeedback
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.*
import com.ninemoonsmusic.dbmeter.ui.viewmodel.AnalyticsViewModel
import java.util.Locale

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel,
    onNavigate: (Screen) -> Unit,
    onExportSession: (String?) -> Unit,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val liveSummary by viewModel.liveSummary.collectAsStateWithLifecycle()
    val liveSamples by viewModel.liveSamples.collectAsStateWithLifecycle()
    val savedSessions by viewModel.savedSessions.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()

    val isLiveMode = uiState.selectedSessionId == null
    val activeSummary: NoiseAnalyticsSummary =
        if (isLiveMode) liveSummary else (uiState.selectedSavedSummary ?: NoiseAnalyticsSummary())
    val activeSamples: List<MeasurementSample> =
        if (isLiveMode) liveSamples else uiState.selectedSavedSamples
    val activeWeighting = if (isLiveMode) {
        preferences.weightingMode
    } else {
        WeightingMode.fromCode(uiState.selectedSavedSession?.weightingModeCode)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        WorkspaceToolbar(
            currentRoute = Screen.Analytics.route,
            onNavigate = onNavigate
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Session Source Selector (Live vs Saved Sessions)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = isLiveMode,
                onClick = { viewModel.selectLiveSession() },
                label = { Text("Current Session", maxLines = 1) }
            )
            savedSessions.forEach { session ->
                FilterChip(
                    selected = uiState.selectedSessionId == session.id,
                    onClick = { viewModel.selectSavedSession(session) },
                    label = {
                        Text(
                            text = session.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val (copyController, copyFeedback) = rememberLiquidCopyFeedback()
        val laeqFormatted = activeSummary.laeqDb?.takeIf { it.isFinite() && it > 0f }?.let {
            String.format(Locale.US, "%.1f dB", it)
        }
        val summaryCopyPayload = OpticInteractionPolicy.formatAnalyticsSummaryCopy(
            sessionTitle = if (isLiveMode) "Live Analytics" else (uiState.selectedSavedSession?.name ?: "Saved Session"),
            laeqDb = activeSummary.laeqDb ?: 0f,
            minDb = activeSummary.lminDb,
            avgDb = activeSummary.averageDb,
            maxDb = activeSummary.lmaxDb,
            peakDb = activeSummary.peakDb,
            sampleCount = activeSummary.validSampleCount
        )

        // Hero Energy-Averaged LAeq Card (lightweight glass surface for fast scrolling)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            accentColor = ElectricCyan,
            backdrop = null
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeWeighting == WeightingMode.A_WEIGHTED) "ESTIMATED LAeq" else "ESTIMATED Leq (Z)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = ElectricCyan
                    )
                    Text(
                        text = "${activeWeighting.unitLabel} • Uncertified Est.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = laeqFormatted ?: "--.- dB",
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = laeqFormatted != null) {
                                laeqFormatted?.let { copyController.copyDisplayText(it, "LAeq") }
                            }
                    )
                    if (summaryCopyPayload != null) {
                        SmokedGlassButton(
                            onClick = { copyController.copyFormattedSummary(summaryCopyPayload, "summary") },
                            isPrimary = false,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy Analytics Summary",
                                tint = ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Copy",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                GlassActionFeedback(
                    visible = copyFeedback != null,
                    message = copyFeedback.orEmpty(),
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                val durationSec = activeSummary.durationMs / 1000L
                Text(
                    text = "Duration: %02d:%02d:%02d   •   Valid Samples: %d".format(
                        Locale.US,
                        durationSec / 3600L,
                        (durationSec % 3600L) / 60L,
                        durationSec % 60L,
                        activeSummary.validSampleCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isLiveMode && uiState.selectedSavedSession != null && activeSamples.isEmpty() && activeSummary.laeqDb == null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Legacy summary session (v1.2.6 or earlier) — no granular time-series samples recorded.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LevelAmber
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Lmin / Average / Lmax / Peak Grid (tap valid tile to Liquid Copy)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val lminStr = fmtDb(activeSummary.lminDb)
            val avgStr = fmtDb(activeSummary.averageDb)
            val lmaxStr = fmtDb(activeSummary.lmaxDb)
            val peakStr = fmtDb(activeSummary.peakDb)
            AnalyticsMetricTile("Lmin", lminStr, LevelGreen, Modifier.weight(1f)) {
                copyController.copyDisplayText(lminStr, "Lmin")
            }
            AnalyticsMetricTile("Average", avgStr, ElectricCyan, Modifier.weight(1f)) {
                copyController.copyDisplayText(avgStr, "Average")
            }
            AnalyticsMetricTile("Lmax", lmaxStr, LevelOrange, Modifier.weight(1f)) {
                copyController.copyDisplayText(lmaxStr, "Lmax")
            }
            AnalyticsMetricTile("Peak", peakStr, LevelRed, Modifier.weight(1f)) {
                copyController.copyDisplayText(peakStr, "Peak")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Exceedance Percentiles Card (L10 / L50 / L90)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            backdrop = null
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Duration-Weighted Percentiles",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Level exceeded during X% of valid observation time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val l10Str = fmtNullableDb(activeSummary.l10Db)
                    val l50Str = fmtNullableDb(activeSummary.l50Db)
                    val l90Str = fmtNullableDb(activeSummary.l90Db)
                    AnalyticsMetricTile("L10 (10%)", l10Str, LevelOrange, Modifier.weight(1f)) {
                        copyController.copyDisplayText(l10Str, "L10")
                    }
                    AnalyticsMetricTile("L50 (Median)", l50Str, ElectricCyan, Modifier.weight(1f)) {
                        copyController.copyDisplayText(l50Str, "L50")
                    }
                    AnalyticsMetricTile("L90 (Floor)", l90Str, LevelGreen, Modifier.weight(1f)) {
                        copyController.copyDisplayText(l90Str, "L90")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Exposure Timeline Chart
        Text(
            text = "Exposure Timeline",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        AnalyticsTimelineChart(
            samples = activeSamples,
            laeqDb = activeSummary.laeqDb,
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Session Comparison Section
        if (savedSessions.isNotEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                backdrop = null
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Session Comparison",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedSessions.forEach { candidate ->
                            FilterChip(
                                selected = uiState.compareSession?.id == candidate.id,
                                onClick = {
                                    viewModel.setComparisonSession(
                                        if (uiState.compareSession?.id == candidate.id) null else candidate
                                    )
                                },
                                label = { Text(candidate.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }

                    uiState.compareSession?.let { other ->
                        Spacer(modifier = Modifier.height(10.dp))
                        ComparisonSummaryTable(
                            primaryLabel = if (isLiveMode) "Current" else (uiState.selectedSavedSession?.name ?: "Primary"),
                            primaryLaeq = activeSummary.laeqDb,
                            primaryAvg = activeSummary.averageDb,
                            primaryMax = activeSummary.lmaxDb,
                            other = other
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (com.ninemoonsmusic.dbmeter.data.ads.AdsManager.isAdsEnabled()) {
            com.ninemoonsmusic.dbmeter.ui.components.AnalyticsNativeAdCard(
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        // Export Report Action
        GlassButton(
            onClick = { onExportSession(uiState.selectedSessionId) },
            isPrimary = true,
            accentColor = ElectricCyan,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            cornerRadius = 18.dp
        ) {
            Icon(
                imageVector = Icons.Default.FileDownload,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "EXPORT PDF / CSV REPORT",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = Color.White
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Smartphone microphones use AGC and hardware-specific curves. Values represent estimated acoustic levels rather than certified Class 1/2 compliance.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(bottomClearance))
    }
}

@Composable
private fun AnalyticsMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onCopy: (() -> Unit)? = null
) {
    val canCopy = onCopy != null && OpticInteractionPolicy.isCopyableDisplayText(value)
    GlassCard(
        modifier = if (canCopy) {
            modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable { onCopy?.invoke() }
        } else {
            modifier
        },
        cornerRadius = 16.dp,
        backdrop = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                maxLines = 1,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ComparisonSummaryTable(
    primaryLabel: String,
    primaryLaeq: Float?,
    primaryAvg: Float,
    primaryMax: Float,
    other: SavedSession
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val deltaLaeq = if (primaryLaeq != null && other.laeqDb != null) primaryLaeq - other.laeqDb else null
        Text(
            text = "$primaryLabel vs ${other.name}" +
                (deltaLaeq?.let { String.format(Locale.US, "   (ΔLAeq: %+.1f dB)", it) } ?: ""),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyan
        )
        Text(
            text = "LAeq: ${fmtNullableDb(primaryLaeq)} vs ${fmtNullableDb(other.laeqDb)}  •  " +
                "Avg: ${fmtDb(primaryAvg)} vs ${fmtDb(other.avgDb)}  •  " +
                "Max: ${fmtDb(primaryMax)} vs ${fmtDb(other.maxDb)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AnalyticsTimelineChart(
    samples: List<MeasurementSample>,
    laeqDb: Float?,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    GlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        backdrop = null
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val padL = 38.dp.toPx()
                    val padR = 14.dp.toPx()
                    val padT = 14.dp.toPx()
                    val padB = 18.dp.toPx()
                    val w = (size.width - padL - padR).coerceAtLeast(1f)
                    val h = (size.height - padT - padB).coerceAtLeast(1f)
                    val yMin = 20f
                    val yMax = 120f

                    val textPaint = Paint().apply {
                        color = labelColor
                        textSize = 9.sp.toPx()
                        textAlign = Paint.Align.RIGHT
                        isAntiAlias = true
                    }
                    val emptyPaint = Paint().apply {
                        color = labelColor
                        textSize = 11.sp.toPx()
                        textAlign = Paint.Align.CENTER
                        isAntiAlias = true
                    }
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    val strokeStyle = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val fillBrush = Brush.verticalGradient(
                        colors = listOf(
                            ElectricCyan.copy(alpha = 0.28f),
                            com.ninemoonsmusic.dbmeter.ui.theme.SonicViolet.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        startY = padT,
                        endY = size.height - padB
                    )
                    val traceBrush = Brush.horizontalGradient(
                        colors = listOf(
                            com.ninemoonsmusic.dbmeter.ui.theme.SonicTeal,
                            ElectricCyan,
                            com.ninemoonsmusic.dbmeter.ui.theme.SonicViolet
                        ),
                        startX = padL,
                        endX = padL + w
                    )
                    val linePath = Path()
                    val fillPath = Path()

                    fun dbToY(db: Float): Float {
                        val c = db.coerceIn(yMin, yMax)
                        return padT + h * (1f - (c - yMin) / (yMax - yMin))
                    }

                    onDrawBehind {
                        var step = yMin
                        while (step <= yMax) {
                            val y = dbToY(step)
                            drawLine(gridColor, Offset(padL, y), Offset(size.width - padR, y), 1.dp.toPx())
                            drawContext.canvas.nativeCanvas.drawText("${step.toInt()}", padL - 5.dp.toPx(), y + 3.dp.toPx(), textPaint)
                            step += 20f
                        }

                        if (samples.size < 2) {
                            drawContext.canvas.nativeCanvas.drawText(
                                "Start measuring or select a recorded session",
                                size.width / 2f,
                                size.height / 2f,
                                emptyPaint
                            )
                            return@onDrawBehind
                        }

                        laeqDb?.takeIf { it.isFinite() }?.let { leq ->
                            val ly = dbToY(leq)
                            drawLine(
                                color = LevelAmber.copy(alpha = 0.8f),
                                start = Offset(padL, ly),
                                end = Offset(size.width - padR, ly),
                                strokeWidth = 1.4.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        linePath.rewind()
                        fillPath.rewind()
                        val stepX = w / (samples.size - 1).toFloat()
                        val firstY = dbToY(samples[0].db)
                        linePath.moveTo(padL, firstY)
                        fillPath.moveTo(padL, size.height - padB)
                        fillPath.lineTo(padL, firstY)

                        var lastX = padL
                        for (i in 1 until samples.size) {
                            lastX = padL + i * stepX
                            val yy = dbToY(samples[i].db)
                            linePath.lineTo(lastX, yy)
                            fillPath.lineTo(lastX, yy)
                        }
                        fillPath.lineTo(lastX, size.height - padB)
                        fillPath.close()

                        drawPath(fillPath, fillBrush)
                        drawPath(linePath, brush = traceBrush, style = strokeStyle)
                    }
                }
        )
    }
}

private fun fmtDb(v: Float): String =
    if (!v.isFinite() || v <= 0f) "--.-" else String.format(Locale.US, "%.1f", v)

private fun fmtNullableDb(v: Float?): String =
    if (v == null || !v.isFinite()) "--.-" else String.format(Locale.US, "%.1f", v)
