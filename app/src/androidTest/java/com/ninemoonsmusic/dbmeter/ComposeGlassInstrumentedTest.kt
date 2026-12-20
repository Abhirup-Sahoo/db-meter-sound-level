package com.ninemoonsmusic.dbmeter

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.angelomarzocchi.glass.glassShaderError
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComposeGlassInstrumentedTest {

    @Test
    fun pinnedComposeGlassShaderProgramsCompileOnSupportedAndroidVersions() {
        if (Build.VERSION.SDK_INT >= 33) {
            assertNull("compose-glass shader compilation failed: ${glassShaderError()}", glassShaderError())
        }
    }
}
