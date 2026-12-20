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
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.data.update.DownloadPhase
import com.ninemoonsmusic.dbmeter.data.update.UpdateEligibility
import com.ninemoonsmusic.dbmeter.domain.model.UpdateChannel
import com.ninemoonsmusic.dbmeter.ui.glass.LocalAmbientGlassBackdrop
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassCard
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.theme.CoralRed
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.WarmAmber
import java.util.Locale

@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    installedVersionCode: Long = 0L,
    activeUpdateChannel: String = updateInfo.releaseChannel,
    isDownloading: Boolean = false,
    downloadProgressPercent: Int = 0,
    downloadPhase: DownloadPhase = DownloadPhase.IDLE,
    downloadedBytes: Long = 0L,
    totalBytes: Long = -1L,
    isDownloadIndeterminate: Boolean = false,
    downloadSpeedBytesPerSec: Long = 0L,
    verificationStatus: String? = null,
    statusMessage: String? = null,
    onUpdateNow: () -> Unit,
    onCancelDownload: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val eligibility = if (installedVersionCode > 0L) {
        AppUpdateInfo.evaluateEligibility(installedVersionCode, updateInfo.versionCode.toLong())
    } else {
        UpdateEligibility.UPDATE_AVAILABLE
    }
    val canOfferInstall = eligibility == UpdateEligibility.UPDATE_AVAILABLE && updateInfo.downloadUrl.isNotBlank()
    val activeChannelLabel = UpdateChannel.fromApiName(activeUpdateChannel).displayName
    val updateTypeLabel = if (updateInfo.releaseChannel.equals("Beta", ignoreCase = true)) {
        "Beta prerelease"
    } else {
        "Stable release"
    }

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
                AppGlassCard(
                    preset = AppGlassPreset.REGULAR,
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

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (updateInfo.isMandatory) "Mandatory Update" else "Update Available",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val buildBadge = if (updateInfo.versionCode > 0) " (Build ${updateInfo.versionCode})" else ""
                                Text(
                                    text = "Version ${updateInfo.versionName}$buildBadge",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (updateInfo.isMandatory) CoralRed else ElectricCyan
                                )
                                Text(
                                    text = "Active channel: $activeChannelLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = updateTypeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (updateInfo.releaseChannel.equals("Beta", ignoreCase = true)) WarmAmber else LevelGreen
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Metadata Pills (Date, Size) + Filename Row
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (updateInfo.releaseDate.isNotBlank()) {
                                    MetadataChip(text = "Released: ${updateInfo.releaseDate}")
                                }
                                if (updateInfo.apkSizeMb > 0.0) {
                                    MetadataChip(text = String.format(Locale.US, "Size: %.1f MB", updateInfo.apkSizeMb))
                                }
                            }
                            if (updateInfo.assetName.isNotBlank()) {
                                MetadataChip(text = "Package: ${updateInfo.assetName}")
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Formatted What's New Changelog Box
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = "What's New",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            if (updateInfo.changelogNew.isNotEmpty()) {
                                Text(
                                    text = "NEW",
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
                                    text = "IMPROVED",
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
                                    text = "FIXED",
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
                                    text = "Includes performance enhancements, bug fixes, and stability improvements.",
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
                            val isIndet = isDownloadIndeterminate ||
                                downloadPhase == DownloadPhase.CONNECTING ||
                                downloadPhase == DownloadPhase.VERIFYING
                            val fraction = (downloadProgressPercent.coerceIn(0, 100)) / 100f
                            val speedLabel = OpticInteractionPolicy.formatDownloadSpeed(downloadSpeedBytesPerSec)
                            val sizeLabel = if (totalBytes > 0L) {
                                String.format(
                                    Locale.US,
                                    "%.1f / %.1f MB",
                                    downloadedBytes / (1024.0 * 1024.0),
                                    totalBytes / (1024.0 * 1024.0)
                                )
                            } else if (downloadedBytes > 0L) {
                                String.format(Locale.US, "%.1f MB", downloadedBytes / (1024.0 * 1024.0))
                            } else {
                                ""
                            }

                            SmokedGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 18.dp,
                                accentColor = ElectricCyan,
                                elevation = 3.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        GlassProgressIndicator(
                                            progress = fraction,
                                            indeterminate = isIndet,
                                            style = GlassProgressStyle.CircularRing,
                                            accentColor = ElectricCyan,
                                            modifier = Modifier.size(54.dp)
                                        ) {
                                            Text(
                                                text = when {
                                                    downloadPhase == DownloadPhase.CONNECTING -> "..."
                                                    downloadPhase == DownloadPhase.VERIFYING -> "CHK"
                                                    isIndet -> "..."
                                                    else -> "$downloadProgressPercent%"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 11.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = when (downloadPhase) {
                                                    DownloadPhase.CONNECTING -> "Connecting to release server..."
                                                    DownloadPhase.VERIFYING -> "Verifying APK & signature..."
                                                    DownloadPhase.READY -> "Ready to install"
                                                    else -> "Downloading APK"
                                                },
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (sizeLabel.isNotEmpty() || speedLabel.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = listOf(sizeLabel, speedLabel)
                                                        .filter { it.isNotEmpty() }
                                                        .joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    GlassProgressIndicator(
                                        progress = fraction,
                                        indeterminate = isIndet,
                                        style = GlassProgressStyle.LinearPill,
                                        accentColor = ElectricCyan
                                    )
                                }
                            }
                        } else if (!verificationStatus.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val isOk = downloadPhase == DownloadPhase.READY
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (isOk) LevelGreen else CoralRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = verificationStatus,
                                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                    color = if (isOk) LevelGreen else CoralRed
                                )
                            }
                        } else if (!canOfferInstall && installedVersionCode > 0L) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val reason = when (eligibility) {
                                UpdateEligibility.ALREADY_UP_TO_DATE ->
                                    "Already installed: Build $installedVersionCode matches this release."
                                UpdateEligibility.BLOCK_DOWNGRADE ->
                                    "Downgrade blocked: Build ${updateInfo.versionCode} is older than installed Build $installedVersionCode."
                                UpdateEligibility.UPDATE_AVAILABLE ->
                                    "Download URL unavailable for this release."
                            }
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                color = WarmAmber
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
                            if (isDownloading && onCancelDownload != null) {
                                SmokedGlassButton(
                                    onClick = onCancelDownload,
                                    isPrimary = false,
                                    isDestructive = true,
                                    cornerRadius = AppGlassTokens.ButtonRadius,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = "Cancel Download",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            } else if (!updateInfo.isMandatory) {
                                SmokedGlassButton(
                                    onClick = onDismiss,
                                    enabled = !isDownloading,
                                    isPrimary = false,
                                    cornerRadius = AppGlassTokens.ButtonRadius,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = if (canOfferInstall) "Later" else "Close",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }

                            if (canOfferInstall) {
                                SmokedGlassButton(
                                    onClick = onUpdateNow,
                                    enabled = !isDownloading,
                                    isPrimary = true,
                                    accentColor = if (updateInfo.isMandatory) CoralRed else ElectricCyan,
                                    cornerRadius = AppGlassTokens.ButtonRadius,
                                    modifier = Modifier
                                        .weight(if (updateInfo.isMandatory && !isDownloading) 1f else 1.2f)
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            isDownloading -> when (downloadPhase) {
                                                DownloadPhase.VERIFYING -> "VERIFYING..."
                                                else -> "DOWNLOADING..."
                                            }
                                            downloadPhase == DownloadPhase.FAILED -> "RETRY UPDATE"
                                            else -> "UPDATE NOW"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.5.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataChip(text: String) {
    val pillShape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), pillShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
