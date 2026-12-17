package com.ninemoonsmusic.dbmeter.ui.glass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive x Liquid Glass x Smoked Optical Glass (OPTIC) design tokens.
 *
 * Balances translucent layered depth, diagonal specular reflections, asymmetric light/shadow
 * edge bevels, and expressive spring physics without stacked blur overhead on API 24+.
 */
@Immutable
object OpticTokens {
    // Motion & Interaction Timing + Expressive Springs
    const val MotionFastMs: Int = 170
    const val MotionMediumMs: Int = 240
    const val HoldToDeleteDurationMs: Long = 750L
    const val CopyFeedbackDurationMs: Long = 1500L
    const val SaveFeedbackDurationMs: Long = 1600L
    const val SearchDebounceMs: Long = 180L

    const val ExpressiveDamping: Float = 0.76f
    const val ExpressiveStiffness: Float = 380f
    const val PressSpringDamping: Float = 0.64f
    const val PressSpringStiffness: Float = 520f
    const val EntranceStaggerStepMs: Long = 38L

    // Geometry & Elevation
    val SurfaceRadius: Dp = GlassTokens.CardRadius
    val ExpressiveHeroRadius: Dp = 26.dp
    val CapsuleRadius: Dp = 26.dp
    val PillRadius: Dp = 18.dp
    val ButtonRadius: Dp = GlassTokens.ButtonRadius
    val CompactRadius: Dp = GlassTokens.CompactRadius
    val SearchFieldHeight: Dp = 48.dp
    val TabBarHeight: Dp = 46.dp
    val HairlineWidth: Dp = 1.0.dp
    val FocusBorderWidth: Dp = 1.35.dp

    // Primary Accents & Semantic Status Colors
    val DarkTealPrimary: Color = GlassTokens.DarkAccentPrimary
    val DarkTealSecondary: Color = GlassTokens.DarkSelectionFill
    val LightTealPrimary: Color = GlassTokens.LightAccentPrimary
    val LightTealSecondary: Color = Color(0xFF0A6678)

    val DarkSuccess: Color = Color(0xFF2ED573)
    val LightSuccess: Color = Color(0xFF14804A)

    val DarkWarningRed: Color = Color(0xFFFF5A5F)
    val LightWarningRed: Color = Color(0xFFC62828)

    // Dark Liquid Glass Palette (crystalline clear-smoked depth allowing aurora glow through)
    val DarkLiquidTop: Color = Color(0x6B18263B)
    val DarkLiquidMid: Color = Color(0x52101B2B)
    val DarkLiquidBottom: Color = Color(0x8A0A111D)

    // Dark Smoked OPTIC Palette (deeper smoked translucent control glass)
    val DarkSmokedTop: Color = Color(0x8E141E2F)
    val DarkSmokedBottom: Color = Color(0xB3090E18)
    val DarkSmokedCapsuleTop: Color = Color(0x8F121B2B)
    val DarkSmokedCapsuleBottom: Color = Color(0xB0090E17)

    // Dark Specular Bevels & Inner Reflections
    val DarkBorderTop: Color = Color(0x70FFFFFF)
    val DarkBorderMid: Color = Color(0x28FFFFFF)
    val DarkBorderBottom: Color = Color(0x16FFFFFF)
    val DarkInnerSheenTop: Color = Color(0x2AFFFFFF)
    val DarkInnerShadow: Color = Color(0x4D02050A)
    val DarkRestrainedGlow: Color = Color(0x301CC8DC)
    val DarkActivePillFillTop: Color = Color(0x471CC8DC)
    val DarkActivePillFillBottom: Color = Color(0x28109EB3)
    val DarkActivePillBorder: Color = Color(0x881CC8DC)
    val DarkTextPrimary: Color = Color(0xFFF3F7FD)
    val DarkTextMuted: Color = Color(0xC2C3D0E2)

    // Light Liquid & Smoked Optical Surface Palette
    val LightLiquidTop: Color = Color(0xCCFFFFFF)
    val LightLiquidMid: Color = Color(0xADF2F7FD)
    val LightLiquidBottom: Color = Color(0xBEE3EDF9)
    val LightSmokedTop: Color = Color(0xDCFAFCFF)
    val LightSmokedBottom: Color = Color(0xCAE6EFF9)
    val LightSmokedCapsuleTop: Color = Color(0xD8F5F9FE)
    val LightSmokedCapsuleBottom: Color = Color(0xC6E3EDF8)

    // Light Specular Bevels & Inner Reflections
    val LightBorderTop: Color = Color(0xEDFFFFFF)
    val LightBorderMid: Color = Color(0x80FFFFFF)
    val LightBorderBottom: Color = Color(0x2E122C46)
    val LightInnerSheenTop: Color = Color(0x7AFFFFFF)
    val LightInnerShadow: Color = Color(0x1A0E2235)
    val LightRestrainedGlow: Color = Color(0x26007B8E)
    val LightActivePillFillTop: Color = Color(0x36007B8E)
    val LightActivePillFillBottom: Color = Color(0x200A6678)
    val LightActivePillBorder: Color = Color(0x78007B8E)
    val LightTextPrimary: Color = Color(0xFF0E1B2A)
    val LightTextMuted: Color = Color(0xB83D5068)

    // Elevation & Shadow Alpha Constants
    const val DarkShadowAlpha: Float = 0.28f
    const val LightShadowAlpha: Float = 0.11f
}
