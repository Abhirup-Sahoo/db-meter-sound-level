package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.ninemoonsmusic.dbmeter.ui.glass.GlassMaterial
import com.ninemoonsmusic.dbmeter.ui.glass.GlassSurface
import com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen

/**
 * Lightweight Liquid Glass sub-navigation bar linking Meter, Analytics, Live FFT, and Export
 * using shared [GlassTokens] with zero offscreen blur overhead.
 */
@Composable
fun WorkspaceToolbar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isAppDarkTheme()
    val isCompact = LocalConfiguration.current.screenWidthDp < 360
    val items = remember {
        listOf(
            Screen.Meter to "Meter",
            Screen.Analytics to "Analytics",
            Screen.FrequencyAnalyzer to "Live FFT",
            Screen.Export to "Export"
        )
    }

    val containerMaterial = remember(dark) { GlassMaterial.clear(dark) }
    val accent = if (dark) GlassTokens.DarkAccentPrimary else GlassTokens.LightAccentPrimary
    val selectedFill = if (dark) GlassTokens.DarkSelectionFill else GlassTokens.LightSelectionFill

    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        backdrop = null,
        material = containerMaterial,
        cornerRadius = GlassTokens.ButtonRadius,
        dark = dark,
        engravedInk = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (screen, shortLabel) ->
                val selected = currentRoute == screen.route
                val itemShape = RoundedCornerShape(12.dp)
                val activeBg = if (selected) selectedFill else Color.Transparent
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
                        tint = if (selected) Color.White else accent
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
}
