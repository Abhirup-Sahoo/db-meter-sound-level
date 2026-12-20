package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.data.repository.HistoryPeriod
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.ui.components.*
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.viewmodel.HistoryViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp,
    onAnalyzeSession: (SavedSession) -> Unit = {},
    onExportSession: (SavedSession) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedSessions by viewModel.savedSessions.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedSession by remember { mutableStateOf<SavedSession?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedSearchQuery by remember { mutableStateOf("") }
    var showClearRollingConfirm by remember { mutableStateOf(false) }
    var showClearSessionsConfirm by remember { mutableStateOf(false) }
    var holdHintMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(searchQuery) {
        delay(AppGlassTokens.SearchDebounceMs)
        debouncedSearchQuery = searchQuery
    }

    LaunchedEffect(holdHintMessage) {
        if (holdHintMessage != null) {
            delay(2200L)
            holdHintMessage = null
        }
    }

    val historyTabs = remember(savedSessions.size) {
        listOf(
            OpticTabItem(id = 0, label = "Rolling History"),
            OpticTabItem(id = 1, label = "Saved (${savedSessions.size})")
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        LiquidSegmentedTabs(
            items = historyTabs,
            selectedId = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                GlassToggle(
                    options = HistoryPeriod.entries,
                    selected = uiState.selectedPeriod,
                    onSelect = { viewModel.setPeriod(it) },
                    label = { period -> period.label },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                HistoryGraph(
                    samples = uiState.samples,
                    period = uiState.selectedPeriod,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Window Statistics",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (uiState.samples.isNotEmpty()) {
                        SmokedGlassButton(
                            onClick = { showClearRollingConfirm = true },
                            isPrimary = false,
                            isDestructive = true,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Text(
                                text = "Clear History",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                StatisticsGrid(
                    minDb = uiState.stats.minDb,
                    avgDb = uiState.stats.avgDb,
                    maxDb = uiState.stats.maxDb,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        } else {
            val filteredSessions = remember(savedSessions, debouncedSearchQuery) {
                if (debouncedSearchQuery.isBlank()) {
                    savedSessions
                } else {
                    val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                    savedSessions.filter { session ->
                        OpticInteractionPolicy.matchesSearchQuery(
                            debouncedSearchQuery,
                            session.name,
                            session.notes,
                            fmt.format(Date(session.timestampMs))
                        )
                    }
                }
            }

            if (savedSessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        GlassCard(
                            cornerRadius = 24.dp,
                            modifier = Modifier.size(76.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    modifier = Modifier.size(38.dp),
                                    tint = ElectricCyan.copy(alpha = 0.78f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "No Saved Sessions Yet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Run the meter and tap 'Save Session' on the Meter screen to store sound exposure records locally on device.",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search sessions, notes...",
                        resultCountText = if (debouncedSearchQuery.isNotBlank()) "${filteredSessions.size} match" else null,
                        modifier = Modifier.weight(1f)
                    )
                    SmokedGlassButton(
                        onClick = { showClearSessionsConfirm = true },
                        isPrimary = false,
                        isDestructive = true,
                        cornerRadius = AppGlassTokens.CapsuleRadius,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = AppGlassTokens.SearchFieldHeight)
                    ) {
                        Text(
                            text = "Clear All",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }

                GlassActionFeedback(
                    visible = holdHintMessage != null,
                    message = holdHintMessage.orEmpty(),
                    isSuccess = false,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (filteredSessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCard(modifier = Modifier.fillMaxWidth(), backdrop = null) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No matching saved sessions",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "No saved recordings matched \"$debouncedSearchQuery\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                SmokedGlassButton(
                                    onClick = { searchQuery = "" },
                                    isPrimary = false
                                ) {
                                    Text("Clear Search")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(filteredSessions, key = { it.id }) { session ->
                            SavedSessionCard(
                                session = session,
                                onClick = { selectedSession = session },
                                onDelete = { viewModel.deleteSession(session.id) },
                                onShortTapDeleteHint = {
                                    holdHintMessage = "Hold Delete button for 0.8s, or open session -> Delete"
                                }
                            )
                        }
                    }
                }
            }
        }

        if (com.ninemoonsmusic.dbmeter.data.ads.AdsManager.isAdsEnabled()) {
            HistoryBannerAdCard(modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(modifier = Modifier.height(bottomClearance))
    }

    selectedSession?.let { session ->
        SessionDetailDialog(
            session = session,
            onDismiss = { selectedSession = null },
            onAnalyze = {
                selectedSession = null
                onAnalyzeSession(session)
            },
            onExport = {
                selectedSession = null
                onExportSession(session)
            },
            onDelete = {
                viewModel.deleteSession(session.id)
                selectedSession = null
            }
        )
    }

    if (showClearRollingConfirm) {
        GlassConfirmDialog(
            title = "Delete Rolling History?",
            message = "Clear the in-memory rolling acoustic graph and window statistics? Saved sessions are kept.",
            confirmLabel = "Delete History",
            onConfirm = {
                viewModel.clearHistory()
                showClearRollingConfirm = false
            },
            onDismiss = { showClearRollingConfirm = false },
            isDestructive = true
        )
    }

    if (showClearSessionsConfirm) {
        GlassConfirmDialog(
            title = "Clear Saved Sessions?",
            message = "Permanently delete all ${savedSessions.size} locally saved sessions and sample records? This cannot be undone.",
            confirmLabel = "Delete All",
            onConfirm = {
                viewModel.clearAllSavedSessions()
                searchQuery = ""
                showClearSessionsConfirm = false
            },
            onDismiss = { showClearSessionsConfirm = false },
            isDestructive = true
        )
    }
}

@Composable
private fun SavedSessionCard(
    session: SavedSession,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onShortTapDeleteHint: () -> Unit
) {
    val dateString = remember(session.timestampMs) {
        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date(session.timestampMs))
    }

    // Dense history rows use a plain surface so scrolling does not allocate glass effects per item.
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "$dateString • ${session.durationSeconds}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = String.format(Locale.US, "Avg: %.1f dB", session.avgDb),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ElectricCyan
                    )
                    Text(
                        text = String.format(Locale.US, "Max: %.1f dB", session.maxDb),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LevelOrange
                    )
                }
            }

            HoldToDeleteButton(
                itemLabel = session.name,
                onConfirmHoldDelete = onDelete,
                onEarlyReleaseHint = onShortTapDeleteHint
            )
        }
    }
}
