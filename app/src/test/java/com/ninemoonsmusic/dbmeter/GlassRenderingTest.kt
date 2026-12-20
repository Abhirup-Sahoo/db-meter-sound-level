package com.ninemoonsmusic.dbmeter

import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.appGlassMaterialFor
import com.ninemoonsmusic.dbmeter.ui.glass.appGlassQualityForApi
import io.github.angelomarzocchi.glass.GlassQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassRenderingTest {

    @Test
    fun appPresetsMapToThePinnedLibraryMaterials() {
        for (dark in listOf(false, true)) {
            val regular = appGlassMaterialFor(AppGlassPreset.REGULAR, dark)
            val clear = appGlassMaterialFor(AppGlassPreset.CLEAR, dark)
            val crystal = appGlassMaterialFor(AppGlassPreset.CRYSTAL, dark)
            assertTrue(regular.frost > clear.frost)
            assertTrue(crystal.bevel > clear.bevel)
            assertTrue(regular.tintAmount in 0f..1f)
            assertTrue(clear.hairlineWidth > 0.dp)
        }
    }

    @Test
    fun glassQualityMatchesTheAndroidApiFloor() {
        assertEquals(GlassQuality.Tinted, appGlassQualityForApi(24))
        assertEquals(GlassQuality.Tinted, appGlassQualityForApi(30))
        assertEquals(GlassQuality.Frosted, appGlassQualityForApi(31))
        assertEquals(GlassQuality.Frosted, appGlassQualityForApi(32))
        assertEquals(GlassQuality.Full, appGlassQualityForApi(33))
        assertEquals(GlassQuality.Full, appGlassQualityForApi(37))
    }

    @Test
    fun appGlassLayoutTokensRemainUsable() {
        assertTrue(AppGlassTokens.HeroCornerRadius > 0.dp)
        assertTrue(AppGlassTokens.CardCornerRadius > 0.dp)
        assertTrue(AppGlassTokens.ControlCornerRadius > 0.dp)
        assertTrue(AppGlassTokens.DialogCornerRadius > 0.dp)
        assertTrue(AppGlassTokens.NavDockHeight > 0.dp)
        assertTrue(AppGlassTokens.TabBarHeight > 0.dp)
    }
}
