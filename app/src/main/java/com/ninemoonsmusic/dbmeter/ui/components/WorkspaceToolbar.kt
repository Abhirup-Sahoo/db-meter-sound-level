package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen

/**
 * Smoked Optical Glass II — OPTIC workspace tab bar (**A. Liquid Tabs**).
 * Single smoked-glass capsule housing Meter, Analytics, Live FFT, and Export with a smooth
 * sliding optical indicator, crisp active cyan/teal tint, and zero layout shifts.
 */
@Composable
fun WorkspaceToolbar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    val tabs: List<OpticTabItem<Screen>> = remember {
        listOf(
            OpticTabItem(id = Screen.Meter, label = "Meter"),
            OpticTabItem(id = Screen.Analytics, label = "Analytics"),
            OpticTabItem(id = Screen.FrequencyAnalyzer, label = "Live FFT"),
            OpticTabItem(id = Screen.Export, label = "Export")
        )
    }
    val selectedTab = remember(currentRoute) {
        tabs.firstOrNull { it.id.route == currentRoute }?.id ?: Screen.Meter
    }

    LiquidSegmentedTabs(
        items = tabs,
        selectedId = selectedTab,
        onSelect = { screen ->
            if (screen.route != currentRoute) {
                onNavigate(screen)
            }
        },
        modifier = modifier,
        accentColor = if (isDark) AppGlassTokens.DarkTealPrimary else AppGlassTokens.LightTealPrimary
    )
}
