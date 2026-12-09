package com.ninemoonsmusic.dbmeter.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.ui.components.*
import com.ninemoonsmusic.dbmeter.ui.glass.GlassMaterial
import com.ninemoonsmusic.dbmeter.ui.glass.GlassSurface
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.LevelRed
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue
import com.ninemoonsmusic.dbmeter.ui.viewmodel.MeterViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SoundNewsUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Locale

@Composable
fun MeterScreen(
    viewModel: MeterViewModel,
    newsUiState: SoundNewsUiState = SoundNewsUiState(isLoading = false),
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp,
    onNavigate: (Screen) -> Unit = {},
    onViewAllNews: () -> Unit = {},
    onOpenArticle: (NewsArticle) -> Unit = {},
    onOpenOriginalSource: (NewsArticle) -> Unit = {},
    onRetryNews: () -> Unit = {},
    pendingStartFromWidget: Boolean = false,
    onWidgetStartHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val dark = isAppDarkTheme()
    val userPrefs by remember(viewModel) {
        viewModel.uiState.map { it.userPreferences }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = UserPreferences())

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Premium dB Meter App Header & Quick Workspace Bar
        WorkspaceToolbar(
            currentRoute = Screen.Meter.route,
            onNavigate = onNavigate
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Floating Status Indicator Pills (recompose strictly on settings change, never 10Hz dB ticks)
        val pillMaterial = remember(dark) { GlassMaterial.clear(dark) }
        val activeSpeedLabel = userPrefs.responseSpeed.displayName
        val activeWeightCode = userPrefs.weightingMode.code
        val activeCalOffset = userPrefs.calibrationOffset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassSurface(
                material = pillMaterial,
                cornerRadius = 16.dp,
                dark = dark,
                engravedInk = false,
                modifier = Modifier.wrapContentSize()
            ) {
                Text(
                    text = "$activeSpeedLabel • $activeWeightCode-Wt",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.5.dp)
                )
            }
            GlassSurface(
                material = pillMaterial,
                cornerRadius = 16.dp,
                dark = dark,
                engravedInk = false,
                modifier = Modifier.wrapContentSize()
            ) {
                Text(
                    text = String.format(Locale.US, "Cal: %+.1f dB", activeCalOffset),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2 & 3. Global Sound News Featured Section + Horizontal Latest Cards
        HomeGlobalSoundNewsSection(
            newsUiState = newsUiState,
            onViewAllNews = onViewAllNews,
            onOpenArticle = onOpenArticle,
            onOpenOriginalSource = onOpenOriginalSource,
            onRetry = onRetryNews
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 4, 5 & 6. Isolated Live Measurement Workspace (Gauge -> Controls -> Stats & Graph)
        MeterLiveWorkspace(
            viewModel = viewModel,
            context = context,
            pendingStartFromWidget = pendingStartFromWidget,
            onWidgetStartHandled = onWidgetStartHandled
        )

        // Exact WindowInsets + Floating Dock bottom clearance
        Spacer(modifier = Modifier.height(bottomClearance))
    }
}

@Composable
private fun MeterLiveWorkspace(
    viewModel: MeterViewModel,
    context: android.content.Context,
    pendingStartFromWidget: Boolean,
    onWidgetStartHandled: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showRationaleDialog by remember { mutableStateOf(false) }
    var showPermanentlyDeniedDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.sessionSavedMessage) {
        if (uiState.sessionSavedMessage != null) {
            delay(2600L)
            viewModel.clearSessionSavedMessage()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startMeasuring()
        } else {
            viewModel.notifyMicPermissionMissingForWidget()
            val activity = context as? Activity
            if (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)) {
                showRationaleDialog = true
            } else {
                showPermanentlyDeniedDialog = true
            }
        }
    }

    val onStartClick = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            viewModel.startMeasuring()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(pendingStartFromWidget) {
        if (pendingStartFromWidget) {
            onStartClick()
            onWidgetStartHandled()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 4. Main Sound Measurement Gauge + Category Card
        CircularDbGauge(
            currentDb = uiState.reading.currentDb,
            category = uiState.reading.category,
            modifier = Modifier.size(236.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        NoiseLevelCard(
            category = uiState.reading.category,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 5. Measurement Controls Row
        val isRunning = uiState.meterState == AudioMeterState.RUNNING
        val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
        val iconBtnSize = if (isCompactWidth) 42.dp else 50.dp
        val rowSpacing = if (isCompactWidth) 6.dp else 10.dp
        val labelFontSize = if (isCompactWidth) 11.sp else 12.sp
        val labelLetterSpacing = if (isCompactWidth) 0.2.sp else 0.8.sp

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(rowSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(
                onClick = {
                    when (uiState.meterState) {
                        AudioMeterState.RUNNING -> viewModel.pauseMeasuring()
                        AudioMeterState.PAUSED, AudioMeterState.IDLE, AudioMeterState.ERROR -> onStartClick()
                    }
                },
                modifier = Modifier
                    .weight(1.35f)
                    .height(50.dp),
                isPrimary = true,
                accentColor = if (isRunning) OceanBlue else ElectricCyan,
                cornerRadius = 18.dp
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(if (isCompactWidth) 17.dp else 21.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(if (isCompactWidth) 3.dp else 6.dp))
                Text(
                    text = when (uiState.meterState) {
                        AudioMeterState.RUNNING -> "PAUSE"
                        AudioMeterState.PAUSED -> "RESUME"
                        else -> "START"
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = labelFontSize,
                        letterSpacing = labelLetterSpacing,
                        color = Color.White
                    )
                )
            }

            GlassButton(
                onClick = { viewModel.pauseMeasuring() },
                enabled = isRunning,
                isPrimary = false,
                modifier = Modifier
                    .weight(1.05f)
                    .height(50.dp),
                cornerRadius = 18.dp
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(if (isCompactWidth) 16.dp else 19.dp),
                    tint = if (isRunning) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
                Spacer(modifier = Modifier.width(if (isCompactWidth) 3.dp else 4.dp))
                Text(
                    text = "STOP",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = labelFontSize,
                        letterSpacing = labelLetterSpacing,
                        color = if (isRunning) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                )
            }

            GlassIconButton(
                onClick = { viewModel.resetStatistics() },
                modifier = Modifier.size(iconBtnSize),
                accentColor = ElectricCyan,
                cornerRadius = 18.dp
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset Stats",
                    tint = ElectricCyan,
                    modifier = Modifier.size(if (isCompactWidth) 19.dp else 21.dp)
                )
            }

            val hasHistory = uiState.graphHistory.isNotEmpty()
            GlassIconButton(
                onClick = { showSaveDialog = true },
                enabled = hasHistory,
                modifier = Modifier.size(iconBtnSize),
                accentColor = ElectricCyan,
                cornerRadius = 18.dp
            ) {
                Icon(
                    imageVector = Icons.Default.BookmarkBorder,
                    contentDescription = "Save Session",
                    tint = if (hasHistory) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    modifier = Modifier.size(if (isCompactWidth) 19.dp else 21.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Active Threshold Alert / Error / Session Saved Status Banners
        AnimatedVisibility(visible = uiState.isAlertActive && !uiState.alertMessage.isNullOrBlank()) {
            GlassCard(
                cornerRadius = 16.dp,
                accentColor = LevelOrange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = LevelOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.alertMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
            GlassCard(
                cornerRadius = 16.dp,
                accentColor = LevelRed,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = LevelRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss error",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { viewModel.clearError() }
                    )
                }
            }
        }

        AnimatedVisibility(visible = !uiState.sessionSavedMessage.isNullOrBlank()) {
            GlassCard(
                cornerRadius = 16.dp,
                accentColor = LevelGreen,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clickable { viewModel.clearSessionSavedMessage() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = LevelGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.sessionSavedMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 6. Live Statistics & Realtime Decibel Graph
        StatisticsGrid(
            minDb = uiState.reading.minDb,
            avgDb = uiState.reading.avgDb,
            maxDb = uiState.reading.maxDb,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        RealtimeDbGraph(
            history = uiState.graphHistory,
            minDb = uiState.reading.minDb,
            avgDb = uiState.reading.avgDb,
            maxDb = uiState.reading.maxDb,
            showGrid = uiState.userPreferences.showGraphGrid,
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
        )
    }

    if (showRationaleDialog) {
        PermissionRationaleDialog(
            onConfirm = {
                showRationaleDialog = false
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showRationaleDialog = false }
        )
    }

    if (showPermanentlyDeniedDialog) {
        PermissionPermanentlyDeniedDialog(
            onOpenSettings = {
                showPermanentlyDeniedDialog = false
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
            },
            onDismiss = { showPermanentlyDeniedDialog = false }
        )
    }

    if (showSaveDialog) {
        SaveSessionDialog(
            durationSeconds = uiState.elapsedSeconds,
            minDb = uiState.reading.minDb,
            avgDb = uiState.reading.avgDb,
            maxDb = uiState.reading.maxDb,
            onDismiss = { showSaveDialog = false },
            onSave = { name, note ->
                viewModel.saveCurrentSession(name, note)
                showSaveDialog = false
            }
        )
    }
}
