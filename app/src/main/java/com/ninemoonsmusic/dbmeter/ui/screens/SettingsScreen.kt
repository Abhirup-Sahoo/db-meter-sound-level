package com.ninemoonsmusic.dbmeter.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import com.ninemoonsmusic.dbmeter.ui.components.*
import com.ninemoonsmusic.dbmeter.ui.glass.activeGlassTierName
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.WarmAmber
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SettingsViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.UpdateViewModel
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetReceiver
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetRepository
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetState
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    updateViewModel: UpdateViewModel = viewModel(),
    bottomClearance: Dp = 120.dp
) {
    val context = LocalContext.current
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val widgetRepository = remember(context) { SoundWidgetRepository(context) }
    val widgetState by widgetRepository.stateFlow.collectAsStateWithLifecycle(initialValue = SoundWidgetState())
    var widgetPinStatus by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        // Card 1: Acoustic Response & Weighting
        LiquidSettingsGroupCard(
            title = "Acoustic Response & Weighting",
            icon = Icons.Default.Speed
        ) {
            Column {
                Text(
                    text = "Controls exponential time-weighting (IEC 61672-1). Fast responds quickly to short bursts. Slow smooths fluctuations for ambient measurement.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSegmentedControl(
                    items = listOf(ResponseSpeed.FAST, ResponseSpeed.SLOW),
                    selectedItem = preferences.responseSpeed,
                    onItemSelected = { viewModel.setResponseSpeed(it) },
                    modifier = Modifier.fillMaxWidth()
                ) { speed ->
                    when (speed) {
                        ResponseSpeed.FAST -> "Fast (125 ms)"
                        ResponseSpeed.SLOW -> "Slow (1000 ms)"
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Frequency Weighting Filter",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "A-Weighting (dBA) approximates human ear sensitivity; Z-Weighting (dBZ) uses a flat un-attenuated response.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassSegmentedControl(
                    items = listOf(WeightingMode.Z_WEIGHTED, WeightingMode.A_WEIGHTED),
                    selectedItem = preferences.weightingMode,
                    onItemSelected = { viewModel.setWeightingMode(it) },
                    modifier = Modifier.fillMaxWidth()
                ) { mode ->
                    when (mode) {
                        WeightingMode.Z_WEIGHTED -> "Z-Weighted (Flat)"
                        WeightingMode.A_WEIGHTED -> "A-Weighted (dBA)"
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 2: High Noise Alert
        LiquidSettingsGroupCard(
            title = "High Noise Alert",
            icon = Icons.Default.NotificationsActive
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Sound Alerts",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Alerts triggered when decibel level exceeds threshold",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    GlassSwitch(
                        checked = preferences.alertEnabled,
                        onCheckedChange = { viewModel.setAlertEnabled(it) }
                    )
                }

                if (preferences.alertEnabled) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Threshold: ${preferences.alertThresholdDb.toInt()} dB",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    GlassSlider(
                        value = preferences.alertThresholdDb,
                        onValueChange = { viewModel.setAlertThresholdDb(it) },
                        valueRange = 40f..120f,
                        steps = 15,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Cooldown: ${preferences.alertCooldownSeconds}s",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    GlassSlider(
                        value = preferences.alertCooldownSeconds.toFloat(),
                        onValueChange = { viewModel.setAlertCooldownSeconds(it.toInt()) },
                        valueRange = 1f..10f,
                        steps = 8,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Haptic Vibration Alert",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Vibrate device when threshold is exceeded",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        GlassSwitch(
                            checked = preferences.alertVibrationEnabled,
                            onCheckedChange = { viewModel.setAlertVibrationEnabled(it) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 3: Display & Appearance
        LiquidSettingsGroupCard(
            title = "Display & Theme",
            icon = Icons.Default.Brightness4
        ) {
            Column {
                Text(
                    text = "Theme Mode",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassSegmentedControl(
                    items = ThemeMode.entries,
                    selectedItem = preferences.themeMode,
                    onItemSelected = { viewModel.setThemeMode(it) },
                    modifier = Modifier.fillMaxWidth()
                ) { mode ->
                    when (mode) {
                        ThemeMode.SYSTEM -> "System"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> "Dark"
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Keep Screen On",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Prevent screen timeout while meter is running",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    GlassSwitch(
                        checked = preferences.keepScreenOn,
                        onCheckedChange = { viewModel.setKeepScreenOn(it) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Graph Grid",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Draw horizontal decibel guideline grid on charts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    GlassSwitch(
                        checked = preferences.showGraphGrid,
                        onCheckedChange = { viewModel.setShowGraphGrid(it) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 3b: Home Screen Widget & Privacy
        LiquidSettingsGroupCard(
            title = "Home Screen Widget",
            icon = Icons.Default.Widgets
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide Widget Measurements",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Mask live dB figures on your home screen widget until opened",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    GlassSwitch(
                        checked = preferences.hideWidgetMeasurements,
                        onCheckedChange = { viewModel.setHideWidgetMeasurements(it) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val previewMasked = preferences.hideWidgetMeasurements || widgetState.hideMeasurements
                val previewShape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(previewShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), previewShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), previewShape)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Widget Preview (${widgetState.weightingModeCode})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ElectricCyan
                        )
                        Text(
                            text = widgetState.meterStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (previewMasked) "--.- dB (Hidden)" else String.format(Locale.US, "%.1f dB • %s", widgetState.latestDb, widgetState.categoryTitle),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (previewMasked) {
                            "Privacy mode active. Tap widget to open dB Meter."
                        } else {
                            String.format(
                                Locale.US,
                                "Min %.1f  •  Avg %.1f  •  Max %.1f",
                                widgetState.minDb,
                                widgetState.avgDb,
                                widgetState.maxDb
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                GlassButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(context, SoundWidgetReceiver::class.java)
                            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                val launched = appWidgetManager.requestPinAppWidget(provider, null, null)
                                widgetPinStatus = if (launched) {
                                    "Pin prompt requested from your launcher."
                                } else {
                                    "Use your launcher widget picker to add dB Meter."
                                }
                            } else {
                                widgetPinStatus = "Launcher does not support in-app pinning. Add from home screen widgets."
                            }
                        } else {
                            widgetPinStatus = "Long-press your home screen and choose Widgets -> dB Meter."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Add Widget to Home Screen",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                widgetPinStatus?.let { status ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 4: App Updates
        LiquidSettingsGroupCard(
            title = "App Updates",
            icon = Icons.Default.SystemUpdate
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Installed Version",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val badgeShape = RoundedCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(WarmAmber.copy(alpha = 0.18f), badgeShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = preferences.updateChannel.ifBlank { BuildConfig.RELEASE_CHANNEL },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = WarmAmber
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Liquid Glass Renderer",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activeGlassTierName(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Check for Updates",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Check for new releases on startup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    GlassSwitch(
                        checked = preferences.autoCheckUpdates,
                        onCheckedChange = { updateViewModel.setAutoCheckUpdates(it) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update Status",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val displayedStatus = updateUiState.statusMessage ?: preferences.lastUpdateCheckStatus
                        Text(
                            text = displayedStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (displayedStatus.contains("fail", ignoreCase = true) ||
                                displayedStatus.contains("error", ignoreCase = true) ||
                                displayedStatus.contains("404", ignoreCase = true) ||
                                displayedStatus.contains("rate limit", ignoreCase = true)
                            ) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassButton(
                        onClick = { updateViewModel.checkForUpdates(manual = true) },
                        enabled = !updateUiState.isChecking,
                        isPrimary = true,
                        accentColor = ElectricCyan,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                    ) {
                        if (updateUiState.isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CHECKING...",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CHECK UPDATES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    color = Color.White
                                )
                            )
                        }
                    }

                    GlassButton(
                        onClick = { updateViewModel.openWhatsNewManually() },
                        isPrimary = false,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "WHAT'S NEW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassButton(
            onClick = { showResetDialog = true },
            isPrimary = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            cornerRadius = 18.dp
        ) {
            Text(
                text = "RESET ALL SETTINGS TO DEFAULTS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.error
                )
            )
        }

        Spacer(modifier = Modifier.height(bottomClearance))
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Reset Settings?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "This will restore all audio response, alert, and appearance preferences to their factory default settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetToDefaults()
                        showResetDialog = false
                    },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "Reset",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LiquidSettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}
