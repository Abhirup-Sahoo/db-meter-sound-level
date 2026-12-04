package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoCell
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.components.LiquidGlassButton
import com.ninemoonsmusic.dbmeter.ui.components.LiquidGlassCard
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

@Composable
fun PrivacyPolicyScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Privacy Policy",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Hero Card
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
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
                    text = "dB Meter – Sound Level is committed to total privacy. The app requires microphone access solely to compute sound pressure levels in real time. We do not record, store, transmit, or monetize your data in any form.",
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
            title = "4. In-App Updates & Minimal Permission",
            description = "The application requests only RECORD_AUDIO when measuring acoustic sound, uses zero third-party analytics or ads, and uses network access solely to check optional update release metadata.",
            icon = Icons.Default.NoCell
        )

        Spacer(modifier = Modifier.height(20.dp))

        LiquidGlassButton(
            onClick = onNavigateBack,
            isPrimary = true,
            accentColor = ElectricCyan,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(18.dp)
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

        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
private fun PrivacyPointLiquidCard(
    title: String,
    description: String,
    icon: ImageVector
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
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
