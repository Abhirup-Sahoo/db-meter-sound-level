package com.ninemoonsmusic.dbmeter

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ninemoonsmusic.dbmeter.ui.glass.activeGlassTierName
import com.ninemoonsmusic.dbmeter.ui.glass.glassShaderError
import com.ninemoonsmusic.dbmeter.ui.liquidglass.activeNativeGlassTierName
import com.ninemoonsmusic.dbmeter.ui.liquidglass.nativeLiquidGlassShaderError
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device instrumented tests verifying genuine GPU AGSL shader compilation
 * on Android 13+ (API 33+) without Espresso InputManager reflection issues on Android 17.
 */
@RunWith(AndroidJUnit4::class)
class LiquidGlassShaderInstrumentedTest {

    @Test
    fun shaderProgramsCompileCleanlyOnAndroid13Plus() {
        val error = glassShaderError()
        if (Build.VERSION.SDK_INT >= 33) {
            assertNull("Expected real AGSL compilation on API ${Build.VERSION.SDK_INT}, got: $error", error)
            assertTrue(activeGlassTierName().contains("GPU AGSL Optical Glass"))
        } else {
            assertNotNull(error)
        }
    }

    @Test
    fun nativeLiquidGlassAgslShaderCompilesCleanlyOnAndroid13Plus() {
        val error = nativeLiquidGlassShaderError()
        if (Build.VERSION.SDK_INT >= 33) {
            assertNull("Expected v1.4.9 Native AGSL compilation on API ${Build.VERSION.SDK_INT}, got: $error", error)
            assertTrue(activeNativeGlassTierName().contains("Native AGSL Snell-Refraction"))
        } else {
            assertNotNull(error)
        }
    }
}
