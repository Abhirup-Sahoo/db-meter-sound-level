package com.ninemoonsmusic.dbmeter.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.ui.components.AppUpdateDialog
import com.ninemoonsmusic.dbmeter.ui.components.GlassTopBar
import com.ninemoonsmusic.dbmeter.ui.glass.*
import com.ninemoonsmusic.dbmeter.ui.intro.StartupIntroOverlay
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.screens.*
import com.ninemoonsmusic.dbmeter.ui.viewmodel.AnalyticsViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.CalibrationViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.ExportViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.FrequencyAnalyzerViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.HistoryViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.MeterViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.NewsDetailViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SettingsViewModel
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.ui.viewmodel.LiveMeterSnapshot
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SoundNewsViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.UpdateViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.WorldMapViewModel
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetContract
import io.github.angelomarzocchi.glass.glassBackdrop
import io.github.angelomarzocchi.glass.prepareGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundMeterApp(
    meterViewModel: MeterViewModel = viewModel(),
    historyViewModel: HistoryViewModel = viewModel(),
    calibrationViewModel: CalibrationViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
    updateViewModel: UpdateViewModel = viewModel(),
    widgetAction: String? = null,
    widgetActionNonce: Int = 0,
    onWidgetActionConsumed: () -> Unit = {},
    newsArticleId: String? = null,
    openNewsFeed: Boolean = false,
    newsActionNonce: Int = 0,
    onNewsActionConsumed: () -> Unit = {},
    showStartupIntro: Boolean = false,
    onStartupIntroFinished: () -> Unit = {}
) {
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val darkTheme = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val ambientBackdrop = rememberGlassBackdrop()
    // Separate page backdrop records ambient background + scrolling NavHost content so sibling
    // floating chrome (dock & top bar) genuinely refracts cards, text, and charts underneath
    // without any glass surface inside NavHost ever recording itself.
    val pageBackdrop = rememberGlassBackdrop()
    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) {
            prepareGlass()
        }
    }

    ProvideAppGlassLighting {
    CompositionLocalProvider(
        LocalAmbientGlassBackdrop provides ambientBackdrop,
        LocalPrefersReducedMotion provides reducedMotion
    ) {
        // Avoid building and immediately tearing down heavy NavHost/AGSL trees before DataStore emits
        if (!updateUiState.isPrefsLoaded) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().glassBackdrop(ambientBackdrop)) {
                    AppAmbientBackground(dark = darkTheme)
                }
                if (showStartupIntro) {
                    StartupIntroOverlay(onFinished = onStartupIntroFinished)
                }
            }
            return@CompositionLocalProvider
        }

        var bypassWhatsNewForDeepLink by remember { mutableStateOf(false) }
        if (!newsArticleId.isNullOrBlank() || openNewsFeed || widgetAction != null) {
            bypassWhatsNewForDeepLink = true
        }

        // First-launch What's New experience rendered over real Ambient Liquid Glass backdrop
        if (updateUiState.shouldShowWhatsNew && !bypassWhatsNewForDeepLink) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().glassBackdrop(ambientBackdrop)) {
                    AppAmbientBackground(dark = darkTheme)
                }
                WhatsNewScreen(
                    onContinue = { updateViewModel.acknowledgeCurrentVersion() },
                    installedVersionName = updateUiState.installedVersionName,
                    installedVersionCode = updateUiState.installedVersionCode,
                    installedChannel = updateUiState.installedReleaseChannel
                )
                if (showStartupIntro) {
                    StartupIntroOverlay(onFinished = onStartupIntroFinished)
                }
            }
            return@CompositionLocalProvider
        }

        val analyticsViewModel: AnalyticsViewModel = viewModel()
        val frequencyAnalyzerViewModel: FrequencyAnalyzerViewModel = viewModel()
        val exportViewModel: ExportViewModel = viewModel()
        val soundNewsViewModel: SoundNewsViewModel = viewModel()
        val newsDetailViewModel: NewsDetailViewModel = viewModel()
        val worldMapViewModel: WorldMapViewModel = viewModel()
        val newsUiState by soundNewsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsPreferences by settingsViewModel.preferences.collectAsStateWithLifecycle()

        // Start fetching/loading cached Global Sound News asynchronously on IO and refresh if stale on resume
        LaunchedEffect(Unit) {
            soundNewsViewModel.ensureLoaded()
        }
        val appLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        androidx.compose.runtime.DisposableEffect(appLifecycleOwner) {
            val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    soundNewsViewModel.refreshIfStale()
                }
            }
            appLifecycleOwner.lifecycle.addObserver(obs)
            onDispose { appLifecycleOwner.lifecycle.removeObserver(obs) }
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Meter.route
        var pendingStartFromWidget by remember { mutableStateOf(false) }

        val navigateTopLevel: (Screen) -> Unit = remember(navController) {
            { screen ->
                val activeRoute = navController.currentDestination?.route
                if (activeRoute != screen.route) {
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }

        LaunchedEffect(widgetAction, widgetActionNonce, updateUiState.shouldShowWhatsNew) {
            if (!updateUiState.shouldShowWhatsNew && widgetAction != null) {
                when (widgetAction) {
                    SoundWidgetContract.ACTION_OPEN_ANALYTICS -> {
                        analyticsViewModel.selectLiveSession()
                        navigateTopLevel(Screen.Analytics)
                    }
                    SoundWidgetContract.ACTION_START_MEASURE -> {
                        pendingStartFromWidget = true
                        navigateTopLevel(Screen.Meter)
                    }
                    SoundWidgetContract.ACTION_OPEN_METER -> {
                        navigateTopLevel(Screen.Meter)
                    }
                }
                onWidgetActionConsumed()
            }
        }

        LaunchedEffect(newsArticleId, openNewsFeed, newsActionNonce, updateUiState.shouldShowWhatsNew, bypassWhatsNewForDeepLink) {
            if ((!updateUiState.shouldShowWhatsNew || bypassWhatsNewForDeepLink) && (newsArticleId != null || openNewsFeed)) {
                if (!newsArticleId.isNullOrBlank()) {
                    val matched = newsUiState.allArticles.firstOrNull { it.id == newsArticleId }
                    if (matched != null) {
                        newsDetailViewModel.setArticle(matched)
                    } else {
                        newsDetailViewModel.loadArticleById(newsArticleId)
                    }
                    navController.navigate(Screen.NewsDetail.routeFor(newsArticleId)) {
                        launchSingleTop = true
                    }
                } else if (openNewsFeed) {
                    navController.navigate(Screen.SoundNews.route) {
                        launchSingleTop = true
                    }
                }
                onNewsActionConsumed()
            }
        }

        val currentScreen = when (currentRoute) {
            Screen.Analytics.route -> Screen.Analytics
            Screen.FrequencyAnalyzer.route -> Screen.FrequencyAnalyzer
            Screen.Export.route -> Screen.Export
            Screen.History.route -> Screen.History
            Screen.Calibration.route -> Screen.Calibration
            Screen.Settings.route -> Screen.Settings
            Screen.About.route -> Screen.About
            Screen.Privacy.route -> Screen.Privacy
            Screen.WhatsNew.route -> Screen.WhatsNew
            Screen.SoundNews.route -> Screen.SoundNews
            Screen.WorldMap.route -> Screen.WorldMap
            Screen.AdMobDiagnostics.route -> Screen.AdMobDiagnostics
            else -> if (currentRoute.startsWith("news_detail/")) Screen.NewsDetail else Screen.Meter
        }

        val hideBars = currentRoute == Screen.Privacy.route ||
            currentRoute == Screen.WhatsNew.route ||
            currentRoute == Screen.SoundNews.route ||
            currentRoute == Screen.WorldMap.route ||
            currentRoute == Screen.AdMobDiagnostics.route ||
            currentRoute.startsWith("news_detail/")
        val density = LocalDensity.current
        // Match AppGlassNavigation's exact system inset + vertical padding (10dp top + 10dp bottom) + dock height (66dp)
        val dockSystemInsetBottom = WindowInsets.navigationBars
            .union(WindowInsets.displayCutout)
            .asPaddingValues()
            .calculateBottomPadding()
        val defaultDockTotalHeight = dockSystemInsetBottom + AppGlassTokens.NavDockHeight + 20.dp
        var measuredDockHeightDp by remember { mutableStateOf<Dp?>(null) }
        // Actual measured dock container height + 16.dp clear breathing gap above dock pill (zero inset double-counting)
        val dockClearance = computeBottomDockClearance(
            measuredDockHeightDp = measuredDockHeightDp?.value,
            fallbackDockHeightDp = defaultDockTotalHeight.value,
            breathingGapDp = 16f
        ).dp
        val defaultTopBarHeight = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding() + AppGlassTokens.TopBarHeight + 12.dp
        var measuredTopBarHeightDp by remember { mutableStateOf<Dp?>(null) }
        val topBarClearance = measuredTopBarHeightDp ?: defaultTopBarHeight
        Box(modifier = Modifier.fillMaxSize()) {
            // Recorded layer: ambient artwork + NavHost content. Floating top bar & bottom dock sit
            // OUTSIDE this layer as siblings so compose-glass bends real scrolling content under them.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassBackdrop(pageBackdrop)
            ) {
                Box(Modifier.fillMaxSize().glassBackdrop(ambientBackdrop)) {
                    AppAmbientBackground(dark = darkTheme)
                }

                NavHost(
                    navController = navController,
                    startDestination = Screen.Meter.route,
                    enterTransition = {
                        if (reducedMotion) {
                            EnterTransition.None
                        } else {
                            fadeIn(animationSpec = tween(durationMillis = 100)) +
                                scaleIn(
                                    initialScale = 0.99f,
                                    animationSpec = tween(durationMillis = 110)
                                )
                        }
                    },
                    exitTransition = {
                        if (reducedMotion) ExitTransition.None
                        else fadeOut(animationSpec = tween(durationMillis = 70))
                    },
                    popEnterTransition = {
                        if (reducedMotion) EnterTransition.None
                        else fadeIn(animationSpec = tween(durationMillis = 100))
                    },
                    popExitTransition = {
                        if (reducedMotion) ExitTransition.None
                        else fadeOut(animationSpec = tween(durationMillis = 70))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = if (hideBars) 0.dp else topBarClearance)
                ) {
                        composable(Screen.Meter.route) {
                            MeterScreen(
                                viewModel = meterViewModel,
                                newsUiState = newsUiState,
                                newsNotificationsEnabled = settingsPreferences.newsNotificationsEnabled,
                                newsNotificationPermissionPrompted = settingsPreferences.newsNotificationPermissionPrompted,
                                onMarkNewsPermissionPrompted = {
                                    settingsViewModel.markNewsNotificationPermissionPrompted()
                                },
                                bottomClearance = dockClearance,
                                onNavigate = navigateTopLevel,
                                onViewAllNews = {
                                    navController.navigate(Screen.SoundNews.route)
                                },
                                onOpenWorldMap = {
                                    navController.navigate(Screen.WorldMap.route)
                                },
                                onOpenArticle = { article ->
                                    newsDetailViewModel.setArticle(article)
                                    navController.navigate(Screen.NewsDetail.routeFor(article.id))
                                },
                                onOpenOriginalSource = { article ->
                                    newsDetailViewModel.openOriginalArticle(context, article.originalUrl)
                                },
                                onRetryNews = {
                                    soundNewsViewModel.refresh()
                                },
                                pendingStartFromWidget = pendingStartFromWidget,
                                onWidgetStartHandled = { pendingStartFromWidget = false }
                            )
                        }
                        composable(Screen.Analytics.route) {
                            AnalyticsScreen(
                                viewModel = analyticsViewModel,
                                onNavigate = navigateTopLevel,
                                onExportSession = { sessionId ->
                                    exportViewModel.selectSessionForExport(sessionId)
                                    navigateTopLevel(Screen.Export)
                                },
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.FrequencyAnalyzer.route) {
                            FrequencyAnalyzerScreen(
                                viewModel = frequencyAnalyzerViewModel,
                                onNavigate = navigateTopLevel,
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.Export.route) {
                            ExportScreen(
                                viewModel = exportViewModel,
                                onNavigate = navigateTopLevel,
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.History.route) {
                            HistoryScreen(
                                viewModel = historyViewModel,
                                bottomClearance = dockClearance,
                                onAnalyzeSession = { session ->
                                    analyticsViewModel.selectSavedSession(session)
                                    navigateTopLevel(Screen.Analytics)
                                },
                                onExportSession = { session ->
                                    exportViewModel.selectSessionForExport(session.id)
                                    navigateTopLevel(Screen.Export)
                                }
                            )
                        }
                        composable(Screen.Calibration.route) {
                            CalibrationScreen(
                                viewModel = calibrationViewModel,
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.Settings.route) {
                            SettingsScreen(
                                viewModel = settingsViewModel,
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.About.route) {
                            AboutScreen(
                                onNavigateToPrivacy = {
                                    navController.navigate(Screen.Privacy.route)
                                },
                                onNavigateToAdDiagnostics = {
                                    if (BuildConfig.DEBUG) {
                                        navController.navigate(Screen.AdMobDiagnostics.route)
                                    }
                                },
                                updateViewModel = updateViewModel,
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.SoundNews.route) {
                            NewsScreen(
                                newsViewModel = soundNewsViewModel,
                                newsDetailViewModel = newsDetailViewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenArticle = { article ->
                                    newsDetailViewModel.setArticle(article)
                                    navController.navigate(Screen.NewsDetail.routeFor(article.id))
                                }
                            )
                        }
                        composable(Screen.WorldMap.route) {
                            val meterState by meterViewModel.uiState.collectAsStateWithLifecycle()
                            val snapshot = LiveMeterSnapshot(
                                estimatedDb = meterState.reading.currentDb.toDouble(),
                                weightingMode = meterState.userPreferences.weightingMode.code,
                                responseSpeed = meterState.userPreferences.responseSpeed.name,
                                isCalibrated = meterState.userPreferences.calibrationOffset != 0.0f,
                                isMeasuring = meterState.meterState == AudioMeterState.RUNNING
                            )
                            WorldMapScreen(
                                viewModel = worldMapViewModel,
                                liveMeterSnapshot = snapshot,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                        composable(
                            route = Screen.NewsDetail.route,
                            arguments = listOf(navArgument("articleId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val articleId = backStackEntry.arguments?.getString("articleId").orEmpty()
                            NewsDetailScreen(
                                articleId = articleId,
                                viewModel = newsDetailViewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                        if (BuildConfig.DEBUG) {
                            composable(Screen.AdMobDiagnostics.route) {
                                AdMobDiagnosticsScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                        composable(Screen.Privacy.route) {
                            PrivacyPolicyScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.WhatsNew.route) {
                            WhatsNewScreen(
                                onContinue = {
                                    updateViewModel.acknowledgeCurrentVersion()
                                    navController.popBackStack()
                                },
                                installedVersionName = updateUiState.installedVersionName,
                                installedVersionCode = updateUiState.installedVersionCode,
                                installedChannel = updateUiState.installedReleaseChannel
                            )
                        }
                    }
            }
            // Floating glass top bar sits outside pageBackdrop as a sibling.
            if (!hideBars && !showStartupIntro) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .graphicsLayer()
                        .onSizeChanged { size ->
                            val hDp = with(density) { size.height.toDp() }
                            if (hDp > 0.dp && measuredTopBarHeightDp != hDp) {
                                measuredTopBarHeightDp = hDp
                            }
                        }
                ) {
                    GlassTopBar(
                        title = currentScreen.title,
                        backdrop = pageBackdrop
                    )
                }
            }
            // Floating glass navigation sits outside pageBackdrop so scrolling cards/text visibly refract.
            if (!hideBars && !showStartupIntro) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer()
                        .onSizeChanged { size ->
                            val hDp = with(density) { size.height.toDp() }
                            if (hDp > 0.dp && measuredDockHeightDp != hDp) {
                                measuredDockHeightDp = hDp
                            }
                        }
                ) {
                    AppGlassNavigation(
                        currentRoute = currentRoute,
                        onNavigate = navigateTopLevel,
                        backdrop = pageBackdrop,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            if (showStartupIntro) {
                StartupIntroOverlay(
                    onFinished = onStartupIntroFinished,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // In-App Update Notification Dialog
        val availableUpdate = updateUiState.updateAvailable
        if (!showStartupIntro && availableUpdate != null && updateUiState.showUpdateDialog) {
            AppUpdateDialog(
                updateInfo = availableUpdate,
                installedVersionCode = updateUiState.installedVersionCode,
                activeUpdateChannel = updateUiState.activeUpdateChannel,
                isDownloading = updateUiState.isDownloading,
                downloadProgressPercent = updateUiState.downloadProgressPercent,
                downloadPhase = updateUiState.downloadPhase,
                downloadedBytes = updateUiState.downloadedBytes,
                totalBytes = updateUiState.totalBytes,
                isDownloadIndeterminate = updateUiState.isDownloadIndeterminate,
                downloadSpeedBytesPerSec = updateUiState.downloadSpeedBytesPerSec,
                verificationStatus = updateUiState.verificationStatus,
                statusMessage = updateUiState.statusMessage,
                onUpdateNow = {
                    updateViewModel.downloadAndInstallUpdate(context, availableUpdate)
                },
                onCancelDownload = {
                    updateViewModel.cancelDownload()
                },
                onDismiss = {
                    updateViewModel.dismissUpdateDialog()
                }
            )
        }
    }
    }
}

/**
 * Pure clearance calculation shared by all top-level screens so content scrolls cleanly above the
 * floating navigation dock without double-counting system navigation insets.
 */
internal fun computeBottomDockClearance(
    measuredDockHeightDp: Float?,
    fallbackDockHeightDp: Float,
    breathingGapDp: Float = 16f
): Float {
    val safeMeasured = measuredDockHeightDp?.takeIf { it.isFinite() && it > 0f }
    val safeFallback = fallbackDockHeightDp.takeIf { it.isFinite() && it > 0f } ?: 0f
    val baseHeight = maxOf(safeMeasured ?: safeFallback, safeFallback)
    val gap = breathingGapDp.coerceAtLeast(0f)
    return baseHeight + gap
}
