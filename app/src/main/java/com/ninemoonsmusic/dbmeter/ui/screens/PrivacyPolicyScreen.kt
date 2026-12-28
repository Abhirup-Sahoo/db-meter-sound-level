package com.ninemoonsmusic.dbmeter.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoCell
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.data.ads.AdsManager
import com.ninemoonsmusic.dbmeter.ui.components.GlassButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassCard
import com.ninemoonsmusic.dbmeter.ui.components.GlassTopBar
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

@Composable
fun PrivacyPolicyScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isPrivacyOptionsRequired by AdsManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopBar(
            title = "Privacy Policy",
            onNavigateBack = onNavigateBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
        // Hero Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AppGlassTokens.HeroRadius,
            accentColor = ElectricCyan
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "100% On-Device & Private",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "dB Meter – Sound Level processes microphone audio strictly on your device to calculate real-time decibel levels. We never record audio files, capture voice content, or upload sound measurements.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        PrivacyPointLiquidCard(
            title = "1. Local In-Memory Audio Processing",
            description = "Microphone data is streamed strictly into a transient RAM buffer for digital signal calculation (RMS energy, A-weighting, and live FFT spectrum). Audio buffers are overwritten immediately in memory and never uploaded.",
            icon = Icons.Default.Mic
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPointLiquidCard(
            title = "2. Local Session Metrics & Exports Only",
            description = "At no point does the application record audio clips or store raw PCM audio files. When you explicitly save a session, only scalar decibel summaries and sampled dB timeline points are stored locally in app storage (and deleted when you delete a session). PDF and CSV reports are exported only to locations you choose via Android's document picker.",
            icon = Icons.Default.Lock
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPointLiquidCard(
            title = "3. Home Screen Widget Privacy",
            description = "The optional Home Screen Widget displays only non-sensitive recent measurement snapshots and never exposes session names or notes. You can mask live widget decibel figures anytime in Settings -> Home Screen Widget.",
            icon = Icons.Default.CheckCircle
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPointLiquidCard(
            title = "4. Advertising SDK, Consent & Updates",
            description = "The app displays Google AdMob banner (History) and native (Analytics) ads outside live Meter measurements and never adds third-party behavioral analytics SDKs. Google AdMob and Google UMP may process device identifiers, IP-based coarse location, and consent state in accordance with your privacy choices. Where required by regional law, you can manage or withdraw consent below.",
            icon = Icons.Default.NoCell
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPointLiquidCard(
            title = "5. Global Sound News Public Feeds",
            description = "When you open Global Sound News or enable periodic news alerts, the app fetches verified public RSS and Atom feeds over HTTPS and caches short summaries locally for offline reading. Global Sound News never requests location permissions, never accesses your microphone, requires no user account, and performs no personal tracking.",
            icon = Icons.Default.Public
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPointLiquidCard(
            title = "6. Optional World Noise Map (Beta, Opt-In Only)",
            description = "Viewing the World Noise Map loads public vector map tiles from OpenFreeMap without an account or API key. Contributing readings is strictly opt-in and OFF by default. If you choose to enable anonymous contribution, only an approximate ~5.5 km grid cell (derived from ACCESS_COARSE_LOCATION — never fine or background GPS), an estimated scalar dB value, weighting mode (A/Z), app version, and a weekly rotating SHA-256 hash are submitted. Audio recordings, raw PCM samples, and personal identity are never uploaded, and cells remain hidden until at least 3 distinct contributors report.",
            icon = Icons.Default.Public
        )

        if (isPrivacyOptionsRequired && activity != null) {
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton(
                onClick = { AdsManager.showPrivacyOptionsForm(activity) },
                isPrimary = false,
                accentColor = ElectricCyan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                cornerRadius = AppGlassTokens.ButtonRadius
            ) {
                Text(
                    text = "MANAGE AD PRIVACY CHOICES",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        GlassButton(
            onClick = onNavigateBack,
            isPrimary = true,
            accentColor = ElectricCyan,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            cornerRadius = AppGlassTokens.ButtonRadius
        ) {
            Text(
                text = "RETURN TO APP",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = Color.White
                )
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PrivacyPointLiquidCard(
    title: String,
    description: String,
    icon: ImageVector
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppGlassTokens.CardRadius
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
