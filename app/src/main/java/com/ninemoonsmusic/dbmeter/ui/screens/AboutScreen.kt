package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.R
import com.ninemoonsmusic.dbmeter.ui.components.GlassButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassCard
import com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.activeGlassTierName
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.viewmodel.UpdateViewModel

@Composable
fun AboutScreen(
    onNavigateToPrivacy: () -> Unit,
    onNavigateToNews: () -> Unit,
    onNavigateToAdDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier,
    updateViewModel: UpdateViewModel = viewModel(),
    bottomClearance: Dp = 120.dp
) {
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val preferences by updateViewModel.preferences.collectAsStateWithLifecycle()
    val displayedUpdateStatus = updateUiState.statusMessage
        ?: preferences?.lastUpdateCheckStatus
        ?: "Ready to check for updates"
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        // App Identity Glass Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            accentColor = ElectricCyan
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_db_meter_logo),
                    contentDescription = "dB Meter – Sound Level Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "dB Meter – Sound Level",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                val pillShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(ElectricCyan.copy(alpha = 0.16f), pillShape)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Version ${updateUiState.installedVersionName} (Build ${updateUiState.installedVersionCode}) • ${BuildConfig.RELEASE_CHANNEL}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan,
                            letterSpacing = 0.2.sp
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Global Sound News Entry Card
        LiquidAboutCard(
            title = "Global Sound News",
            icon = Icons.Default.Public
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Stay informed on global environmental noise policies, acoustic research, hearing health exposure advisories, and audio technology breakthroughs from verified public RSS/Atom sources.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GlassButton(
                    onClick = onNavigateToNews,
                    isPrimary = true,
                    accentColor = ElectricCyan,
                    cornerRadius = GlassTokens.ButtonRadius,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OPEN GLOBAL SOUND NEWS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = Color.White
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Compact App Updates Section (no repo URLs or developer controls)
        LiquidAboutCard(
            title = "App Updates",
            icon = Icons.Default.SystemUpdate
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            text = "Version ${updateUiState.installedVersionName} (Build ${updateUiState.installedVersionCode})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = BuildConfig.RELEASE_CHANNEL,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ElectricCyan
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Update Status",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = displayedUpdateStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (displayedUpdateStatus.contains("fail", ignoreCase = true) ||
                            displayedUpdateStatus.contains("error", ignoreCase = true) ||
                            displayedUpdateStatus.contains("404", ignoreCase = true) ||
                            displayedUpdateStatus.contains("rate limit", ignoreCase = true)
                        ) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassButton(
                        onClick = { updateViewModel.checkForUpdates(manual = true) },
                        enabled = !updateUiState.isChecking,
                        isPrimary = true,
                        accentColor = ElectricCyan,
                        cornerRadius = GlassTokens.ButtonRadius,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp)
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
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CHECK UPDATES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp,
                                    color = Color.White
                                )
                            )
                        }
                    }

                    GlassButton(
                        onClick = { updateViewModel.openWhatsNewManually() },
                        isPrimary = false,
                        cornerRadius = GlassTokens.ButtonRadius,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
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

        Spacer(modifier = Modifier.height(14.dp))

        // Card 1: Real Liquid Glass Architecture & Android Compatibility Disclosure
        LiquidAboutCard(
            title = "Liquid Glass Rendering Engine",
            icon = Icons.Default.AutoAwesome
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Active Tier: ${activeGlassTierName()}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElectricCyan
                )
                Text(
                    text = "dB Meter integrates GPU-accelerated Liquid Glass shaders powered by compose-glass. On Android 13+ (API 33+), custom AGSL RuntimeShaders perform real-time backdrop sampling, edge refraction, chromatic dispersion, tilt-driven key lighting, and internal light scattering.\n\nDevices running Android 12–12L (API 31–32) receive a RenderEffect Gaussian blur frosted fallback, while Android 7–11 (API 24–30) receive lightweight translucent glass surfaces with reflective hairline highlights.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 2: Measurement Method
        LiquidAboutCard(
            title = "Measurement Method",
            icon = Icons.Default.GraphicEq
        ) {
            Text(
                text = "dB Meter samples ambient acoustic pressure via the device microphone using 16-bit PCM digital streaming at 44.1 kHz. Decibels (dB SPL equivalent) are calculated using Root Mean Square (RMS) energy formulas and smoothed using IEC 61672-1 standard exponential time-weighting (Fast 125ms / Slow 1000ms).\n\nAll audio signals are processed purely in volatile RAM and immediately discarded. Audio is never recorded to disk, transmitted, or analyzed for speech.",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 3: Decibel Reference Standards
        LiquidAboutCard(
            title = "Decibel Reference Standards",
            icon = Icons.AutoMirrored.Filled.MenuBook
        ) {
            val levels = listOf(
                "0 – 20 dB" to "Rustling leaves, threshold of human hearing",
                "20 – 40 dB" to "Whisper, quiet library, calm bedroom",
                "40 – 60 dB" to "Normal conversational speech, quiet office",
                "60 – 70 dB" to "Busy restaurant, background music, vacuum cleaner",
                "70 – 85 dB" to "City traffic, noisy workplace, blender",
                "85 – 100 dB" to "Lawnmower, subway, factory equipment (OSHA limit)",
                "100 – 120 dB" to "Rock concert, siren, jackhammer (hearing damage risk)",
                "120 – 140 dB" to "Jet engine takeoff, pain threshold"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                levels.forEach { (range, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = range,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = ElectricCyan,
                            modifier = Modifier.width(96.dp)
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 4: Limitations
        LiquidAboutCard(
            title = "Hardware & Acoustic Limitations",
            icon = Icons.Default.Warning
        ) {
            Text(
                text = "This application is designed for environmental monitoring, hobbyist, and educational use. It is NOT a certified Class 1 or Class 2 Sound Level Meter.\n\nSmartphone hardware microphones vary across manufacturers and are optimized for human voice frequencies (300 Hz – 3.4 kHz). Smartphone cases, hardware AGC (automatic gain control), and microphone hole placement influence readings. Use the Calibration screen to adjust readings to your environment.",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 5: Developer & Privacy
        LiquidAboutCard(
            title = "Developer & Privacy",
            icon = Icons.Default.Info
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "dB Meter – Sound Level is developed by Nine Moons Music. The application uses internet access to check for software updates, fetch optional Global Sound News public RSS feeds, and handle Google AdMob / UMP consent outside live measurement. All sound level measurements operate strictly on-device in volatile RAM and are never recorded, analyzed for speech, or transmitted.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (BuildConfig.DEBUG) {
                    GlassButton(
                        onClick = onNavigateToAdDiagnostics,
                        isPrimary = false,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ADMOB DEVELOPER DIAGNOSTICS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
                GlassButton(
                    onClick = onNavigateToPrivacy,
                    isPrimary = true,
                    accentColor = ElectricCyan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    cornerRadius = 18.dp
                ) {
                    Icon(
                        imageVector = Icons.Default.PrivacyTip,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "VIEW PRIVACY POLICY",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = Color.White
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(bottomClearance))
    }
}

@Composable
private fun LiquidAboutCard(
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
                modifier = Modifier.padding(bottom = 12.dp)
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
