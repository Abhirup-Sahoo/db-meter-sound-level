package com.ninemoonsmusic.dbmeter.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.data.audio.SpectrumSnapshot
import com.ninemoonsmusic.dbmeter.ui.components.GlassButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassCard
import com.ninemoonsmusic.dbmeter.ui.components.GlassSegmentedControl
import com.ninemoonsmusic.dbmeter.ui.components.WorkspaceToolbar
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.*
import com.ninemoonsmusic.dbmeter.ui.viewmodel.FrequencyAnalyzerViewModel
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln

@Composable
fun FrequencyAnalyzerScreen(
    viewModel: FrequencyAnalyzerViewModel,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp
) {
    val fftSize by viewModel.fftSize.collectAsStateWithLifecycle()
    val isFrozen by viewModel.isFrozen.collectAsStateWithLifecycle()
    val sampleRateHz by viewModel.sampleRateHz.collectAsStateWithLifecycle()
    val meterState by viewModel.meterState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    DisposableEffect(viewModel) {
        viewModel.onScreenVisible(true)
        onDispose {
            viewModel.onScreenVisible(false)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startAudioCapture()
    }

    val onMicToggle = {
        if (meterState == AudioMeterState.RUNNING) {
            viewModel.pauseAudioCapture()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) viewModel.startAudioCapture()
            else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val availableSizes = remember(sampleRateHz) {
        viewModel.availableFftSizes(sampleRateHz)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        WorkspaceToolbar(
            currentRoute = Screen.FrequencyAnalyzer.route,
            onNavigate = onNavigate
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Live spectrum section isolated so 20 Hz FFT emissions do not recompose buttons/segmented controls
        LiveFftSpectrumSection(
            spectrumFlow = viewModel.spectrum,
            fftSize = fftSize,
            cursorFreqHz = uiState.selectedCursorFreqHz,
            onCursorFreqChange = { viewModel.setCursorFrequency(it) }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Controls Row: Start/Pause + Freeze/Resume
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isRunning = meterState == AudioMeterState.RUNNING
            GlassButton(
                onClick = onMicToggle,
                isPrimary = true,
                accentColor = if (isRunning) OceanBlue else ElectricCyan,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                cornerRadius = 16.dp
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRunning) "PAUSE MIC" else "START MIC",
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = Color.White)
                )
            }

            GlassButton(
                onClick = { viewModel.toggleFreeze() },
                isPrimary = isFrozen,
                accentColor = LevelAmber,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                cornerRadius = 16.dp
            ) {
                Icon(
                    imageVector = Icons.Default.AcUnit,
                    contentDescription = null,
                    tint = if (isFrozen) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFrozen) "RESUME FFT" else "FREEZE",
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isFrozen) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // FFT Size Selection
        Text(
            text = "FFT Size (Hann Window)",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        GlassSegmentedControl(
            items = availableSizes,
            selectedItem = fftSize,
            onItemSelected = { viewModel.setFftSize(it) },
            modifier = Modifier.fillMaxWidth()
        ) { sz ->
            "$sz pts"
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Note: FFT bars show uncalibrated relative magnitude in dBFS (0 dBFS = full scale) up to the Nyquist limit (Fs/2). They are not calibrated acoustic dB SPL values.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(bottomClearance))
    }
}

@Composable
private fun LiveFftSpectrumSection(
    spectrumFlow: kotlinx.coroutines.flow.StateFlow<SpectrumSnapshot>,
    fftSize: Int,
    cursorFreqHz: Float?,
    onCursorFreqChange: (Float?) -> Unit
) {
    val spectrum by spectrumFlow.collectAsStateWithLifecycle()

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        accentColor = ElectricCyan,
        backdrop = null
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PEAK FREQUENCY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ElectricCyan
                    )
                    Text(
                        text = if (spectrum.peakFrequencyHz > 0f) {
                            formatFreq(spectrum.peakFrequencyHz)
                        } else "-- Hz",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "MAGNITUDE (RELATIVE dBFS)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (spectrum.peakFrequencyHz > 0f) {
                            String.format(Locale.US, "%.1f dBFS", spectrum.peakMagnitudeDbFs)
                        } else "-- dBFS",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = String.format(
                    Locale.US,
                    "Fs: %.1f kHz  •  FFT: %d (Δf = %.1f Hz)  •  Display: %.0f Hz – %s",
                    spectrum.sampleRateHz / 1000f,
                    fftSize,
                    spectrum.resolutionHz,
                    spectrum.minFrequencyHz,
                    formatFreq(spectrum.maxFrequencyHz)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    LiveFftSpectrumCanvas(
        spectrum = spectrum,
        cursorFreqHz = cursorFreqHz,
        onCursorFreqChange = onCursorFreqChange,
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    )

    cursorFreqHz?.let { cFreq ->
        val nearest = spectrum.logPoints.minByOrNull { kotlin.math.abs(it.frequencyHz - cFreq) }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Cursor: ${formatFreq(cFreq)}   •   Level: ${
                nearest?.let { String.format(Locale.US, "%.1f dBFS", it.magnitudeDbFs) } ?: "-- dBFS"
            }",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = ElectricCyan
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BandMeterCard("Bass (20–250 Hz)", spectrum.bandLevels.bassDbFs, LevelGreen, Modifier.weight(1f))
        BandMeterCard("Mid (0.25–4 kHz)", spectrum.bandLevels.midDbFs, ElectricCyan, Modifier.weight(1f))
        BandMeterCard("Treble (>4 kHz)", spectrum.bandLevels.trebleDbFs, LevelAmber, Modifier.weight(1f))
    }
}

@Composable
private fun LiveFftSpectrumCanvas(
    spectrum: SpectrumSnapshot,
    cursorFreqHz: Float?,
    onCursorFreqChange: (Float?) -> Unit,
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
                .pointerInput(spectrum.minFrequencyHz, spectrum.maxFrequencyHz) {
                    detectTapGestures { offset ->
                        val f = xToLogFreq(
                            x = offset.x,
                            widthPx = size.width.toFloat(),
                            padLeftPx = 38.dp.toPx(),
                            padRightPx = 12.dp.toPx(),
                            minFreq = spectrum.minFrequencyHz,
                            maxFreq = spectrum.maxFrequencyHz
                        )
                        onCursorFreqChange(f)
                    }
                }
                .pointerInput(spectrum.minFrequencyHz, spectrum.maxFrequencyHz) {
                    detectHorizontalDragGestures { change, _ ->
                        val f = xToLogFreq(
                            x = change.position.x,
                            widthPx = size.width.toFloat(),
                            padLeftPx = 38.dp.toPx(),
                            padRightPx = 12.dp.toPx(),
                            minFreq = spectrum.minFrequencyHz,
                            maxFreq = spectrum.maxFrequencyHz
                        )
                        onCursorFreqChange(f)
                    }
                }
                .drawWithCache {
                    val padL = 38.dp.toPx()
                    val padR = 12.dp.toPx()
                    val padT = 14.dp.toPx()
                    val padB = 22.dp.toPx()
                    val chartW = (size.width - padL - padR).coerceAtLeast(1f)
                    val chartH = (size.height - padT - padB).coerceAtLeast(1f)
                    val minDb = -100f
                    val maxDb = 0f

                    val axisPaint = Paint().apply {
                        color = labelColor
                        textSize = 8.5f.sp.toPx()
                        textAlign = Paint.Align.RIGHT
                        isAntiAlias = true
                    }
                    val freqPaint = Paint().apply {
                        color = labelColor
                        textSize = 8.5f.sp.toPx()
                        textAlign = Paint.Align.CENTER
                        isAntiAlias = true
                    }
                    val fillBrush = Brush.verticalGradient(
                        colors = listOf(
                            ElectricCyan.copy(alpha = 0.36f),
                            com.ninemoonsmusic.dbmeter.ui.theme.SonicViolet.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        startY = padT,
                        endY = size.height - padB
                    )
                    val spectrumBrush = Brush.horizontalGradient(
                        colors = listOf(
                            com.ninemoonsmusic.dbmeter.ui.theme.SonicTeal,
                            ElectricCyan,
                            com.ninemoonsmusic.dbmeter.ui.theme.SonicViolet
                        ),
                        startX = padL,
                        endX = padL + chartW
                    )
                    val strokeStyle = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val linePath = Path()
                    val fillPath = Path()
                    val candidateFreqLines = listOf(20f, 50f, 100f, 250f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)

                    fun dbToY(db: Float): Float {
                        val c = db.coerceIn(minDb, maxDb)
                        return padT + chartH * (1f - (c - minDb) / (maxDb - minDb))
                    }

                    onDrawBehind {
                        val snap = spectrum
                        val fMin = snap.minFrequencyHz.coerceAtLeast(10f)
                        val fMax = snap.maxFrequencyHz.coerceAtLeast(fMin + 1f)
                        val logMin = ln(fMin.toDouble())
                        val logMax = ln(fMax.toDouble())

                        fun freqToX(f: Float): Float {
                            val clamped = f.coerceIn(fMin, fMax)
                            val norm = ((ln(clamped.toDouble()) - logMin) / (logMax - logMin)).toFloat()
                            return padL + chartW * norm
                        }

                        // dBFS Horizontal grid
                        var dbStep = -100f
                        while (dbStep <= 0f) {
                            val yy = dbToY(dbStep)
                            drawLine(gridColor, Offset(padL, yy), Offset(size.width - padR, yy), 1.dp.toPx())
                            drawContext.canvas.nativeCanvas.drawText("${dbStep.toInt()}", padL - 5.dp.toPx(), yy + 3.dp.toPx(), axisPaint)
                            dbStep += 25f
                        }

                        // Logarithmic frequency vertical grid (strictly <= maxFrequencyHz / Nyquist)
                        for (f in candidateFreqLines) {
                            if (f >= fMin && f <= fMax) {
                                val xx = freqToX(f)
                                drawLine(gridColor, Offset(xx, padT), Offset(xx, size.height - padB), 1.dp.toPx())
                                val lbl = if (f >= 1000f) "${(f / 1000f).toInt()}k" else "${f.toInt()}"
                                drawContext.canvas.nativeCanvas.drawText(lbl, xx, size.height - 6.dp.toPx(), freqPaint)
                            }
                        }

                        val pts = snap.logPoints
                        if (pts.size >= 2) {
                            linePath.rewind()
                            fillPath.rewind()
                            val x0 = freqToX(pts[0].frequencyHz)
                            val y0 = dbToY(pts[0].magnitudeDbFs)
                            linePath.moveTo(x0, y0)
                            fillPath.moveTo(x0, size.height - padB)
                            fillPath.lineTo(x0, y0)

                            var lastX = x0
                            for (i in 1 until pts.size) {
                                lastX = freqToX(pts[i].frequencyHz)
                                val yy = dbToY(pts[i].magnitudeDbFs)
                                linePath.lineTo(lastX, yy)
                                fillPath.lineTo(lastX, yy)
                            }
                            fillPath.lineTo(lastX, size.height - padB)
                            fillPath.close()

                            drawPath(fillPath, fillBrush)
                            drawPath(linePath, brush = spectrumBrush, style = strokeStyle)
                        }

                        // Peak Marker
                        if (snap.peakFrequencyHz in fMin..fMax) {
                            val px = freqToX(snap.peakFrequencyHz)
                            val py = dbToY(snap.peakMagnitudeDbFs)
                            drawCircle(LevelAmber.copy(alpha = 0.35f), 8.dp.toPx(), Offset(px, py))
                            drawCircle(LevelAmber, 4.dp.toPx(), Offset(px, py))
                        }

                        // Interactive Cursor Line
                        cursorFreqHz?.takeIf { it in fMin..fMax }?.let { cf ->
                            val cx = freqToX(cf)
                            drawLine(Color.White.copy(alpha = 0.7f), Offset(cx, padT), Offset(cx, size.height - padB), 1.5.dp.toPx())
                        }
                    }
                }
        )
    }
}

@Composable
private fun BandMeterCard(
    title: String,
    levelDbFs: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val progress = ((levelDbFs + 100f) / 100f).coerceIn(0f, 1f)
    GlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        backdrop = null
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (levelDbFs > -118f) String.format(Locale.US, "%.1f dBFS", levelDbFs) else "--",
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = accent,
                trackColor = accent.copy(alpha = 0.18f)
            )
        }
    }
}

private fun xToLogFreq(
    x: Float,
    widthPx: Float,
    padLeftPx: Float,
    padRightPx: Float,
    minFreq: Float,
    maxFreq: Float
): Float {
    val w = (widthPx - padLeftPx - padRightPx).coerceAtLeast(1f)
    val frac = ((x - padLeftPx) / w).coerceIn(0f, 1f)
    val logMin = ln(minFreq.coerceAtLeast(10f).toDouble())
    val logMax = ln(maxFreq.coerceAtLeast(minFreq + 1f).toDouble())
    return exp(logMin + frac * (logMax - logMin)).toFloat()
}

private fun formatFreq(freqHz: Float): String =
    if (freqHz >= 1000f) String.format(Locale.US, "%.2f kHz", freqHz / 1000f)
    else String.format(Locale.US, "%.0f Hz", freqHz)
