package com.ninemoonsmusic.dbmeter.ui.glass

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import io.github.angelomarzocchi.glass.GlassBackdrop as UpstreamGlassBackdrop
import io.github.angelomarzocchi.glass.GlassQuality
import io.github.angelomarzocchi.glass.DefaultKeyLight
import io.github.angelomarzocchi.glass.glassBackdrop
import io.github.angelomarzocchi.glass.rememberGlassBackdrop as rememberUpstreamGlassBackdrop
import io.github.angelomarzocchi.glass.rememberTiltKeyLight

typealias GlassBackdrop = UpstreamGlassBackdrop

val LocalAmbientGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }
val LocalPrefersReducedMotion = compositionLocalOf<Boolean?> { null }
private val LocalAppGlassKeyLight = staticCompositionLocalOf<() -> Offset> { { DefaultKeyLight } }

@Composable
fun isAppDarkTheme(): Boolean = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun rememberPrefersReducedMotion(): Boolean {
    LocalPrefersReducedMotion.current?.let { return it }
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop = rememberUpstreamGlassBackdrop()

fun appGlassQualityForApi(apiLevel: Int): GlassQuality = when {
    apiLevel >= 33 -> GlassQuality.Full
    apiLevel >= 31 -> GlassQuality.Frosted
    else -> GlassQuality.Tinted
}

@Composable
fun ProvideAppGlassLighting(content: @Composable () -> Unit) {
    val keyLight = rememberTiltKeyLight()
    CompositionLocalProvider(LocalAppGlassKeyLight provides keyLight, content = content)
}

@Composable
internal fun appGlassKeyLight(): () -> Offset = LocalAppGlassKeyLight.current

/** Branded page artwork recorded once by compose-glass for sibling surfaces to sample. */
@Composable
fun AppAmbientBackground(dark: Boolean, modifier: Modifier = Modifier) {
    val base = if (dark) AppGlassTokens.DarkBackdropBase else AppGlassTokens.LightBackdropBase
    val upper = if (dark) Color(0xFF0E1B31) else Color(0xFFF7FAFF)
    val coolBlue = if (dark) Color(0xFF1A6091) else Color(0xFF62D6E2)
    val cyan = if (dark) Color(0xFF0085A1) else Color(0xFF42CEDD)
    val indigo = if (dark) Color(0xFF39327A) else Color(0xFFB1A8F0)
    Canvas(modifier.fillMaxSize()) {
        drawRect(
            Brush.linearGradient(
                listOf(upper, base),
                start = Offset.Zero,
                end = Offset(size.width * 0.72f, size.height)
            )
        )
        // Refined luminous depth orbs so frosted compose-glass surfaces visibly refract color & light
        drawCircle(
            Brush.radialGradient(
                listOf(coolBlue.copy(alpha = if (dark) 0.36f else 0.24f), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.10f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.18f, size.height * 0.10f)
        )
        drawCircle(
            Brush.radialGradient(
                listOf(cyan.copy(alpha = if (dark) 0.26f else 0.20f), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.36f),
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.90f, size.height * 0.36f)
        )
        drawCircle(
            Brush.radialGradient(
                listOf(indigo.copy(alpha = if (dark) 0.28f else 0.18f), Color.Transparent),
                center = Offset(size.width * 0.76f, size.height * 0.80f),
                radius = size.width * 0.92f
            ),
            radius = size.width * 0.92f,
            center = Offset(size.width * 0.76f, size.height * 0.80f)
        )
    }
}

@Composable
fun AppGlassBackdropLayer(dark: Boolean, content: @Composable () -> Unit) {
    val backdrop = rememberGlassBackdrop()
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().glassBackdrop(backdrop)) {
            AppAmbientBackground(dark)
        }
        CompositionLocalProvider(LocalAmbientGlassBackdrop provides backdrop) { content() }
    }
}
