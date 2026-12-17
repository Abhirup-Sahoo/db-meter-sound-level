package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassCard
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens

/**
 * Native Optical `CLEAR` Liquid Glass Card displaying the active sound classification,
 * calibrated decibel band, real-world references, and safety guidance.
 */
@Composable
fun NoiseLevelCard(
    category: NoiseCategory,
    modifier: Modifier = Modifier
) {
    val dark = isAppDarkTheme()
    NativeLiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        preset = NativeLiquidGlassPreset.CLEAR,
        cornerRadius = NativeLiquidGlassTokens.CardCornerRadius,
        accentColor = category.color,
        useLiveBackdrop = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(category.color, CircleShape)
                    )
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = category.color
                    )
                }
                Text(
                    text = "${category.minDb.toInt()}–${category.maxDb.toInt()} dB",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = NativeLiquidGlassTokens.secondaryInk(dark)
                    )
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(
                thickness = 0.75.dp,
                color = if (dark) androidx.compose.ui.graphics.Color(0x22FFFFFF) else androidx.compose.ui.graphics.Color(0x1E0F172A)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = category.description,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                color = NativeLiquidGlassTokens.primaryInk(dark)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = category.safetyAdvice,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                ),
                color = NativeLiquidGlassTokens.secondaryInk(dark)
            )
        }
    }
}
