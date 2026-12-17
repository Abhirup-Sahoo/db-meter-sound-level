package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ninemoonsmusic.dbmeter.ui.glass.GlassBackdrop
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassNavigation
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen

@Composable
fun GlassNavigationBar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null
) {
    NativeLiquidGlassNavigation(
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        modifier = modifier
    )
}

@Composable
fun FloatingLiquidGlassNavBar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null
) {
    NativeLiquidGlassNavigation(
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        modifier = modifier
    )
}
