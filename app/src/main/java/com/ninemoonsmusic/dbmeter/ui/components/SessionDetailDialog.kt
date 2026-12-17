package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.ui.glass.LocalAmbientGlassBackdrop
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SessionDetailDialog(
    session: SavedSession,
    onDismiss: () -> Unit,
    onAnalyze: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val dateString = remember(session.timestampMs) {
        val dateFormat = SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", Locale.getDefault())
        dateFormat.format(Date(session.timestampMs))
    }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Text(
            text = session.name,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = dateString,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Duration: %02d:%02d".format(Locale.US, session.durationSeconds / 60, session.durationSeconds % 60),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(12.dp))
        StatisticsGrid(
            minDb = session.minDb,
            avgDb = session.avgDb,
            maxDb = session.maxDb
        )

        if (session.laeqDb != null || session.l10Db != null || session.l50Db != null || session.l90Db != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = buildString {
                    session.laeqDb?.let { append(String.format(Locale.US, "LAeq %.1f  ", it)) }
                    session.l10Db?.let { append(String.format(Locale.US, "L10 %.1f  ", it)) }
                    session.l50Db?.let { append(String.format(Locale.US, "L50 %.1f  ", it)) }
                    session.l90Db?.let { append(String.format(Locale.US, "L90 %.1f", it)) }
                    session.weightingModeCode?.let { append(" • $it-Wt") }
                }.trim(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (session.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                thickness = 1.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Notes",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = session.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            if (onDelete != null) {
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (onAnalyze != null) {
                TextButton(onClick = onAnalyze) {
                    Text("Analyze", fontWeight = FontWeight.Bold)
                }
            }
            if (onExport != null) {
                TextButton(onClick = onExport) {
                    Text("Export", fontWeight = FontWeight.Bold)
                }
            }
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        GlassConfirmDialog(
            title = "Delete Saved Session?",
            message = "Permanently remove \"${session.name}\" and its stored acoustic samples?",
            confirmLabel = "Delete",
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false },
            isDestructive = true
        )
    }
}
