package com.ninemoonsmusic.dbmeter.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationManager
import com.ninemoonsmusic.dbmeter.data.news.NotificationPostEligibility
import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import com.ninemoonsmusic.dbmeter.ui.components.*
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SettingsViewModel
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetReceiver
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetRepository
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetState
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val widgetRepository = remember(context) { SoundWidgetRepository(context) }
    val widgetState by widgetRepository.stateFlow.collectAsStateWithLifecycle(initialValue = SoundWidgetState())
    var widgetPinStatus by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var notifEligibility by remember {
        mutableStateOf(NewsNotificationManager.checkEligibility(context, preferences.newsNotificationsEnabled))
    }
    var channelBlocked by remember { mutableStateOf(NewsNotificationManager.isChannelBlocked(context)) }
    val refreshNotifStatus = remember(context) {
        { enabled: Boolean ->
            notifEligibility = NewsNotificationManager.checkEligibility(context, enabled)
            channelBlocked = NewsNotificationManager.isChannelBlocked(context)
        }
    }
    LaunchedEffect(preferences.newsNotificationsEnabled) {
        refreshNotifStatus(preferences.newsNotificationsEnabled)
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshNotifStatus(preferences.newsNotificationsEnabled)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val newsNotifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.markNewsNotificationPermissionPrompted()
        refreshNotifStatus(viewModel.preferences.value.newsNotificationsEnabled)
    }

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
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = "Time Weighting",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Controls exponential time-weighting (IEC 61672-1). Fast responds quickly to short bursts. Slow smooths fluctuations for ambient measurement.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassToggle(
                    options = listOf(ResponseSpeed.FAST, ResponseSpeed.SLOW),
                    selected = preferences.responseSpeed,
                    onSelect = { viewModel.setResponseSpeed(it) },
                    label = { speed ->
                        when (speed) {
                            ResponseSpeed.FAST -> "Fast (125 ms)"
                            ResponseSpeed.SLOW -> "Slow (1000 ms)"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Frequency Weighting Filter",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "A-Weighting (dBA) approximates human ear sensitivity; Z-Weighting (dBZ) uses a flat un-attenuated response.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassToggle(
                    options = listOf(WeightingMode.Z_WEIGHTED, WeightingMode.A_WEIGHTED),
                    selected = preferences.weightingMode,
                    onSelect = { viewModel.setWeightingMode(it) },
                    label = { mode ->
                        when (mode) {
                            WeightingMode.Z_WEIGHTED -> "Z-Weighted (Flat)"
                            WeightingMode.A_WEIGHTED -> "A-Weighted (dBA)"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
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

                androidx.compose.animation.AnimatedVisibility(visible = preferences.alertEnabled) {
                    Column {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Alert Threshold",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${preferences.alertThresholdDb.toInt()} dB",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElectricCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        GlassSlider(
                            value = preferences.alertThresholdDb,
                            onValueChange = { viewModel.setAlertThresholdDb(it) },
                            valueRange = 40f..120f,
                            steps = 15,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Alert Cooldown",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${preferences.alertCooldownSeconds}s",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElectricCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        GlassSlider(
                            value = preferences.alertCooldownSeconds.toFloat(),
                            onValueChange = { viewModel.setAlertCooldownSeconds(it.toInt()) },
                            valueRange = 1f..10f,
                            steps = 8,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))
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
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 2b: Global Sound News Notifications
        LiquidSettingsGroupCard(
            title = "Global Sound News",
            icon = Icons.Default.Public
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "News Notifications",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Notify when periodic 12-hour refreshes discover new verified stories (Android schedule varies with battery & connectivity).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    GlassSwitch(
                        checked = preferences.newsNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setNewsNotificationsEnabled(enabled)
                            refreshNotifStatus(enabled)
                            if (enabled &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NewsNotificationManager.hasPostNotificationsPermission(context) &&
                                !preferences.newsNotificationPermissionPrompted
                            ) {
                                newsNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }

                if (preferences.newsNotificationsEnabled &&
                    (notifEligibility == NotificationPostEligibility.PERMISSION_DENIED ||
                        notifEligibility == NotificationPostEligibility.SYSTEM_NOTIFICATIONS_BLOCKED ||
                        channelBlocked)
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassNotificationBanner(
                        title = "System Permission Required",
                        message = if (channelBlocked || notifEligibility == NotificationPostEligibility.SYSTEM_NOTIFICATIONS_BLOCKED) {
                            "Global Sound News alerts are muted in Android Settings."
                        } else {
                            "Allow notifications so new stories appear in your shade."
                        },
                        icon = Icons.Default.NotificationsOff,
                        accentColor = LevelOrange,
                        actionLabel = "Open Settings",
                        onAction = {
                            NewsNotificationManager.openChannelOrAppNotificationSettings(context)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Channel: Global Sound News",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val statusText = when {
                            !preferences.newsNotificationsEnabled -> "Disabled in app Settings"
                            channelBlocked -> "Muted in Android channel settings"
                            notifEligibility == NotificationPostEligibility.PERMISSION_DENIED -> "Android permission denied"
                            notifEligibility == NotificationPostEligibility.SYSTEM_NOTIFICATIONS_BLOCKED -> "Blocked at OS level"
                            else -> "Active • 12-hour WorkManager schedule"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TextButton(
                        onClick = { NewsNotificationManager.openChannelOrAppNotificationSettings(context) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Channel Settings",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ElectricCyan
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
                GlassToggle(
                    options = ThemeMode.entries,
                    selected = preferences.themeMode,
                    onSelect = { viewModel.setThemeMode(it) },
                    label = { mode ->
                        when (mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        }
                    },
                    icon = { mode ->
                        when (mode) {
                            ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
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

                Spacer(modifier = Modifier.height(16.dp))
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
                    val isWidgetIdle = widgetState.meterStatus == "IDLE" && widgetState.latestDb <= 0f
                    Text(
                        text = when {
                            previewMasked -> "-- dB (Hidden)"
                            isWidgetIdle -> "-- dB • Ready"
                            else -> String.format(Locale.US, "%.1f dB • %s", widgetState.latestDb, widgetState.categoryTitle)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            previewMasked -> "Privacy mode active. Tap widget to open dB Meter."
                            isWidgetIdle -> "Min --  •  Avg --  •  Max --"
                            else -> String.format(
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

        Spacer(modifier = Modifier.height(20.dp))

        HorizontalDivider(
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        SmokedGlassButton(
            onClick = { showResetDialog = true },
            isPrimary = false,
            isDestructive = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            cornerRadius = AppGlassTokens.ButtonRadius
        ) {
            Text(
                text = "RESET ALL SETTINGS TO DEFAULTS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            )
        }

        Spacer(modifier = Modifier.height(bottomClearance))
    }

    if (showResetDialog) {
        GlassConfirmDialog(
            title = "Reset Settings?",
            message = "This will restore all audio response, alert, and appearance preferences to their factory default settings.",
            confirmLabel = "Reset",
            onConfirm = {
                viewModel.resetToDefaults()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false },
            isDestructive = true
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
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
