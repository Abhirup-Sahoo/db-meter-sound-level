package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue

/**
 * Lightweight floating Liquid Glass sub-navigation bar linking Meter, Analytics, Live FFT, and Export
 * without incurring expensive per-frame backdrop blurs.
 */
@Composable
fun WorkspaceToolbar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isAppDarkTheme()
    val isCompact = LocalConfiguration.current.screenWidthDp < 360
    val items = listOf(
        Screen.Meter to "Meter",
        Screen.Analytics to "Analytics",
        Screen.FrequencyAnalyzer to "Live FFT",
        Screen.Export to "Export"
    )

    val containerBg = if (dark) Color(0xCC121B29) else Color(0xDCF2F7FD)
    val borderColor = if (dark) Color(0x33FFFFFF) else Color(0x280F172A)
    val pillShape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(pillShape)
            .background(containerBg, pillShape)
            .border(1.dp, borderColor, pillShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (screen, shortLabel) ->
            val selected = currentRoute == screen.route
            val itemShape = RoundedCornerShape(14.dp)
            val activeBg = if (selected) {
                if (dark) OceanBlue.copy(alpha = 0.85f) else Color(0xFF00889E)
            } else {
                Color.Transparent
            }
            val textColor = when {
                selected -> Color.White
                dark -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> Color(0xFF334155)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
                    .clip(itemShape)
                    .background(activeBg, itemShape)
                    .clickable(role = Role.Tab) {
                        if (!selected) onNavigate(screen)
                    }
                    .padding(horizontal = if (isCompact) 4.dp else 6.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = screen.icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (isCompact) 14.dp else 15.dp),
                    tint = if (selected) Color.White else ElectricCyan
                )
                Spacer(modifier = Modifier.width(if (isCompact) 3.dp else 4.dp))
                Text(
                    text = shortLabel,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = if (isCompact) 10.sp else 11.sp
                    ),
                    color = textColor
                )
            }
        }
    }
}
