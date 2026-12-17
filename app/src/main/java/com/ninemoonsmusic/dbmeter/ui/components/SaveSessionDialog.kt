package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SaveSessionDialog(
    durationSeconds: Long,
    minDb: Float,
    avgDb: Float,
    maxDb: Float,
    onSave: (name: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultName = remember {
        val dateFormat = SimpleDateFormat("MMM dd, yyyy - HH:mm", Locale.getDefault())
        "Session " + dateFormat.format(Date())
    }

    var name by remember { mutableStateOf(defaultName) }
    var notes by remember { mutableStateOf("") }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Text(
            text = "Save Measurement Session",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Duration: %02d:%02d • Min: %.1f • Avg: %.1f • Max: %.1f dB".format(
                Locale.US,
                durationSeconds / 60,
                durationSeconds % 60,
                minDb,
                avgDb,
                maxDb
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Session Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (Optional)") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassButton(
                onClick = onDismiss,
                isPrimary = false,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Cancel", fontWeight = FontWeight.SemiBold)
            }
            LiquidGlassButton(
                onClick = { onSave(name.ifBlank { defaultName }, notes) },
                isPrimary = true,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White)
            }
        }
    }
}
