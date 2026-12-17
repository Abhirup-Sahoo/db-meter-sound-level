package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassCard
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.MintGreen
import com.ninemoonsmusic.dbmeter.ui.theme.WarmAmber
import java.util.Locale

/**
 * Native Optical `CLEAR` Liquid Glass Telemetry Matrix (`MIN | AVG | MAX`) with Liquid Copy support.
 */
@Composable
fun StatisticsGrid(
    minDb: Float,
    avgDb: Float,
    maxDb: Float,
    modifier: Modifier = Modifier,
    onCopyMetric: ((label: String, value: Float) -> Unit)? = null
) {
    val isDark = isAppDarkTheme()
    val (copyController, localCopyMessage) = rememberLiquidCopyFeedback()
    val dividerColor = if (isDark) Color(0x28FFFFFF) else Color(0x240F172A)
    val minColor = MintGreen
    val avgColor = if (isDark) ElectricCyan else NativeLiquidGlassTokens.LightCyanAccent
    val maxColor = WarmAmber

    fun handleCopy(label: String, value: Float) {
        if (!value.isFinite() || value <= 0.0f) return
        if (onCopyMetric != null) {
            onCopyMetric(label, value)
        } else {
            copyController.copyDbValue(valueDb = value, hasValidMeasurement = true, label = label)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NativeLiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            preset = NativeLiquidGlassPreset.CLEAR,
            cornerRadius = NativeLiquidGlassTokens.CardCornerRadius,
            accentColor = avgColor,
            useLiveBackdrop = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NativeStatCell(
                    label = "MIN",
                    value = minDb,
                    accentColor = minColor,
                    dark = isDark,
                    onClick = { handleCopy("MIN", minDb) },
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(0.85.dp)
                        .fillMaxHeight()
                        .padding(vertical = 6.dp)
                        .background(dividerColor)
                )
                NativeStatCell(
                    label = "AVG",
                    value = avgDb,
                    accentColor = avgColor,
                    dark = isDark,
                    onClick = { handleCopy("AVG", avgDb) },
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(0.85.dp)
                        .fillMaxHeight()
                        .padding(vertical = 6.dp)
                        .background(dividerColor)
                )
                NativeStatCell(
                    label = "MAX",
                    value = maxDb,
                    accentColor = maxColor,
                    dark = isDark,
                    onClick = { handleCopy("MAX", maxDb) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (onCopyMetric == null && localCopyMessage != null) {
            GlassActionFeedback(
                visible = true,
                message = localCopyMessage,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun NativeStatCell(
    label: String,
    value: Float,
    accentColor: Color,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isValidCopyTarget = value.isFinite() && value > 0.0f
    val cellShape = RoundedCornerShape(14.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(cellShape)
            .then(if (isValidCopyTarget) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp, horizontal = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accentColor, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.15.sp
                ),
                color = accentColor
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = if (value <= 0.0f) "--" else String.format(Locale.US, "%.1f", value),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            ),
            color = NativeLiquidGlassTokens.primaryInk(dark),
            maxLines = 1
        )
        Text(
            text = "dB",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp
            ),
            color = NativeLiquidGlassTokens.secondaryInk(dark)
        )
    }
}
