package com.ninemoonsmusic.dbmeter

import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.glass.DefaultKeyLight
import com.ninemoonsmusic.dbmeter.ui.glass.GlassMaterial
import com.ninemoonsmusic.dbmeter.ui.glass.TiltFilter
import com.ninemoonsmusic.dbmeter.ui.glass.activeGlassTierNameForApi
import com.ninemoonsmusic.dbmeter.ui.glass.keyLightFor
import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests verifying compose-glass optical material presets,
 * tilt keylight filtering, and progressive Android API fallback tiering.
 */
class GlassRenderingTest {

    @Test
    fun lensBendsMoreAcrossWiderRimThanClearGlass() {
        for (dark in listOf(false, true)) {
            val clear = GlassMaterial.clear(dark)
            val lens = GlassMaterial.lens(dark)
            assertTrue(lens.refraction > clear.refraction)
            assertTrue(lens.bevel > clear.bevel)
            assertTrue(lens.falloff < clear.falloff)
            assertTrue(lens.dispersion > clear.dispersion)
        }
    }

    @Test
    fun frostedGlassIsClearWithMoreFrostAndDensity() {
        for (dark in listOf(false, true)) {
            val clear = GlassMaterial.clear(dark)
            val frosted = GlassMaterial.frosted(dark)
            assertTrue(frosted.frost > clear.frost)
            assertTrue(frosted.tintAmount > clear.tintAmount)
        }
    }

    @Test
    fun liquidGlassHasSoftWideRimAndFineHairlines() {
        for (dark in listOf(false, true)) {
            val clear = GlassMaterial.clear(dark)
            val liquid = GlassMaterial.liquid(dark)
            assertTrue(liquid.bevel > clear.bevel)
            assertTrue(liquid.refraction > clear.refraction)
            assertTrue(liquid.hairline > liquid.rim)
            assertTrue(liquid.farHairline > 0f)
        }
    }

    @Test
    fun restrainedDarkAndLightMaterialsHaveValidPositiveOpticalDimensions() {
        val list = listOf(
            GlassMaterial.clear(false), GlassMaterial.clear(true),
            GlassMaterial.lens(false), GlassMaterial.lens(true),
            GlassMaterial.frosted(false), GlassMaterial.frosted(true),
            GlassMaterial.liquid(false), GlassMaterial.liquid(true),
            GlassMaterial.restrained(false), GlassMaterial.restrained(true)
        )
        list.forEach { m ->
            assertTrue(m.bevel > 0.dp)
            assertTrue(m.lampReach > 0.dp)
            assertTrue(m.inkGlow >= 0.dp)
            assertTrue(m.frost >= 0.dp)
            assertTrue(m.hairlineWidth > 0.dp)
            assertTrue(m.tintAmount in 0f..1f)
        }
    }

    @Test
    fun tiltFilterTracksRelativeTiltAndClampsToLimit() {
        val filter = TiltFilter()
        filter.update(pitchDegrees = 10f, rollDegrees = -5f)
        assertEquals(0f, filter.rotationX, 0.001f)
        assertEquals(0f, filter.rotationY, 0.001f)

        filter.update(pitchDegrees = 25f, rollDegrees = 5f)
        assertTrue(filter.rotationX > 10f)
        assertTrue(filter.rotationY > 5f)

        filter.update(pitchDegrees = 100f, rollDegrees = -100f)
        assertTrue(filter.rotationX <= TiltFilter.LimitDegrees)
        assertTrue(filter.rotationY >= -TiltFilter.LimitDegrees)

        val defaultLight = keyLightFor(0f, 0f)
        assertEquals(DefaultKeyLight.x, defaultLight.x, 0.001f)
        assertEquals(DefaultKeyLight.y, defaultLight.y, 0.001f)
    }

    @Test
    fun progressiveRenderingSelectsCorrectTierByApiLevel() {
        assertTrue(activeGlassTierNameForApi(24).contains("Multi-Pass Translucent Fallback"))
        assertTrue(activeGlassTierNameForApi(30).contains("Multi-Pass Translucent Fallback"))
        assertTrue(activeGlassTierNameForApi(31).contains("RenderEffect Frosted Fallback"))
        assertTrue(activeGlassTierNameForApi(32).contains("RenderEffect Frosted Fallback"))
        assertTrue(activeGlassTierNameForApi(33).contains("GPU AGSL Optical Glass"))
        assertTrue(activeGlassTierNameForApi(37).contains("GPU AGSL Optical Glass"))
        // If AGSL reports a compiler error on an unsupported API 33+ device, gracefully degrades to RenderEffect Frosted Fallback
        assertTrue(activeGlassTierNameForApi(34, "Unsupported shader").contains("RenderEffect Frosted Fallback"))
    }

    @Test
    fun glassTokensHaveValidPositiveMetricsAndRestrainedAlphas() {
        assertTrue(com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.TopBarHeight > 0.dp)
        assertTrue(com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.NavBarHeight > 0.dp)
        assertTrue(com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.DialogRadius > 0.dp)
        assertTrue(com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.BottomSheetRadius > 0.dp)
        for (dark in listOf(false, true)) {
            assertTrue(com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.surfaceTopAlpha(dark) in 0f..1f)
            assertTrue(com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.surfaceBottomAlpha(dark) in 0f..1f)
            assertTrue(com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.edgeHighlightAlpha(dark) in 0f..1f)
        }
    }

    @Test
    fun navDockTokensAreTranslucentAndDistinguishableFromOpaqueBlack() {
        for (dark in listOf(false, true)) {
            val top = com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.navDockTopColor(dark)
            val bottom = com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens.navDockBottomColor(dark)
            assertTrue("Top dock color must stay translucent (alpha < 0.92f)", top.alpha in 0.70f..0.92f)
            assertTrue("Bottom dock color must stay translucent (alpha < 0.92f)", bottom.alpha in 0.70f..0.92f)
            if (dark) {
                // Ensure dark dock preserves visible navy blue channel rather than pure black
                assertTrue("Dark dock must have rich blue channel > red", top.blue > top.red)
                assertTrue("Dark dock blue tint must be distinct", top.blue >= 0.20f)
            }
        }
    }
}
