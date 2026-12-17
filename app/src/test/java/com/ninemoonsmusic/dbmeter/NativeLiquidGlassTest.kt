package com.ninemoonsmusic.dbmeter

import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.liquidglass.GlassSurfaceProfile
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens
import com.ninemoonsmusic.dbmeter.ui.liquidglass.nativeGlassTierNameForApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit verification suite for the v1.4.9 Native Optical Liquid Glass design system
 * (`Regular`, `Clear`, and `Crystal` presets, spectral weights, and API 24–37 progressive tiers).
 */
class NativeLiquidGlassTest {

    @Test
    fun `presets satisfy Regular Clear and Crystal optical design hierarchy`() {
        for (dark in listOf(false, true)) {
            val regular = NativeLiquidGlassTokens.specFor(NativeLiquidGlassPreset.REGULAR, dark)
            val clear = NativeLiquidGlassTokens.specFor(NativeLiquidGlassPreset.CLEAR, dark)
            val crystal = NativeLiquidGlassTokens.specFor(NativeLiquidGlassPreset.CRYSTAL, dark)

            // Regular: controlled frost + readable veil + non-inverting squircle
            assertTrue(regular.frost >= 6.dp)
            assertTrue(regular.veil > clear.veil)
            assertTrue(regular.noInvert)
            assertEquals(GlassSurfaceProfile.SQUIRCLE, regular.profile)

            // Clear: moderate frost, higher refraction & dispersion than Regular
            assertTrue(clear.frost in 1.dp..5.dp)
            assertTrue(clear.dispersion > regular.dispersion)
            assertTrue(clear.refractionScale > regular.refractionScale)
            assertTrue(clear.noInvert)

            // Crystal: crisp center (zero frost), convex dome, magnification & allowed rim inversion
            assertEquals(0.dp, crystal.frost)
            assertEquals(GlassSurfaceProfile.CONVEX_ARC, crystal.profile)
            assertFalse(crystal.noInvert)
            assertTrue(crystal.zoom > 1.0f)
            assertTrue(crystal.dispersion > regular.dispersion)
            assertTrue(crystal.bezel > regular.bezel)
            assertTrue(crystal.thickness > regular.thickness)
        }
    }

    @Test
    fun `gaussian spectral weights normalize cleanly to unit RGB energy`() {
        val weights = NativeLiquidGlassTokens.buildFiveTapSpectralWeights(dispersion = 0.16f)
        assertEquals(20, weights.size)

        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        for (i in 0 until 5) {
            val base = i * 4
            sumR += weights[base]
            sumG += weights[base + 1]
            sumB += weights[base + 2]
            assertEquals(i / 4f, weights[base + 3], 0.0001f)
        }
        assertEquals(1.0f, sumR, 0.001f)
        assertEquals(1.0f, sumG, 0.001f)
        assertEquals(1.0f, sumB, 0.001f)
    }

    @Test
    fun `progressive tier selection covers API 24 through 33 plus cleanly`() {
        assertTrue(nativeGlassTierNameForApi(24).contains("Multi-Pass Optical Canvas Fallback"))
        assertTrue(nativeGlassTierNameForApi(30).contains("Multi-Pass Optical Canvas Fallback"))
        assertTrue(nativeGlassTierNameForApi(31).contains("RenderEffect Optical Blur"))
        assertTrue(nativeGlassTierNameForApi(32).contains("RenderEffect Optical Blur"))
        assertTrue(nativeGlassTierNameForApi(33).contains("Native AGSL Snell-Refraction"))
        assertTrue(nativeGlassTierNameForApi(37).contains("Native AGSL Snell-Refraction"))
        assertTrue(nativeGlassTierNameForApi(34, "Compile failure").contains("RenderEffect Optical Blur"))
    }

    @Test
    fun `floating nav dock prototype and lifted droplet follow reference optical recipe`() {
        for (dark in listOf(false, true)) {
            val dock = NativeLiquidGlassTokens.navDockSpec(dark)
            val droplet = NativeLiquidGlassTokens.navDropletSpec(dark)

            assertTrue(dock.frost <= 2.5.dp)
            assertTrue(dock.veil <= 0.15f)
            assertTrue(dock.refractionScale >= 1.2f)
            assertTrue(dock.dispersion >= 0.08f)
            assertTrue(dock.noInvert)
            assertEquals(GlassSurfaceProfile.SQUIRCLE, dock.profile)

            assertEquals(0.dp, droplet.frost)
            assertEquals(GlassSurfaceProfile.CONVEX_ARC, droplet.profile)
            assertTrue(droplet.zoom > 1.1f)
            assertFalse(droplet.noInvert)
        }
    }
}
