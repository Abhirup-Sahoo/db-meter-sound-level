package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.LevelYellow

/**
 * Liquid Glass Statistics Grid.
 * Displays Min, Avg, and Max metrics in individual translucent frosted-glass cards.
 * Uses [GlassStatCard] to guarantee zero rectangular artifacts.
 */
@Composable
fun StatisticsGrid(
    minDb: Float,
    avgDb: Float,
    maxDb: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassStatCard(
            label = "MIN",
            value = minDb,
            accentColor = LevelGreen,
            modifier = Modifier.weight(1f)
        )
        GlassStatCard(
            label = "AVG",
            value = avgDb,
            accentColor = LevelYellow,
            modifier = Modifier.weight(1f)
        )
        GlassStatCard(
            label = "MAX",
            value = maxDb,
            accentColor = LevelOrange,
            modifier = Modifier.weight(1f)
        )
    }
}
