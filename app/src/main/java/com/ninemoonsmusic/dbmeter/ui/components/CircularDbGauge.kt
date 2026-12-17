package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassGauge

/**
 * Showcase Native Optical Liquid Glass Decibel Gauge (`CRYSTAL` preset).
 */
@Composable
fun CircularDbGauge(
    currentDb: Float,
    category: NoiseCategory,
    modifier: Modifier = Modifier,
    minDbScale: Float = 0.0f,
    maxDbScale: Float = 120.0f,
    showIdlePlaceholder: Boolean = false
) {
    NativeLiquidGlassGauge(
        currentDb = currentDb,
        category = category,
        modifier = modifier,
        minDbScale = minDbScale,
        maxDbScale = maxDbScale,
        showIdlePlaceholder = showIdlePlaceholder
    )
}
