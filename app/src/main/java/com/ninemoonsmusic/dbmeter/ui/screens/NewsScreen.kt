package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import com.ninemoonsmusic.dbmeter.ui.components.GlassIconButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassSearchField
import com.ninemoonsmusic.dbmeter.ui.components.GlassTopBar
import com.ninemoonsmusic.dbmeter.ui.components.LiquidGlassButton
import com.ninemoonsmusic.dbmeter.ui.components.LiquidGlassSurface
import com.ninemoonsmusic.dbmeter.ui.components.LiquidGlassTabIndicator
import com.ninemoonsmusic.dbmeter.ui.components.NewsThumbnailImage
import com.ninemoonsmusic.dbmeter.ui.components.OpticInteractionPolicy
import com.ninemoonsmusic.dbmeter.ui.components.OpticSurfaceStyle
import com.ninemoonsmusic.dbmeter.ui.components.SmokedOpticSurface
import com.ninemoonsmusic.dbmeter.ui.components.expressivePressScale
import com.ninemoonsmusic.dbmeter.ui.components.liquidEntrance
import com.ninemoonsmusic.dbmeter.ui.glass.OpticTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.viewmodel.NewsDetailViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SoundNewsViewModel
import kotlinx.coroutines.delay

/**
 * Dedicated full-screen Editorial Global Sound News destination.
 *
 * Hierarchy:
 * 1. Expressive GlassTopBar + subtitle + manual refresh control
 * 2. Live Search capsule + Category filter chips
 * 3. Featured Story hero (16:9 visual)
 * 4. Horizontal Latest Dispatches carousel (distinct 16:10 magazine cards)
 * 5. Asymmetric Editorial News Feed (square right-aligned thumbnail + crisp left editorial stack)
 */
@Composable
fun NewsScreen(
    newsViewModel: SoundNewsViewModel,
    newsDetailViewModel: NewsDetailViewModel,
    onNavigateBack: () -> Unit,
    onOpenArticle: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by newsViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isDark = isAppDarkTheme()
    val accent = if (isDark) OpticTokens.DarkTealPrimary else OpticTokens.LightTealPrimary

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(OpticTokens.SearchDebounceMs)
            debouncedQuery = searchQuery.trim()
        }
    }

    LaunchedEffect(Unit) {
        newsViewModel.ensureLoaded()
    }

    val displayedArticles: List<NewsArticle> = remember(uiState.filteredArticles, debouncedQuery) {
        if (debouncedQuery.isBlank()) {
            uiState.filteredArticles
        } else {
            uiState.filteredArticles.filter { article ->
                OpticInteractionPolicy.matchesSearchQuery(
                    debouncedQuery,
                    article.headline,
                    article.summary,
                    article.sourceName,
                    article.region,
                    article.category.displayName
                )
            }
        }
    }

    val isSearching = debouncedQuery.isNotBlank()
    val featured = if (!isSearching) displayedArticles.firstOrNull() else null
    val carouselArticles = remember(featured, displayedArticles, isSearching) {
        if (!isSearching && displayedArticles.size > 2) {
            displayedArticles.drop(1).take(4)
        } else {
            emptyList()
        }
    }
    val feedArticles = remember(displayedArticles, carouselArticles, isSearching) {
        if (isSearching) {
            displayedArticles
        } else {
            val skipCount = 1 + carouselArticles.size
            if (displayedArticles.size > skipCount) displayedArticles.drop(skipCount) else emptyList()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Global Sound News",
            subtitle = "Acoustics, Noise Pollution & Audio Research",
            onNavigateBack = onNavigateBack,
            trailingContent = {
                GlassIconButton(
                    onClick = { newsViewModel.refresh() },
                    enabled = !uiState.isRefreshing && !uiState.isLoading,
                    modifier = Modifier.size(40.dp),
                    cornerRadius = 12.dp
                ) {
                    if (uiState.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = ElectricCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Sound News",
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        )

        if (uiState.isOffline || uiState.fromCache) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmokedOpticSurface(
                    cornerRadius = 14.dp,
                    accentColor = LevelOrange,
                    elevation = 2.dp,
                    dark = isDark,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = LevelOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (uiState.isOffline) {
                                "Offline mode • Showing verified cached dispatches"
                            } else {
                                "Loaded from local cache • Tap refresh for latest feeds"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { newsViewModel.refresh() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search sound news, sources, regions...",
                resultCountText = if (isSearching) "${displayedArticles.size} found" else null,
                modifier = Modifier.liquidEntrance(index = 0)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                item(key = "cat-all") {
                    EditorialCategoryPill(
                        label = "All",
                        selected = uiState.selectedCategory == null,
                        accent = accent,
                        isDark = isDark,
                        onClick = { newsViewModel.selectCategory(null) }
                    )
                }
                items(
                    items = NewsCategory.entries,
                    key = { "cat-${it.name}" }
                ) { category ->
                    EditorialCategoryPill(
                        label = category.displayName,
                        selected = uiState.selectedCategory == category,
                        accent = accent,
                        isDark = isDark,
                        onClick = { newsViewModel.selectCategory(category) }
                    )
                }
            }
        }

        when {
            uiState.isLoading && displayedArticles.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassSurface(
                        cornerRadius = OpticTokens.ExpressiveHeroRadius,
                        accentColor = accent,
                        dark = isDark,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = accent)
                            Text(
                                text = "Fetching Verified Sound News",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Synchronizing environmental noise, acoustic research & public health feeds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            displayedArticles.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassSurface(
                        cornerRadius = OpticTokens.ExpressiveHeroRadius,
                        accentColor = if (isSearching) accent else LevelOrange,
                        dark = isDark,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isSearching) Icons.Rounded.SearchOff else Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = if (isSearching) accent else LevelOrange,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = when {
                                    isSearching -> "No Matching Sound Articles"
                                    uiState.selectedCategory != null -> "No Stories in This Category"
                                    else -> "Global Sound News Unavailable"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = when {
                                    isSearching -> "Try another acoustic keyword, source, or region filter."
                                    uiState.errorMessage != null -> uiState.errorMessage!!
                                    else -> "Check internet connectivity and tap Retry to reload verified news sources."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            LiquidGlassButton(
                                onClick = {
                                    if (isSearching) searchQuery = ""
                                    else newsViewModel.refresh()
                                },
                                isPrimary = true,
                                accentColor = accent
                            ) {
                                Text(
                                    text = if (isSearching) "Clear Search" else "Retry Feeds",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 128.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (featured != null) {
                        item(key = "featured-${featured.id}") {
                            FeaturedArticleCard(
                                article = featured,
                                accent = accent,
                                isDark = isDark,
                                onReadArticle = { onOpenArticle(featured) },
                                onOpenOriginal = {
                                    newsDetailViewModel.openOriginalArticle(context, featured.originalUrl)
                                },
                                modifier = Modifier.liquidEntrance(index = 1)
                            )
                        }
                    }

                    if (carouselArticles.isNotEmpty()) {
                        item(key = "latest-carousel-header") {
                            EditorialSectionHeader(
                                title = "LATEST DISPATCHES",
                                trailingText = "${carouselArticles.size} highlighted",
                                accent = accent
                            )
                        }
                        item(key = "latest-carousel-row") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(end = 6.dp),
                                modifier = Modifier.liquidEntrance(index = 2)
                            ) {
                                items(
                                    items = carouselArticles,
                                    key = { "carousel-${it.id}" }
                                ) { article ->
                                    LatestNewsCarouselCard(
                                        article = article,
                                        accent = accent,
                                        isDark = isDark,
                                        onClick = { onOpenArticle(article) }
                                    )
                                }
                            }
                        }
                    }

                    if (feedArticles.isNotEmpty()) {
                        item(key = "feed-header") {
                            EditorialSectionHeader(
                                title = if (isSearching) "SEARCH RESULTS" else "MORE SOUND & ACOUSTIC REPORTS",
                                trailingText = "${feedArticles.size} articles",
                                accent = accent
                            )
                        }
                        itemsIndexed(
                            items = feedArticles,
                            key = { _, article -> "feed-${article.id}" }
                        ) { _, article ->
                            NewsArticleListCard(
                                article = article,
                                accent = accent,
                                isDark = isDark,
                                onClick = { onOpenArticle(article) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialSectionHeader(
    title: String,
    trailingText: String,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 13.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.05.sp
                ),
                color = accent
            )
        }
        Text(
            text = trailingText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditorialCategoryPill(
    label: String,
    selected: Boolean,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        if (selected) {
            LiquidGlassTabIndicator(
                modifier = Modifier.matchParentSize(),
                accentColor = accent,
                cornerRadius = 999.dp,
                dark = isDark
            )
        } else {
            SmokedOpticSurface(
                modifier = Modifier.matchParentSize(),
                cornerRadius = 999.dp,
                capsuleMode = true,
                elevation = 2.dp,
                dark = isDark,
                content = {}
            )
        }
        Box(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) {
                    if (isDark) Color(0xFFF3FBFF) else accent
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FeaturedArticleCard(
    article: NewsArticle,
    accent: Color,
    isDark: Boolean,
    onReadArticle: () -> Unit,
    onOpenOriginal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(isPressed = isPressed, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onReadArticle
            ),
        cornerRadius = OpticTokens.ExpressiveHeroRadius,
        accentColor = accent,
        style = OpticSurfaceStyle.CLEAR_LIQUID,
        pressedHighlight = isPressed,
        elevation = 0.dp,
        dark = isDark
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!article.thumbnailUrl.isNullOrBlank()) {
                NewsThumbnailImage(
                    thumbnailUrl = article.thumbnailUrl,
                    contentDescription = article.headline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
                            .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "FEATURED • ${article.category.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp
                            ),
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenOriginal)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Source",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Original Article",
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Text(
                    text = article.headline,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 26.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildAttributionLine(article),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Read",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LatestNewsCarouselCard(
    article: NewsArticle,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassCard(
        modifier = Modifier.width(248.dp),
        preset = com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset.CLEAR,
        cornerRadius = 20.dp,
        accentColor = accent,
        useLiveBackdrop = true,
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!article.thumbnailUrl.isNullOrBlank()) {
                NewsThumbnailImage(
                    thumbnailUrl = article.thumbnailUrl,
                    contentDescription = article.headline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .background(accent.copy(alpha = if (isDark) 0.14f else 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.72f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = article.category.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = article.headline,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${article.sourceName} • ${article.publishedDateLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NewsArticleListCard(
    article: NewsArticle,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(isPressed = isPressed, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        cornerRadius = OpticTokens.SurfaceRadius,
        accentColor = null,
        style = OpticSurfaceStyle.CLEAR_LIQUID,
        pressedHighlight = isPressed,
        elevation = 0.dp,
        dark = isDark
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = article.category.displayName.uppercase(),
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
                    text = article.headline,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 19.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildAttributionLine(article),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!article.thumbnailUrl.isNullOrBlank()) {
                NewsThumbnailImage(
                    thumbnailUrl = article.thumbnailUrl,
                    contentDescription = article.headline,
                    modifier = Modifier
                        .size(84.dp)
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
                        tint = accent.copy(alpha = 0.8f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

private fun buildAttributionLine(article: NewsArticle): String {
    val regionPart = article.region?.let { " • $it" }.orEmpty()
    return "${article.sourceName}$regionPart • ${article.publishedDateLabel}"
}
