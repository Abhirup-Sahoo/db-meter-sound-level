// Adapted and modified from angelomarzocchi/compose-glass (https://github.com/angelomarzocchi/compose-glass),
// licensed under the Apache License, Version 2.0, for com.ninemoonsmusic.dbmeter (Nine Moons Music).
package com.ninemoonsmusic.dbmeter.ui.glass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Optical and material parameters for real GPU Liquid Glass rendering (compose-glass).
 *
 * Adapted from angelomarzocchi/compose-glass (Apache License 2.0).
 */
@Immutable
data class GlassMaterial(
    val bevel: Dp,
    val refraction: Dp,
    val falloff: Float,
    val dispersion: Float,
    val frost: Dp,
    val tint: Color,
    val tintAmount: Float,
    val edge: Float,
    val rim: Float,
    val specular: Float,
    val inkDepth: Float,
    val inkReflection: Float,
    val inkGlow: Dp,
    val lampReach: Dp,
    val hairline: Float = rim,
    val farHairline: Float = 0f,
    val hairlineWidth: Dp = 0.75.dp
) {
    companion object {
        /**
         * Quiet optics, lively light: lit acrylic rather than a lens.
         * Ideal for floating action buttons, buttons, and segmented controls.
         */
        fun clear(dark: Boolean): GlassMaterial = GlassMaterial(
            bevel = 11.dp,
            refraction = 9.dp,
            falloff = 2.8f,
            dispersion = 0.03f,
            frost = 5.dp,
            tint = if (dark) Color(0xFF141D2B) else Color(0xFFF6F9FE),
            tintAmount = if (dark) 0.56f else 0.48f,
            edge = if (dark) 0.45f else 0.40f,
            rim = if (dark) 0.46f else 0.54f,
            specular = 0.42f,
            inkDepth = 0.14f,
            inkReflection = 0.02f,
            inkGlow = 3.dp,
            lampReach = 42.dp,
            hairline = if (dark) 0.72f else 0.85f,
            farHairline = 0.25f,
            hairlineWidth = 0.8.dp
        )

        /**
         * Liquid Glass: wide soft refractive rim with luminous edge hairlines and crisp
         * see-through depth — designed for the floating bottom navigation capsule.
         */
        fun liquid(dark: Boolean): GlassMaterial = GlassMaterial(
            bevel = 16.dp,
            refraction = 13.dp,
            falloff = 2.3f,
            dispersion = 0.028f,
            frost = 5.dp,
            tint = if (dark) Color(0xFF14243A) else Color(0xFFF4F8FE),
            tintAmount = if (dark) 0.56f else 0.44f,
            edge = 0.14f,
            rim = if (dark) 0.34f else 0.38f,
            specular = 0.28f,
            inkDepth = 0.10f,
            inkReflection = 0.02f,
            inkGlow = 3.dp,
            lampReach = 46.dp,
            hairline = if (dark) 0.82f else 0.92f,
            farHairline = 0.42f,
            hairlineWidth = 0.85.dp
        )

        /**
         * Optical Lens: wide rim bending across the perimeter with noticeable dispersion
         * and rim mirroring — used for the circular gauge dome and slider droplet thumb.
         */
        fun lens(dark: Boolean): GlassMaterial = clear(dark).copy(
            bevel = 18.dp,
            refraction = 17.dp,
            falloff = 2.0f,
            dispersion = 0.065f,
            frost = 2.dp,
            tint = if (dark) Color(0xFF101824) else Color(0xFFF5FAFF),
            tintAmount = if (dark) 0.32f else 0.26f,
            edge = 0.05f,
            rim = if (dark) 0.62f else 0.82f,
            specular = 0.58f,
            inkDepth = 0.35f,
            inkReflection = 0.14f,
            lampReach = 38.dp,
            hairline = 0.90f,
            farHairline = 0.45f,
            hairlineWidth = 0.95.dp
        )

        /**
         * Frosted Glass: denser frost for readability-first containers (graphs, info cards, settings).
         */
        fun frosted(dark: Boolean): GlassMaterial = GlassMaterial(
            bevel = 14.dp,
            refraction = 9.dp,
            falloff = 2.6f,
            dispersion = 0.02f,
            frost = 7.dp,
            tint = if (dark) Color(0xFF131B28) else Color(0xFFF5F8FD),
            tintAmount = if (dark) 0.62f else 0.56f,
            edge = if (dark) 0.24f else 0.20f,
            rim = if (dark) 0.42f else 0.48f,
            specular = 0.28f,
            inkDepth = 0f,
            inkReflection = 0f,
            inkGlow = 2.dp,
            lampReach = 40.dp,
            hairline = if (dark) 0.68f else 0.80f,
            farHairline = 0.22f,
            hairlineWidth = 0.8.dp
        )

        /**
         * Restrained glass for statistics cards & secondary controls:
         * blends only 12-16% of [accent] into the glass base so numeric typography stays razor-sharp.
         */
        fun restrained(dark: Boolean, accent: Color? = null): GlassMaterial {
            val base = if (dark) Color(0xFF111824) else Color(0xFFF4F8FE)
            val blendedTint = if (accent != null) {
                lerp(base, accent, if (dark) 0.14f else 0.12f)
            } else {
                base
            }
            return GlassMaterial(
                bevel = 12.dp,
                refraction = 9.dp,
                falloff = 2.6f,
                dispersion = 0.022f,
                frost = 6.dp,
                tint = blendedTint,
                tintAmount = if (dark) 0.58f else 0.50f,
                edge = if (dark) 0.30f else 0.24f,
                rim = if (dark) 0.44f else 0.50f,
                specular = 0.34f,
                inkDepth = 0f,
                inkReflection = 0f,
                inkGlow = 2.dp,
                lampReach = 36.dp,
                hairline = if (dark) 0.72f else 0.84f,
                farHairline = 0.26f,
                hairlineWidth = 0.8.dp
            )
        }

        /**
         * Subtle tinted glass panel matching acoustic category / accent without losing translucency.
         */
        fun accent(color: Color, dark: Boolean): GlassMaterial {
            val base = if (dark) Color(0xFF121A26) else Color(0xFFF2F7FC)
            val tinted = lerp(base, color, if (dark) 0.18f else 0.16f)
            return frosted(dark).copy(
                tint = tinted,
                tintAmount = if (dark) 0.58f else 0.52f,
                hairline = 0.82f,
                farHairline = 0.30f
            )
        }
    }
}

/** Default directional keylight vector coming from top-left. */
val DefaultKeyLight: Offset = Offset(-0.35f, -1.0f)
