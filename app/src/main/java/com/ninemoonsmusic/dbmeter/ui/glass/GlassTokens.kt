package com.ninemoonsmusic.dbmeter.ui.glass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared design tokens and hardware tier policy for the unified Liquid Glass system
 * across iOS / ColorOS-inspired light and dark aesthetics.
 */
@Immutable
object GlassTokens {
    // Corner Radii
    val HeroRadius: Dp = 24.dp
    val CardRadius: Dp = 20.dp
    val ButtonRadius: Dp = 16.dp
    val CompactRadius: Dp = 14.dp
    val DialogRadius: Dp = 26.dp
    val BottomSheetRadius: Dp = 28.dp
    val TopBarHeight: Dp = 52.dp
    val NavBarHeight: Dp = 64.dp

    // Stroke & Elevation
    val HairlineWidth: Dp = 0.85.dp
    val ControlHeight: Dp = 48.dp

    // Restrained Accent Palette (avoids harsh neon saturation)
    val DarkAccentPrimary = Color(0xFF1CC8DC)
    val LightAccentPrimary = Color(0xFF007B8E)
    val DarkSelectionFill = Color(0xFF109EB3)
    val LightSelectionFill = Color(0xFF007B8E)

    // Surface Alphas (translucent Expressive Liquid Glass letting Layer-0 blooms shine through)
    fun surfaceTopAlpha(dark: Boolean, elevated: Boolean = false): Float = when {
        dark && elevated -> 0.58f
        dark -> 0.48f
        elevated -> 0.88f
        else -> 0.78f
    }

    fun surfaceBottomAlpha(dark: Boolean, elevated: Boolean = false): Float = when {
        dark && elevated -> 0.50f
        dark -> 0.40f
        elevated -> 0.80f
        else -> 0.68f
    }

    fun edgeHighlightAlpha(dark: Boolean): Float = if (dark) 0.36f else 0.84f

    fun borderBottomAlpha(dark: Boolean): Float = if (dark) 0.12f else 0.24f

    fun specularSheenAlpha(dark: Boolean): Float = if (dark) 0.18f else 0.52f

    fun dialogScrimColor(dark: Boolean): Color =
        if (dark) Color(0xAA04070D) else Color(0x660F172A)

    fun topBarBackground(dark: Boolean): Color =
        if (dark) Color(0x9E0D1829) else Color(0xCEF4F8FE)

    fun topBarHairline(dark: Boolean): Color =
        if (dark) Color(0x22FFFFFF) else Color(0x280F172A)

    // Floating Navigation Dock Tokens (rich translucent navy in dark, frosted cool glass in light)
    fun navDockTopColor(dark: Boolean): Color =
        if (dark) Color(0xD115263F) else Color(0xDEFAFCFF)

    fun navDockMidColor(dark: Boolean): Color =
        if (dark) Color(0xC9111E33) else Color(0xD2EEF4FD)

    fun navDockBottomColor(dark: Boolean): Color =
        if (dark) Color(0xD60E1A2D) else Color(0xDCE7EFFB)

    fun navDockSheenTopColor(dark: Boolean): Color =
        if (dark) Color(0x24FFFFFF) else Color(0x8CFFFFFF)

    fun navDockRimTopColor(dark: Boolean): Color =
        if (dark) Color(0x4DFFFFFF) else Color(0xEBFFFFFF)

    fun navDockRimMidColor(dark: Boolean): Color =
        if (dark) Color(0x293FE4F7) else Color(0x70FFFFFF)

    fun navDockRimBottomColor(dark: Boolean): Color =
        if (dark) Color(0x1CFFFFFF) else Color(0x380F172A)

    fun navDockPillTopColor(dark: Boolean): Color =
        if (dark) Color(0x4A16BED6) else Color(0x29007B8E)

    fun navDockPillBottomColor(dark: Boolean): Color =
        if (dark) Color(0x2E0D8A9F) else Color(0x170096AD)

    fun navDockPillBorderTop(dark: Boolean): Color =
        if (dark) Color(0x8C4EE7FA) else Color(0x70008B9F)

    fun navDockPillBorderBottom(dark: Boolean): Color =
        if (dark) Color(0x361CC8DC) else Color(0x2E007B8E)

    fun navItemSelectedInk(dark: Boolean): Color =
        if (dark) Color(0xFFF0FCFF) else Color(0xFF006474)

    fun navItemInactiveInk(dark: Boolean): Color =
        if (dark) Color(0xFFD2E0F0).copy(alpha = 0.78f) else Color(0xFF475569).copy(alpha = 0.88f)
}
