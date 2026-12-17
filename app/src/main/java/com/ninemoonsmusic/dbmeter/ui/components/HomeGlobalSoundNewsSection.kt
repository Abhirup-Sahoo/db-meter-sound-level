package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.ui.glass.OpticTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassButton
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassCard
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SoundNewsUiState

/**
 * Compact Global Sound News entry card pinned to the Home/Meter screen.
 *
 * Designed cleanly so Live Sound Measurement stays primary on Home while giving immediate
 * one-tap access to the full dedicated editorial [NewsScreen]. Accepts only [SoundNewsUiState]
 * and stable callbacks so 10 Hz audio measurement ticks never recompose News UI.
 */
@Composable
fun HomeGlobalSoundNewsSection(
    newsUiState: SoundNewsUiState,
    showNotificationOptIn: Boolean = false,
    onEnableNotifications: () -> Unit = {},
    onDismissNotificationOptIn: () -> Unit = {},
    onViewAllNews: () -> Unit,
    onOpenArticle: (NewsArticle) -> Unit,
    @Suppress("UNUSED_PARAMETER")
    onOpenOriginalSource: (NewsArticle) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    val accent = if (isDark) OpticTokens.DarkTealPrimary else OpticTokens.LightTealPrimary
    val featured = newsUiState.featuredArticle ?: newsUiState.allArticles.firstOrNull()
    val storyCount = newsUiState.allArticles.size
    val cardInteraction = remember { MutableInteractionSource() }
    val isCardPressed by cardInteraction.collectIsPressedAsState()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(visible = showNotificationOptIn) {
            SmokedOpticSurface(
                cornerRadius = 18.dp,
                accentColor = accent,
                elevation = 0.dp,
                dark = isDark,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Get alerts for verified global sound & noise reports",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    SmokedGlassButton(
                        onClick = onEnableNotifications,
                        isPrimary = true,
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = "Enable",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onDismissNotificationOptIn,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss notification opt-in",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        NativeLiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            preset = NativeLiquidGlassPreset.CLEAR,
            cornerRadius = NativeLiquidGlassTokens.HeroCornerRadius,
            accentColor = accent,
            useLiveBackdrop = true,
            onClick = onViewAllNews
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header strip: Section label + live count / offline status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "GLOBAL SOUND NEWS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.0.sp
                            ),
                            color = accent,
                            maxLines = 1
                        )
                    }

                    val isOfflineMode = newsUiState.isOffline || newsUiState.fromCache
                    val statusBadgeText = when {
                        newsUiState.isOffline && storyCount > 0 -> "Offline • $storyCount stories"
                        newsUiState.fromCache && storyCount > 0 -> "Cached • $storyCount stories"
                        storyCount > 0 -> "$storyCount stories"
                        newsUiState.isLoading -> "Updating..."
                        else -> "Unavailable"
                    }
                    val statusTint = if (isOfflineMode) LevelOrange else accent
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusTint.copy(alpha = if (isDark) 0.16f else 0.11f))
                            .border(0.75.dp, statusTint.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            color = statusTint,
                            maxLines = 1
                        )
                    }
                }

                // Compact featured teaser row OR clean loading/unavailable status
                when {
                    featured != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenArticle(featured) }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!featured.thumbnailUrl.isNullOrBlank()) {
                                NewsThumbnailImage(
                                    thumbnailUrl = featured.thumbnailUrl,
                                    contentDescription = featured.headline,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                SmokedOpticSurface(
                                    modifier = Modifier.size(64.dp),
                                    cornerRadius = 14.dp,
                                    accentColor = accent,
                                    elevation = 2.dp,
                                    contentAlignment = Alignment.Center,
                                    dark = isDark
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = featured.category.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = featured.headline,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 18.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${featured.sourceName} • ${featured.publishedDateLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    newsUiState.isLoading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ElectricCyan
                            )
                            Text(
                                text = "Loading acoustic & environmental news...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = LevelOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = newsUiState.errorMessage
                                    ?: "No cached sound news available right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            SmokedGlassButton(
                                onClick = onRetry,
                                isPrimary = false,
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry",
                                    tint = accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }

                androidx.compose.material3.HorizontalDivider(
                    thickness = 0.75.dp,
                    color = if (isDark) androidx.compose.ui.graphics.Color(0x22FFFFFF) else androidx.compose.ui.graphics.Color(0x1E0F172A)
                )

                NativeLiquidGlassButton(
                    onClick = onViewAllNews,
                    isPrimary = false,
                    accentColor = accent,
                    cornerRadius = NativeLiquidGlassTokens.ControlCornerRadius,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Explore Global Sound News",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
