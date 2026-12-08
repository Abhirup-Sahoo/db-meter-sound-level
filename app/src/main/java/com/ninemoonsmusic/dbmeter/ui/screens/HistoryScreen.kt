package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.viewmodel.HistoryViewModel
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
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSession by remember { mutableStateOf<SavedSession?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        GlassSegmentedControl(
            items = listOf(0, 1),
            selectedItem = selectedTab,
            onItemSelected = { selectedTab = it },
            modifier = Modifier.fillMaxWidth()
        ) { tabIndex ->
            if (tabIndex == 0) "Rolling History" else "Saved Sessions (${savedSessions.size})"
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                GlassSegmentedControl(
                    items = HistoryPeriod.entries,
                    selectedItem = uiState.selectedPeriod,
                    onItemSelected = { viewModel.setPeriod(it) },
                    modifier = Modifier.fillMaxWidth()
                ) { period ->
                    period.label
                }

                Spacer(modifier = Modifier.height(14.dp))

                HistoryGraph(
                    samples = uiState.samples,
                    period = uiState.selectedPeriod,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Window Statistics",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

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
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(savedSessions, key = { it.id }) { session ->
                        SavedSessionCard(
                            session = session,
                            onClick = { selectedSession = session },
                            onDelete = { viewModel.deleteSession(session.id) }
                        )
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
            }
        )
    }
}

@Composable
private fun SavedSessionCard(
    session: SavedSession,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
    val dateString = dateFormat.format(Date(session.timestampMs))

    // Uses lightweight glass fallback (backdrop = null) inside LazyColumn for silky 60 FPS scrolling
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 20.dp,
        backdrop = null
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

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Session",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                )
            }
        }
    }
}
