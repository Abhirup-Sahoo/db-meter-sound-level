package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
    onExport: (() -> Unit)? = null
) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", Locale.getDefault())
    val dateString = dateFormat.format(Date(session.timestampMs))

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = session.name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = dateString,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Duration: %02d:%02d".format(Locale.US, session.durationSeconds / 60, session.durationSeconds % 60),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )

                CompositionLocalProvider(LocalAmbientGlassBackdrop provides null) {
                    StatisticsGrid(
                        minDb = session.minDb,
                        avgDb = session.avgDb,
                        maxDb = session.maxDb
                    )
                }

                if (session.laeqDb != null || session.l10Db != null || session.l50Db != null || session.l90Db != null) {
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
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        thickness = 1.dp
                    )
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
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onAnalyze != null) {
                    TextButton(
                        onClick = onAnalyze,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Analyze", fontWeight = FontWeight.Bold)
                    }
                }
                if (onExport != null) {
                    TextButton(
                        onClick = onExport,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Export", fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}
