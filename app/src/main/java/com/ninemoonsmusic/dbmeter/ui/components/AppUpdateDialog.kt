package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.ninemoonsmusic.dbmeter.ui.glass.LocalAmbientGlassBackdrop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.ui.theme.CoralRed
import com.ninemoonsmusic.dbmeter.ui.theme.DarkBackground
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.WarmAmber

@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    isDownloading: Boolean = false,
    downloadProgressPercent: Int = 0,
    statusMessage: String? = null,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = {
            if (!updateInfo.isMandatory && !isDownloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !updateInfo.isMandatory && !isDownloading,
            dismissOnClickOutside = !updateInfo.isMandatory && !isDownloading,
            usePlatformDefaultWidth = false
        )
    ) {
        CompositionLocalProvider(LocalAmbientGlassBackdrop provides null) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight(),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(26.dp),
                cornerRadius = 26.dp,
                accentColor = if (updateInfo.isMandatory) CoralRed else ElectricCyan,
                useLiveBackdrop = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    // Header row with Icon and Title
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (updateInfo.isMandatory) CoralRed.copy(alpha = 0.20f) else ElectricCyan.copy(alpha = 0.20f),
                                    RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (updateInfo.isMandatory) Icons.Default.Warning else Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = if (updateInfo.isMandatory) CoralRed else ElectricCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = if (updateInfo.isMandatory) "Mandatory Update" else "Update Available",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Version ${updateInfo.versionName} • ${updateInfo.releaseChannel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (updateInfo.isMandatory) CoralRed else ElectricCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Meta Details Pill (Date & Size)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (updateInfo.releaseDate.isNotBlank()) {
                            val pillShape = RoundedCornerShape(10.dp)
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), pillShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = updateInfo.releaseDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (updateInfo.apkSizeMb > 0.0) {
                            val pillShape = RoundedCornerShape(10.dp)
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), pillShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Size: %.1f MB".format(updateInfo.apkSizeMb),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Release notes changelog box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = "Release Notes:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        if (updateInfo.changelogNew.isNotEmpty()) {
                            Text(
                                text = "NEW:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = ElectricCyan
                            )
                            updateInfo.changelogNew.forEach { item ->
                                ChangelogItemRow(text = item, bulletColor = ElectricCyan)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (updateInfo.changelogImproved.isNotEmpty()) {
                            Text(
                                text = "IMPROVED:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = WarmAmber
                            )
                            updateInfo.changelogImproved.forEach { item ->
                                ChangelogItemRow(text = item, bulletColor = WarmAmber)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (updateInfo.changelogFixed.isNotEmpty()) {
                            Text(
                                text = "FIXED:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFF43D9A3)
                            )
                            updateInfo.changelogFixed.forEach { item ->
                                ChangelogItemRow(text = item, bulletColor = Color(0xFF43D9A3))
                            }
                        }

                        if (updateInfo.changelogNew.isEmpty() &&
                            updateInfo.changelogImproved.isEmpty() &&
                            updateInfo.changelogFixed.isEmpty()
                        ) {
                            Text(
                                text = "This update includes performance enhancements, bug fixes, and stability improvements.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (updateInfo.isMandatory) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "This update contains essential stability or security updates required to continue using the application.",
                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                            color = CoralRed
                        )
                    }

                    if (isDownloading) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { (downloadProgressPercent.coerceIn(0, 100)) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Downloading and verifying APK ($downloadProgressPercent%)...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (!statusMessage.isNullOrBlank() && !statusMessage.startsWith("Update available")) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                            color = CoralRed
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!updateInfo.isMandatory) {
                            LiquidGlassButton(
                                onClick = onDismiss,
                                enabled = !isDownloading,
                                isPrimary = false,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Later",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }

                        LiquidGlassButton(
                            onClick = onUpdateNow,
                            enabled = !isDownloading,
                            isPrimary = true,
                            accentColor = if (updateInfo.isMandatory) CoralRed else ElectricCyan,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(if (updateInfo.isMandatory) 1f else 1.2f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDownloading) "VERIFYING..." else "UPDATE NOW",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    color = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ChangelogItemRow(
    text: String,
    bulletColor: Color
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(bulletColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
