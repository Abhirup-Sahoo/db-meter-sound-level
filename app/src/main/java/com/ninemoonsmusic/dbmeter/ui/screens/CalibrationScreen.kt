package com.ninemoonsmusic.dbmeter.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.ui.components.GlassButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassCard
import com.ninemoonsmusic.dbmeter.ui.components.GlassConfirmDialog
import com.ninemoonsmusic.dbmeter.ui.components.GlassSlider
import com.ninemoonsmusic.dbmeter.ui.theme.CoralRed
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.viewmodel.CalibrationViewModel
import java.util.Locale

@Composable
fun CalibrationScreen(
    viewModel: CalibrationViewModel,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showResetConfirm by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startTest()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopTest()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        // Calibration Offset Optical Glass Card with Accessible Reference Slider
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Microphone Calibration Offset",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Adjust to align readings with a calibrated reference meter",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = String.format(Locale.US, "%+.1f dB", uiState.offsetDb),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = ElectricCyan
                )

                Spacer(modifier = Modifier.height(14.dp))

                GlassSlider(
                    value = uiState.offsetDb,
                    onValueChange = { viewModel.setOffset(it) },
                    valueRange = -30f..30f,
                    steps = 119,
                    showCenterTick = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "-30 dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "0 dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "+30 dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Quick Adjust Row (Clear compose-glass controls)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassButton(
                        onClick = { viewModel.adjustOffset(-5f) },
                        isPrimary = false,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("-5", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    GlassButton(
                        onClick = { viewModel.adjustOffset(-1f) },
                        isPrimary = false,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("-1", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    GlassButton(
                        onClick = { showResetConfirm = true },
                        isPrimary = false,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1.1f)
                            .height(42.dp)
                    ) {
                        Text("Reset", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    GlassButton(
                        onClick = { viewModel.adjustOffset(1f) },
                        isPrimary = false,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("+1", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    GlassButton(
                        onClick = { viewModel.adjustOffset(5f) },
                        isPrimary = false,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("+5", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Acoustic Test Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            accentColor = if (uiState.isTesting) ElectricCyan else null
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Live Acoustic Test",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Preview real-time response with the selected offset applied",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.isTesting) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Calibrated Reading",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f dB", uiState.currentDb),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                GlassButton(
                    onClick = {
                        if (uiState.isTesting) {
                            viewModel.stopTest()
                        } else {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPermission) {
                                viewModel.startTest()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    isPrimary = true,
                    accentColor = if (uiState.isTesting) CoralRed else ElectricCyan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    cornerRadius = 18.dp
                ) {
                    Icon(
                        imageVector = if (uiState.isTesting) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = LocalContentColor.current
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isTesting) "STOP TEST" else "START MICROPHONE TEST",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = LocalContentColor.current
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Save Calibration Button
        GlassButton(
            onClick = { viewModel.saveCalibration() },
            isPrimary = true,
            accentColor = ElectricCyan,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            cornerRadius = 18.dp
        ) {
            Icon(
                imageVector = if (uiState.saveSuccess) Icons.Default.Check else Icons.Default.Save,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = LocalContentColor.current
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (uiState.saveSuccess) "CALIBRATION SAVED" else "SAVE CALIBRATION",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = LocalContentColor.current
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Guidance Info Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "How to calibrate: Place your phone's microphone next to a calibrated reference sound level meter in the same sound field. Compare readings under stable sound conditions, adjust the calibration offset until both readings match, and save the calibration. Approximate room noise or normal conversation levels are not reliable calibration references.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Note: Smartphone microphones are not certified Class 1 or Class 2 sound level meters; hardware response and automatic gain control vary by device.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(bottomClearance))
    }

    if (showResetConfirm) {
        GlassConfirmDialog(
            title = "Reset Calibration?",
            message = "Restore microphone calibration offset to 0.0 dB? Saved sessions and measurement history are preserved.",
            confirmLabel = "Reset Offset",
            onConfirm = {
                viewModel.resetCalibration()
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false },
            isDestructive = true
        )
    }
}
