/*
 * Copyright (c) 2026 lzq20121022-tech (Reference WebGL2 design, presets, and spectral dispersion weights:
 * https://github.com/lzq20121022-tech/the-best-liquid-glass, MIT License)
 * Adapted and rewritten for Native Android Jetpack Compose + AGSL by Nine Moons Music (com.ninemoonsmusic.dbmeter).
 *
 * Notice:
 * - Original upstream algorithms: Regular / Clear / Crystal optical presets, convex squircle & circular
 *   bezel profile parameters, superellipse continuous corner exponent, and Gaussian spectral dispersion weights.
 * - Native Android additions: Jetpack Compose Dp/Color tokens, Light/Dark adaptive veil polarity,
 *   and reduced-motion spring physics constants for Android API 24+.
 */
package com.ninemoonsmusic.dbmeter.ui.liquidglass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp

/**
 * Three distinct Apple-inspired optical glass presets adapted from `the-best-liquid-glass`:
 * - [REGULAR]: Navigation bars, toolbars, buttons, text-heavy dialogs, settings controls.
 * - [CLEAR]: Cards over imagery, news thumbnails, media panels, featured stories, chart cards.
 * - [CRYSTAL]: Showcase hero dB gauge bezel, slider lens thumb, and lifted tab droplet.
 */
enum class NativeLiquidGlassPreset {
    REGULAR,
    CLEAR,
    CRYSTAL
}

/**
 * Surface curvature height profile across the optical bevel rim:
 * - [SQUIRCLE]: `(1 - (1 - x)^4)^0.25` — flat, distortion-free center transitioning smoothly into a steep rim.
 * - [CONVEX_ARC]: `sqrt(1 - (1 - x)^2)` — rounded crystal dome for showcase orbs and magnifiers.
 * - [LIP]: Raised rim edge with a shallow optical center dish.
 */
enum class GlassSurfaceProfile(val id: Int) {
    SQUIRCLE(0),
    CONVEX_ARC(1),
    LIP(2)
}

/**
 * Central optical, spectral, rim-lighting, and spring-motion tokens for Native Liquid Glass.
 */
@Immutable
data class NativeGlassSpec(
    val preset: NativeLiquidGlassPreset,
    val ior: Float,
    val bezel: Dp,
    val thickness: Dp,
    val baseSlab: Dp,
    val refractionScale: Float,
    val profile: GlassSurfaceProfile,
    val zoom: Float,
    val noInvert: Boolean,
    val cornerExponent: Float,
    val dispersion: Float,
    val dispersionSamples: Int,
    val frost: Dp,
    val saturation: Float,
    val brightness: Float,
    val tint: Color,
    val tintAmount: Float,
    val veil: Float,
    val adaptIntensity: Float,
    val lightAngleDeg: Float,
    val rimIntensity: Float,
    val rimWidth: Dp,
    val rimFar: Float,
    val glareIntensity: Float,
    val glareReach: Dp,
    val glareConvergence: Float,
    val glareFar: Float,
    val fresnel: Float,
    val contactShadow: Float,
    val shadowOpacity: Float,
    val shadowRadius: Dp,
    val shadowOffsetY: Dp,
    val hairlineWidth: Dp,
    val springDamping: Float,
    val springStiffness: Float,
    val pressScale: Float,
    val jellyMultiplier: Float
)

/**
 * Luminance-adaptive typography & icon colors matching [NativeGlassSpec].
 */
@Immutable
object NativeLiquidGlassTokens {
    // Geometry & Layout Hierarchy
    val HeroCornerRadius: Dp = 28.dp
    val CardCornerRadius: Dp = 22.dp
    val ControlCornerRadius: Dp = 18.dp
    val PillCornerRadius: Dp = 999.dp
    val DialogCornerRadius: Dp = 28.dp
    val TopBarHeight: Dp = 56.dp
    val NavDockHeight: Dp = 66.dp
    val TabBarHeight: Dp = 48.dp

    // Spring & Jelly Motion Constants (derived from SwiftUI response/damping model in the-best-liquid-glass)
    const val MotionFastMs: Int = 150
    const val MotionMediumMs: Int = 220
    const val DropletSpringDamping: Float = 0.72f
    const val DropletSpringStiffness: Float = 420f
    const val PressSpringDamping: Float = 0.64f
    const val PressSpringStiffness: Float = 540f
    const val DialogSpringDamping: Float = 0.78f
    const val DialogSpringStiffness: Float = 380f
    const val DefaultPressScale: Float = 0.962f
    const val IconPressScale: Float = 0.925f
    const val MaxJellyStretch: Float = 0.14f

    // Adaptive Canvas Foundations (rich deep-navy & crisp daylight bases behind glass)
    val DarkBackdropBase = Color(0xFF060B15)
    val DarkBackdropSecondary = Color(0xFF0B1528)
    val LightBackdropBase = Color(0xFFEDF3FA)
    val LightBackdropSecondary = Color(0xFFDCE8F6)

    // Accents matching acoustic instrumentation palette
    val CyanAccent = Color(0xFF00D9EC)
    val TealAccent = Color(0xFF14B8AD)
    val VioletAccent = Color(0xFF7B68EE)
    val LightCyanAccent = Color(0xFF007A8C)

    fun primaryInk(dark: Boolean): Color =
        if (dark) Color(0xFFF3F8FF) else Color(0xFF0B1626)

    fun secondaryInk(dark: Boolean): Color =
        if (dark) Color(0xFFC2D2E8) else Color(0xFF42546B)

    fun activeTabInk(dark: Boolean): Color =
        if (dark) Color(0xFFF5FCFF) else Color(0xFF006474)

    fun dialogScrim(dark: Boolean): Color =
        if (dark) Color(0xAC030710) else Color(0x660F1D32)

    /**
     * Resolves complete physical & adaptive optical specification for [preset] and [dark] theme.
     */
    fun specFor(
        preset: NativeLiquidGlassPreset,
        dark: Boolean,
        accentColor: Color? = null
    ): NativeGlassSpec = when (preset) {
        NativeLiquidGlassPreset.REGULAR -> {
            val baseTint = if (dark) Color(0xFF101C30) else Color(0xFFF7FAFF)
            val resolvedTint = if (accentColor != null) lerp(baseTint, accentColor, if (dark) 0.14f else 0.10f) else baseTint
            NativeGlassSpec(
                preset = NativeLiquidGlassPreset.REGULAR,
                ior = 1.50f,
                bezel = 24.dp,
                thickness = 38.dp,
                baseSlab = 0.dp,
                refractionScale = 0.90f,
                profile = GlassSurfaceProfile.SQUIRCLE,
                zoom = 1.0f,
                noInvert = true,
                cornerExponent = 3.25f,
                dispersion = 0.04f,
                dispersionSamples = 3,
                frost = 9.dp,
                saturation = 1.42f,
                brightness = if (dark) 0.96f else 1.03f,
                tint = resolvedTint,
                tintAmount = if (dark) 0.56f else 0.48f,
                veil = if (dark) 0.28f else 0.32f,
                adaptIntensity = 0.85f,
                lightAngleDeg = -135f,
                rimIntensity = if (dark) 0.84f else 0.72f,
                rimWidth = 1.3.dp,
                rimFar = 0.55f,
                glareIntensity = if (dark) 0.52f else 0.45f,
                glareReach = 9.dp,
                glareConvergence = 2.6f,
                glareFar = 0.50f,
                fresnel = 0.46f,
                contactShadow = if (dark) 1.15f else 1.45f,
                shadowOpacity = if (dark) 0.34f else 0.14f,
                shadowRadius = 18.dp,
                shadowOffsetY = 6.dp,
                hairlineWidth = 0.9.dp,
                springDamping = DropletSpringDamping,
                springStiffness = DropletSpringStiffness,
                pressScale = DefaultPressScale,
                jellyMultiplier = 0.9f
            )
        }

        NativeLiquidGlassPreset.CLEAR -> {
            val baseTint = if (dark) Color(0xFF0E1B2F) else Color(0xFFF3F8FF)
            val resolvedTint = if (accentColor != null) lerp(baseTint, accentColor, if (dark) 0.12f else 0.09f) else baseTint
            NativeGlassSpec(
                preset = NativeLiquidGlassPreset.CLEAR,
                ior = 1.50f,
                bezel = 26.dp,
                thickness = 42.dp,
                baseSlab = 0.dp,
                refractionScale = 1.10f,
                profile = GlassSurfaceProfile.SQUIRCLE,
                zoom = 1.0f,
                noInvert = true,
                cornerExponent = 3.25f,
                dispersion = 0.10f,
                dispersionSamples = 5,
                frost = 3.dp,
                saturation = 1.18f,
                brightness = if (dark) 1.02f else 1.06f,
                tint = resolvedTint,
                tintAmount = if (dark) 0.34f else 0.24f,
                veil = if (dark) 0.14f else 0.08f,
                adaptIntensity = 0.35f,
                lightAngleDeg = -135f,
                rimIntensity = if (dark) 0.88f else 0.80f,
                rimWidth = 1.35.dp,
                rimFar = 0.62f,
                glareIntensity = if (dark) 0.64f else 0.56f,
                glareReach = 10.dp,
                glareConvergence = 2.5f,
                glareFar = 0.58f,
                fresnel = 0.56f,
                contactShadow = 1.05f,
                shadowOpacity = if (dark) 0.30f else 0.12f,
                shadowRadius = 20.dp,
                shadowOffsetY = 6.dp,
                hairlineWidth = 0.9.dp,
                springDamping = DropletSpringDamping,
                springStiffness = DropletSpringStiffness,
                pressScale = DefaultPressScale,
                jellyMultiplier = 1.0f
            )
        }

        NativeLiquidGlassPreset.CRYSTAL -> {
            val baseTint = if (dark) Color(0xFF0D2036) else Color(0xFFF8FCFF)
            val resolvedTint = if (accentColor != null) lerp(baseTint, accentColor, if (dark) 0.10f else 0.08f) else baseTint
            NativeGlassSpec(
                preset = NativeLiquidGlassPreset.CRYSTAL,
                ior = 1.54f,
                bezel = 46.dp,
                thickness = 64.dp,
                baseSlab = 2.dp,
                refractionScale = 1.32f,
                profile = GlassSurfaceProfile.CONVEX_ARC,
                zoom = 1.16f,
                noInvert = false,
                cornerExponent = 3.25f,
                dispersion = 0.16f,
                dispersionSamples = 5,
                frost = 0.dp,
                saturation = 1.12f,
                brightness = 1.04f,
                tint = resolvedTint,
                tintAmount = if (dark) 0.20f else 0.12f,
                veil = 0.02f,
                adaptIntensity = 0.20f,
                lightAngleDeg = -108f,
                rimIntensity = 0.94f,
                rimWidth = 1.5.dp,
                rimFar = 0.85f,
                glareIntensity = 0.88f,
                glareReach = 16.dp,
                glareConvergence = 2.4f,
                glareFar = 1.15f,
                fresnel = 0.64f,
                contactShadow = 1.25f,
                shadowOpacity = if (dark) 0.38f else 0.18f,
                shadowRadius = 24.dp,
                shadowOffsetY = 8.dp,
                hairlineWidth = 1.05.dp,
                springDamping = DropletSpringDamping,
                springStiffness = DropletSpringStiffness,
                pressScale = 0.95f,
                jellyMultiplier = 1.2f
            )
        }
    }

    /**
     * Optical Floating Navigation Dock specification calibrated directly from `the-best-liquid-glass`
     * `Navbar over an article / video` recipes (`frost 1.5–3`, low veil, high curved-rim refraction,
     * OKLab specular catchlights, Fresnel perimeter reflection, and subtle spectral rim dispersion)
     * so scrolling cards, text, and charts visibly bend around the capsule rim while the center stays clear.
     */
    fun navDockSpec(
        dark: Boolean,
        accentColor: Color? = null
    ): NativeGlassSpec {
        val baseTint = if (dark) Color(0xFF0A1628) else Color(0xFFF9FCFF)
        val resolvedTint = if (accentColor != null) lerp(baseTint, accentColor, if (dark) 0.14f else 0.08f) else baseTint
        return NativeGlassSpec(
            preset = NativeLiquidGlassPreset.REGULAR,
            ior = 1.50f,
            bezel = 26.dp,
            thickness = 46.dp,
            baseSlab = 1.5.dp,
            refractionScale = 1.28f,
            profile = GlassSurfaceProfile.SQUIRCLE,
            zoom = 1.03f,
            noInvert = true,
            cornerExponent = 3.25f,
            dispersion = 0.11f,
            dispersionSamples = 5,
            frost = 1.8.dp,
            saturation = 1.32f,
            brightness = if (dark) 1.06f else 1.04f,
            tint = resolvedTint,
            tintAmount = if (dark) 0.16f else 0.08f,
            veil = if (dark) 0.11f else 0.08f,
            adaptIntensity = 0.65f,
            lightAngleDeg = -135f,
            rimIntensity = if (dark) 0.94f else 0.88f,
            rimWidth = 1.45.dp,
            rimFar = 0.58f,
            glareIntensity = if (dark) 0.80f else 0.68f,
            glareReach = 12.dp,
            glareConvergence = 2.4f,
            glareFar = 0.64f,
            fresnel = 0.64f,
            contactShadow = if (dark) 1.25f else 1.50f,
            shadowOpacity = if (dark) 0.36f else 0.16f,
            shadowRadius = 22.dp,
            shadowOffsetY = 8.dp,
            hairlineWidth = 0.9.dp,
            springDamping = DropletSpringDamping,
            springStiffness = DropletSpringStiffness,
            pressScale = DefaultPressScale,
            jellyMultiplier = 0.85f
        )
    }

    /**
     * Pass-1 lifted liquid tab droplet (`CRYSTAL` lens dome magnifying dock icons & background
     * during press & horizontal slide, ported from `TabBar` in `the-best-liquid-glass`).
     */
    fun navDropletSpec(
        dark: Boolean,
        accentColor: Color? = null
    ): NativeGlassSpec {
        val baseTint = if (dark) Color(0xFF0E253D) else Color(0xFFF7FCFF)
        val resolvedTint = if (accentColor != null) lerp(baseTint, accentColor, if (dark) 0.20f else 0.12f) else baseTint
        return NativeGlassSpec(
            preset = NativeLiquidGlassPreset.CRYSTAL,
            ior = 1.48f,
            bezel = 15.dp,
            thickness = 28.dp,
            baseSlab = 1.5.dp,
            refractionScale = 0.84f,
            profile = GlassSurfaceProfile.CONVEX_ARC,
            zoom = 1.15f,
            noInvert = false,
            cornerExponent = 3.1f,
            dispersion = 0.12f,
            dispersionSamples = 5,
            frost = 0.dp,
            saturation = 1.24f,
            brightness = 1.06f,
            tint = resolvedTint,
            tintAmount = if (dark) 0.12f else 0.08f,
            veil = if (dark) 0.05f else 0.04f,
            adaptIntensity = 0.35f,
            lightAngleDeg = -132f,
            rimIntensity = 0.96f,
            rimWidth = 1.35.dp,
            rimFar = 0.82f,
            glareIntensity = 0.86f,
            glareReach = 12.dp,
            glareConvergence = 2.3f,
            glareFar = 0.88f,
            fresnel = 0.66f,
            contactShadow = 1.10f,
            shadowOpacity = if (dark) 0.32f else 0.16f,
            shadowRadius = 16.dp,
            shadowOffsetY = 5.dp,
            hairlineWidth = 1.dp,
            springDamping = DropletSpringDamping,
            springStiffness = DropletSpringStiffness,
            pressScale = 0.97f,
            jellyMultiplier = 1.15f
        )
    }

    /**
     * Gaussian spectral dispersion weights across visible wavelengths `t in [0, 1]` (red -> green -> violet),
     * adapted from `spectral(P)` in `the-best-liquid-glass` (MIT License).
     * Returns 5 normalized `(r, g, b, t)` tuples flattened into a 20-float array.
     */
    fun buildFiveTapSpectralWeights(dispersion: Float): FloatArray {
        val out = FloatArray(20)
        if (dispersion <= 0.0005f) {
            // Single center wavelength fallback duplicated cleanly
            out[0] = 1f; out[1] = 1f; out[2] = 1f; out[3] = 0.5f
            return out
        }
        fun gauss(x: Float, mean: Float, sigma: Float): Float {
            val z = (x - mean) / sigma
            return exp(-0.5f * z * z)
        }
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        val raw = Array(5) { FloatArray(4) }
        for (i in 0 until 5) {
            val t = i / 4f
            val r = gauss(t, 0.10f, 0.20f) + 0.16f * gauss(t, 1.0f, 0.12f)
            val g = gauss(t, 0.50f, 0.18f)
            val b = gauss(t, 0.88f, 0.18f)
            raw[i][0] = r; raw[i][1] = g; raw[i][2] = b; raw[i][3] = t
            sumR += r; sumG += g; sumB += b
        }
        val invR = 1f / sumR.coerceAtLeast(1e-5f)
        val invG = 1f / sumG.coerceAtLeast(1e-5f)
        val invB = 1f / sumB.coerceAtLeast(1e-5f)
        for (i in 0 until 5) {
            val base = i * 4
            out[base] = raw[i][0] * invR
            out[base + 1] = raw[i][1] * invG
            out[base + 2] = raw[i][2] * invB
            out[base + 3] = raw[i][3]
        }
        return out
    }
}
