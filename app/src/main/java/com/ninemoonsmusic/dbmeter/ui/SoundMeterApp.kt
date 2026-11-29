package com.ninemoonsmusic.dbmeter.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ninemoonsmusic.dbmeter.ui.components.AppUpdateDialog
import com.ninemoonsmusic.dbmeter.ui.components.FloatingLiquidGlassNavBar
import com.ninemoonsmusic.dbmeter.ui.glass.*
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.screens.*
import com.ninemoonsmusic.dbmeter.ui.viewmodel.CalibrationViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.HistoryViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.MeterViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SettingsViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.UpdateViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundMeterApp(
    meterViewModel: MeterViewModel = viewModel(),
    historyViewModel: HistoryViewModel = viewModel(),
    calibrationViewModel: CalibrationViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
    updateViewModel: UpdateViewModel = viewModel()
) {
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val darkTheme = isAppDarkTheme()
    val ambientBackdrop = rememberGlassBackdrop()
    val roomLight = rememberTiltKeyLight()

    CompositionLocalProvider(
        LocalAmbientGlassBackdrop provides ambientBackdrop,
        LocalTiltKeyLight provides roomLight
    ) {
        // First-launch What's New experience rendered over real Ambient Liquid Glass backdrop
        if (updateUiState.shouldShowWhatsNew) {
            Box(modifier = Modifier.fillMaxSize()) {
                AmbientGlassBackground(
                    dark = darkTheme,
                    modifier = Modifier
                        .fillMaxSize()
                        .glassBackdrop(ambientBackdrop)
                )
                WhatsNewScreen(
                    onContinue = { updateViewModel.acknowledgeCurrentVersion() }
                )
            }
            return@CompositionLocalProvider
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Meter.route

        val currentScreen = when (currentRoute) {
            Screen.History.route -> Screen.History
            Screen.Calibration.route -> Screen.Calibration
            Screen.Settings.route -> Screen.Settings
            Screen.About.route -> Screen.About
            Screen.Privacy.route -> Screen.Privacy
            Screen.WhatsNew.route -> Screen.WhatsNew
            else -> Screen.Meter
        }

        val hideBars = currentRoute == Screen.Privacy.route || currentRoute == Screen.WhatsNew.route
        val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // Exact clearance: floating dock (66.dp) + vertical dock margin (20.dp) + system gesture/nav inset + breathing room (16.dp)
        val dockClearance = navBarBottomInset + 102.dp

        Box(modifier = Modifier.fillMaxSize()) {
            // Layer 0 ONLY: Recorded once per theme/size into ambientBackdrop for cards, gauge, charts, & dock.
            AmbientGlassBackground(
                dark = darkTheme,
                modifier = Modifier
                    .fillMaxSize()
                    .glassBackdrop(ambientBackdrop)
            )

            // Layer 1: Main Screen Content (renders directly without full-screen nested FBO re-recording)
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        if (!hideBars) {
                            CenterAlignedTopAppBar(
                                expandedHeight = 50.dp,
                                windowInsets = WindowInsets.statusBars,
                                title = {
                                    Text(
                                        text = currentScreen.title,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.3).sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                    containerColor = Color.Transparent,
                                    scrolledContainerColor = Color.Transparent
                                )
                            )
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Meter.route,
                        enterTransition = { fadeIn(animationSpec = tween(durationMillis = 140, delayMillis = 60)) },
                        exitTransition = { fadeOut(animationSpec = tween(durationMillis = 80)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 140, delayMillis = 60)) },
                        popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 80)) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = if (hideBars) 0.dp else innerPadding.calculateTopPadding())
                    ) {
                        composable(Screen.Meter.route) {
                            MeterScreen(
                                viewModel = meterViewModel,
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.History.route) {
                            HistoryScreen(
                                viewModel = historyViewModel,
                                bottomClearance = dockClearance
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
                                updateViewModel = updateViewModel,
                                bottomClearance = dockClearance
                            )
                        }
                        composable(Screen.About.route) {
                            AboutScreen(
                                onNavigateToPrivacy = {
                                    navController.navigate(Screen.Privacy.route)
                                },
                                bottomClearance = dockClearance
                            )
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
                                }
                            )
                        }
                    }
            }

            // Layer 2: Floating Liquid Glass Bottom Navigation Dock (sibling over ambientBackdrop)
            if (!hideBars) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    FloatingLiquidGlassNavBar(
                        currentRoute = currentRoute,
                        onNavigate = { screen ->
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        backdrop = ambientBackdrop
                    )
                }
            }
        }

        // In-App Update Notification Dialog
        val availableUpdate = updateUiState.updateAvailable
        if (availableUpdate != null && updateUiState.showUpdateDialog) {
            AppUpdateDialog(
                updateInfo = availableUpdate,
                onUpdateNow = {
                    val downloadTarget = availableUpdate.downloadUrl.ifBlank { availableUpdate.releasePageUrl }
                    updateViewModel.openDownloadUrl(context, downloadTarget)
                },
                onDismiss = {
                    updateViewModel.dismissUpdateDialog()
                }
            )
        }
    }
}
