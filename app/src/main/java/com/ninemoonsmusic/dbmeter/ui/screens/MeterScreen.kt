package com.ninemoonsmusic.dbmeter.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationManager
import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationPolicy
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.ui.components.*
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassCard
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.SonicViolet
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
    newsNotificationsEnabled: Boolean = true,
    newsNotificationPermissionPrompted: Boolean = false,
    onMarkNewsPermissionPrompted: () -> Unit = {},
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp,
    onNavigate: (Screen) -> Unit = {},
    onViewAllNews: () -> Unit = {},
    onOpenWorldMap: () -> Unit = {},
    onOpenArticle: (NewsArticle) -> Unit = {},
    onOpenOriginalSource: (NewsArticle) -> Unit = {},
    onRetryNews: () -> Unit = {},
    pendingStartFromWidget: Boolean = false,
    onWidgetStartHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val dark = isAppDarkTheme()
    val userPrefs by remember(viewModel) {
        viewModel.uiState.map { it.userPreferences }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = UserPreferences())
    var hasPostNotifPermission by remember {
        mutableStateOf(NewsNotificationManager.hasPostNotificationsPermission(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPostNotifPermission = NewsNotificationManager.hasPostNotificationsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val newsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPostNotifPermission = granted
        onMarkNewsPermissionPrompted()
    }
    val showNewsOptInBanner = NewsNotificationPolicy.shouldShowInAppNotificationOptIn(
        sdkInt = Build.VERSION.SDK_INT,
        hasPostNotificationsPermission = hasPostNotifPermission,
        alreadyPrompted = newsNotificationPermissionPrompted,
        newsNotificationsEnabled = newsNotificationsEnabled,
        hasLoadedNews = newsUiState.allArticles.isNotEmpty()
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = bottomClearance
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Premium dB Meter App Header & Quick Workspace Bar
        WorkspaceToolbar(
            currentRoute = Screen.Meter.route,
            onNavigate = onNavigate
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Regular Liquid Glass Telemetry Status Strip (recomputes strictly on settings change)
        val activeSpeedLabel = userPrefs.responseSpeed.displayName
        val activeWeightCode = userPrefs.weightingMode.code
        val activeCalOffset = userPrefs.calibrationOffset
        val dividerCol = if (dark) Color(0x28FFFFFF) else Color(0x220F172A)
        AppGlassCard(
            preset = AppGlassPreset.REGULAR,
            cornerRadius = AppGlassTokens.ControlCornerRadius,
            accentColor = ElectricCyan,
            useLiveBackdrop = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = activeSpeedLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .width(0.85.dp)
                        .fillMaxHeight()
                        .background(dividerCol)
                )
                Text(
                    text = "$activeWeightCode-Weighting",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ElectricCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .width(0.85.dp)
                        .fillMaxHeight()
                        .background(dividerCol)
                )
                Text(
                    text = String.format(Locale.US, "Cal %+.1f dB", activeCalOffset),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2 & 3. Hero Measurement Dial & Controls (10 Hz isolated from Home News)
        MeterHeroAndControlsSection(
            viewModel = viewModel,
            context = context,
            pendingStartFromWidget = pendingStartFromWidget,
            onWidgetStartHandled = onWidgetStartHandled
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 4. Isolated Compact Global Sound News Entry Card (0 Hz during measurement)
        Box(modifier = Modifier.liquidEntrance(index = 1)) {
            HomeGlobalSoundNewsSection(
                newsUiState = newsUiState,
                showNotificationOptIn = showNewsOptInBanner,
                onEnableNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        newsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onMarkNewsPermissionPrompted()
                    }
                },
                onDismissNotificationOptIn = onMarkNewsPermissionPrompted,
                onViewAllNews = onViewAllNews,
                onOpenArticle = onOpenArticle,
                onOpenOriginalSource = onOpenOriginalSource,
                onRetry = onRetryNews
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4b. Isolated Compact World Noise Map Entry Card (Beta)
        Box(modifier = Modifier.liquidEntrance(index = 2)) {
            HomeWorldMapCard(onOpenWorldMap = onOpenWorldMap)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 5. Live Statistics & Realtime Decibel Graph
        MeterStatsAndGraphSection(
            viewModel = viewModel,
            showGrid = userPrefs.showGraphGrid
        )
    }
}

@Composable
private fun MeterDialAndCategorySection(viewModel: MeterViewModel) {
    val reducedMotion = com.ninemoonsmusic.dbmeter.ui.glass.LocalPrefersReducedMotion.current == true
    val lifecycleOwner = LocalLifecycleOwner.current
    val rawDialState by remember(viewModel) {
        viewModel.uiState
            .map { state ->
                val isIdle = state.reading.currentDb <= 0f &&
                    (state.meterState == AudioMeterState.IDLE || state.meterState == AudioMeterState.RUNNING)
                Triple(state.reading.currentDb, state.reading.category, isIdle)
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = Triple(0f, com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory.VERY_QUIET, true)
    )

    val (rawDb, category, isIdlePlaceholder) = rawDialState
    val latestRawDb by rememberUpdatedState(rawDb)
    val latestIsIdle by rememberUpdatedState(isIdlePlaceholder)
    val smoother = remember { com.ninemoonsmusic.dbmeter.domain.model.DbDisplaySmoother() }
    var smoothedDb by remember { mutableStateOf(0f) }

    // Single frame-synced EMA display interpolation loop (zero coroutine churn on ~10 Hz updates;
    // raw AudioCaptureManager / History / Analytics / Export data remain completely untouched).
    LaunchedEffect(isIdlePlaceholder, reducedMotion, lifecycleOwner) {
        if (isIdlePlaceholder) {
            smoother.reset()
            smoothedDb = 0f
            return@LaunchedEffect
        }
        if (reducedMotion) {
            snapshotFlow { latestRawDb }
                .collect { nextRaw ->
                    if (nextRaw.isFinite() && nextRaw > 0f && !latestIsIdle) {
                        smoothedDb = smoother.update(
                            nextRaw,
                            android.os.SystemClock.elapsedRealtime(),
                            reducedMotion = true
                        ) ?: nextRaw
                    } else {
                        smoother.reset()
                        smoothedDb = 0f
                    }
                }
            return@LaunchedEffect
        }
        while (true) {
            androidx.compose.runtime.withFrameNanos { frameNanos ->
                val target = if (latestIsIdle || !latestRawDb.isFinite() || latestRawDb <= 0f) {
                    null
                } else {
                    latestRawDb
                }
                val frameMs = frameNanos / 1_000_000L
                val updated = smoother.update(target, frameMs, reducedMotion = false) ?: 0f
                if (kotlin.math.abs(updated - smoothedDb) >= 0.01f || (updated == 0f && smoothedDb != 0f)) {
                    smoothedDb = updated
                }
            }
        }
    }

    CircularDbGauge(
        currentDb = smoothedDb,
        category = category,
        modifier = Modifier.size(244.dp),
        showIdlePlaceholder = isIdlePlaceholder
    )

    Spacer(modifier = Modifier.height(6.dp))

    NoiseLevelCard(
        category = category,
        isStandby = isIdlePlaceholder,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun MeterHeroAndControlsSection(
    viewModel: MeterViewModel,
    context: android.content.Context,
    pendingStartFromWidget: Boolean,
    onWidgetStartHandled: () -> Unit
) {
    val discreteState by remember(viewModel) {
        viewModel.uiState
            .map { state ->
                MeterDiscreteControlState(
                    meterState = state.meterState,
                    hasHistory = state.graphHistory.isNotEmpty(),
                    isSavingSession = state.isSavingSession,
                    isSessionSaved = state.isSessionSaved,
                    isAlertActive = state.isAlertActive,
                    alertMessage = state.alertMessage,
                    errorMessage = state.errorMessage,
                    sessionSavedMessage = state.sessionSavedMessage
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = MeterDiscreteControlState())

    var showRationaleDialog by remember { mutableStateOf(false) }
    var showPermanentlyDeniedDialog by remember { mutableStateOf(false) }
    var saveDialogSnapshot by remember { mutableStateOf<com.ninemoonsmusic.dbmeter.ui.viewmodel.MeterUiState?>(null) }

    LaunchedEffect(discreteState.sessionSavedMessage) {
        if (discreteState.sessionSavedMessage != null) {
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

    val onStartClick = remember(context, viewModel, permissionLauncher) {
        {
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
        // 2. Live Circular Gauge & Category Card (strictly isolated 10 Hz leaf)
        MeterDialAndCategorySection(viewModel = viewModel)

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Measurement Controls Row (recomputes strictly on discrete state transitions, zero 10 Hz work)
        val isRunning = discreteState.meterState == AudioMeterState.RUNNING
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
                    when (discreteState.meterState) {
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
                    tint = LocalContentColor.current
                )
                Spacer(modifier = Modifier.width(if (isCompactWidth) 3.dp else 6.dp))
                Text(
                    text = when (discreteState.meterState) {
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
                        color = LocalContentColor.current
                    )
                )
            }

            GlassButton(
                onClick = { viewModel.stopMeasuring() },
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

            val canTriggerSave = discreteState.hasHistory && !discreteState.isSavingSession
            val isSavedState = discreteState.isSessionSaved
            val magneticScale by animateFloatAsState(
                targetValue = if (isSavedState) 1.07f else 1.0f,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                label = "magneticSaveScale"
            )
            val saveAccent = if (isSavedState) LevelGreen else ElectricCyan
            GlassIconButton(
                onClick = {
                    if (isSavedState) {
                        viewModel.saveCurrentSession("", "")
                    } else {
                        saveDialogSnapshot = viewModel.uiState.value
                    }
                },
                enabled = canTriggerSave,
                modifier = Modifier
                    .size(iconBtnSize)
                    .graphicsLayer {
                        scaleX = magneticScale
                        scaleY = magneticScale
                    },
                accentColor = saveAccent,
                cornerRadius = 18.dp
            ) {
                AnimatedContent(
                    targetState = isSavedState,
                    transitionSpec = {
                        (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.8f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.8f))
                    },
                    label = "magneticSaveIcon"
                ) { saved ->
                    Icon(
                        imageVector = if (saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (saved) "Session Saved" else "Save Session",
                        tint = when {
                            saved -> LevelGreen
                            canTriggerSave -> ElectricCyan
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        },
                        modifier = Modifier.size(if (isCompactWidth) 19.dp else 21.dp)
                    )
                }
            }
        }

        // Active Threshold Alert / Error / Session Saved Status Banners
        AnimatedVisibility(visible = discreteState.isAlertActive && !discreteState.alertMessage.isNullOrBlank()) {
            GlassNotificationBanner(
                title = "Noise Threshold Exceeded",
                message = discreteState.alertMessage.orEmpty(),
                icon = Icons.Default.Warning,
                accentColor = LevelOrange,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        AnimatedVisibility(visible = !discreteState.errorMessage.isNullOrBlank()) {
            GlassNotificationBanner(
                title = "Audio Input Alert",
                message = discreteState.errorMessage.orEmpty(),
                icon = Icons.Default.ErrorOutline,
                accentColor = LevelRed,
                onDismiss = { viewModel.clearError() },
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        AnimatedVisibility(visible = !discreteState.sessionSavedMessage.isNullOrBlank()) {
            GlassNotificationBanner(
                title = "Session Saved",
                message = discreteState.sessionSavedMessage.orEmpty(),
                icon = Icons.Default.CheckCircle,
                accentColor = LevelGreen,
                onClick = { viewModel.clearSessionSavedMessage() },
                modifier = Modifier.padding(top = 10.dp)
            )
        }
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

    saveDialogSnapshot?.let { snap ->
        SaveSessionDialog(
            durationSeconds = snap.elapsedSeconds,
            minDb = snap.reading.minDb,
            avgDb = snap.reading.avgDb,
            maxDb = snap.reading.maxDb,
            onDismiss = { saveDialogSnapshot = null },
            onSave = { name, note ->
                viewModel.saveCurrentSession(name, note)
                saveDialogSnapshot = null
            }
        )
    }
}

@Immutable
private data class MeterDiscreteControlState(
    val meterState: AudioMeterState = AudioMeterState.IDLE,
    val hasHistory: Boolean = false,
    val isSavingSession: Boolean = false,
    val isSessionSaved: Boolean = false,
    val isAlertActive: Boolean = false,
    val alertMessage: String? = null,
    val errorMessage: String? = null,
    val sessionSavedMessage: String? = null
)

@Composable
private fun MeterStatsAndGraphSection(
    viewModel: MeterViewModel,
    showGrid: Boolean
) {
    val statsState by remember(viewModel) {
        viewModel.uiState
            .map { state ->
                MeterStatsSnapshot(
                    minDb = state.reading.minDb,
                    avgDb = state.reading.avgDb,
                    maxDb = state.reading.maxDb,
                    graphHistory = state.graphHistory
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = MeterStatsSnapshot())

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE TELEMETRY",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = ElectricCyan
            )
            Text(
                text = "TAP VALUE TO COPY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))

        StatisticsGrid(
            minDb = statsState.minDb,
            avgDb = statsState.avgDb,
            maxDb = statsState.maxDb,
            modifier = Modifier
                .fillMaxWidth()
                .liquidEntrance(index = 2)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "REAL-TIME TRACE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = SonicViolet
            )
            Text(
                text = "30–110 dB",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))

        RealtimeDbGraph(
            history = statsState.graphHistory,
            minDb = statsState.minDb,
            avgDb = statsState.avgDb,
            maxDb = statsState.maxDb,
            showGrid = showGrid,
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .liquidEntrance(index = 3)
        )
    }
}

@Immutable
private data class MeterStatsSnapshot(
    val minDb: Float = 0f,
    val avgDb: Float = 0f,
    val maxDb: Float = 0f,
    val graphHistory: List<Float> = emptyList()
)
