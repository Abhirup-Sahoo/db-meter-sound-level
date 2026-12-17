package com.ninemoonsmusic.dbmeter.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.ui.components.GlassButton
import com.ninemoonsmusic.dbmeter.ui.components.GlassCard
import com.ninemoonsmusic.dbmeter.ui.components.GlassProgressIndicator
import com.ninemoonsmusic.dbmeter.ui.components.GlassProgressStyle
import com.ninemoonsmusic.dbmeter.ui.components.WorkspaceToolbar
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.*
import com.ninemoonsmusic.dbmeter.ui.viewmodel.ExportTargetKind
import com.ninemoonsmusic.dbmeter.ui.viewmodel.ExportViewModel
import java.util.Locale

@Composable
fun ExportScreen(
    viewModel: ExportViewModel,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 120.dp
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedSessions by viewModel.savedSessions.collectAsStateWithLifecycle()
    val liveSummary by viewModel.liveSummary.collectAsStateWithLifecycle()

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> viewModel.handleSafDestination(uri) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> viewModel.handleSafDestination(uri) }

    val selectedSaved = savedSessions.firstOrNull { it.id == uiState.selectedSessionId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        WorkspaceToolbar(
            currentRoute = Screen.Export.route,
            onNavigate = onNavigate
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Session Selector
        Text(
            text = "1. Select Session to Export",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.selectedSessionId == null,
                onClick = { viewModel.selectSessionForExport(null) },
                label = { Text("Current Session", maxLines = 1) }
            )
            savedSessions.forEach { session ->
                FilterChip(
                    selected = uiState.selectedSessionId == session.id,
                    onClick = { viewModel.selectSessionForExport(session.id) },
                    label = { Text(session.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Preview Metadata Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            accentColor = ElectricCyan,
            backdrop = null
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = selectedSaved?.name ?: "Current Measurement Session",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                val laeq = selectedSaved?.laeqDb ?: liveSummary.laeqDb
                val min = selectedSaved?.minDb ?: liveSummary.lminDb
                val avg = selectedSaved?.avgDb ?: liveSummary.averageDb
                val max = selectedSaved?.maxDb ?: liveSummary.lmaxDb
                val count = selectedSaved?.sampleCount ?: liveSummary.validSampleCount
                Text(
                    text = String.format(
                        Locale.US,
                        "Est. LAeq: %s  •  Min: %.1f  •  Avg: %.1f  •  Max: %.1f dB  •  Samples: %d",
                        laeq?.let { String.format(Locale.US, "%.1f", it) } ?: "--.-",
                        min,
                        avg,
                        max,
                        count
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Status Feedback Banner
        uiState.statusMessage?.let { msg ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                cornerRadius = 16.dp,
                accentColor = if (uiState.isError) LevelRed else LevelGreen,
                backdrop = null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearStatus() }) {
                        Text("OK")
                    }
                }
            }
        }

        if (uiState.isExporting) {
            GlassProgressIndicator(
                progress = 0f,
                indeterminate = true,
                style = GlassProgressStyle.LinearPill,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )
        }

        Text(
            text = "2. Choose Export Format (Storage Access Framework)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))

        // PDF Export Action
        GlassButton(
            onClick = {
                val suggested = viewModel.prepareExport(ExportTargetKind.PDF_SESSION)
                pdfLauncher.launch(suggested)
            },
            enabled = !uiState.isExporting,
            isPrimary = true,
            accentColor = ElectricCyan,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            cornerRadius = 18.dp
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "SAVE PDF REPORT (A4)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = Color.White)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Detailed CSV Export Action
        GlassButton(
            onClick = {
                val suggested = viewModel.prepareExport(ExportTargetKind.CSV_SESSION)
                csvLauncher.launch(suggested)
            },
            enabled = !uiState.isExporting,
            isPrimary = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            cornerRadius = 18.dp
        ) {
            Icon(Icons.Default.TableRows, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "EXPORT DETAILED CSV (TIME-SERIES)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Summary CSV Across All Saved Sessions
        GlassButton(
            onClick = {
                val suggested = viewModel.prepareExport(ExportTargetKind.CSV_SUMMARY)
                csvLauncher.launch(suggested)
            },
            enabled = !uiState.isExporting && savedSessions.isNotEmpty(),
            isPrimary = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            cornerRadius = 18.dp
        ) {
            Icon(Icons.Default.TableChart, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "EXPORT ALL SAVED SESSIONS SUMMARY CSV (${savedSessions.size})",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (savedSessions.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            backdrop = null
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Local-Only Document Export",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElectricCyan
                )
                Text(
                    text = "Exports use Android's system document picker so zero storage permissions are requested. Only computed decibel summaries and timestamps are exported — raw microphone PCM audio is never saved or exported.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(bottomClearance))
    }
}
