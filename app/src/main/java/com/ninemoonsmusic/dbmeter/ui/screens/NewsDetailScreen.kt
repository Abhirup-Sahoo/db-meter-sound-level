package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.ui.components.GlassTopBar
import com.ninemoonsmusic.dbmeter.ui.components.LiquidGlassButton
import com.ninemoonsmusic.dbmeter.ui.components.LiquidGlassSurface
import com.ninemoonsmusic.dbmeter.ui.components.NewsThumbnailImage
import com.ninemoonsmusic.dbmeter.ui.components.OpticSurfaceStyle
import com.ninemoonsmusic.dbmeter.ui.components.liquidEntrance
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.viewmodel.NewsDetailViewModel

@Composable
fun NewsDetailScreen(
    articleId: String,
    viewModel: NewsDetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isDark = isAppDarkTheme()
    val accent = if (isDark) AppGlassTokens.DarkTealPrimary else AppGlassTokens.LightTealPrimary

    LaunchedEffect(articleId) {
        viewModel.loadArticleById(articleId)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopBar(
            title = "Article Summary",
            subtitle = uiState.article?.category?.displayName,
            onNavigateBack = onNavigateBack
        )

        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = accent)
                }
            }

            uiState.article == null -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassSurface(
                        cornerRadius = AppGlassTokens.ExpressiveHeroRadius,
                        accentColor = LevelOrange,
                        dark = isDark,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Article Not Found",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "This cached article is no longer available. Return to Global Sound News to refresh.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LiquidGlassButton(onClick = onNavigateBack, isPrimary = true, accentColor = accent) {
                                Text("Back to News", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            else -> {
                val article = uiState.article!!
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!article.thumbnailUrl.isNullOrBlank()) {
                        LiquidGlassSurface(
                            cornerRadius = AppGlassTokens.ExpressiveHeroRadius,
                            accentColor = accent,
                            dark = isDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidEntrance(index = 0)
                        ) {
                            NewsThumbnailImage(
                                thumbnailUrl = article.thumbnailUrl,
                                articleUrl = article.originalUrl,
                                contentDescription = article.headline,
                                fallbackLabel = article.category.displayName,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(26.dp))
                            )
                        }
                    }

                    LiquidGlassSurface(
                        cornerRadius = AppGlassTokens.ExpressiveHeroRadius,
                        accentColor = accent,
                        style = OpticSurfaceStyle.CLEAR_LIQUID,
                        elevation = 0.dp,
                        dark = isDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidEntrance(index = 1)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
                                    .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = article.category.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.7.sp
                                    ),
                                    color = accent
                                )
                            }

                            Text(
                                text = article.headline,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 30.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val regionSuffix = article.region?.let { " • $it" }.orEmpty()
                            Text(
                                text = "${article.sourceName}$regionSuffix • ${article.publishedDateLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                            )

                            Text(
                                text = article.summary,
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                text = "Concise in-app digest from ${article.sourceName}. Open the publisher's page to read the full report.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!uiState.openErrorMessage.isNullOrBlank()) {
                                Text(
                                    text = uiState.openErrorMessage!!,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            LiquidGlassButton(
                                onClick = { viewModel.openOriginalArticle(context, article.originalUrl) },
                                isPrimary = true,
                                accentColor = accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Open Original Article",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .height(24.dp)
                    )
                }
            }
        }
    }
}
