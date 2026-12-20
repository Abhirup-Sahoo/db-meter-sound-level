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
    val upper = if (dark) Color(0xFF111B2B) else Color(0xFFF7FAFF)
    val cyan = if (dark) Color(0xFF006A79) else Color(0xFF62D6E2)
    val violet = if (dark) Color(0xFF342B68) else Color(0xFFB8B1EE)
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(listOf(upper, base), start = Offset.Zero,
            end = Offset(size.width * .8f, size.height)))
        drawCircle(Brush.radialGradient(listOf(cyan.copy(alpha = if (dark) .25f else .20f), Color.Transparent),
            center = Offset(size.width * .12f, size.height * .18f), radius = size.width * .82f),
            radius = size.width * .82f, center = Offset(size.width * .12f, size.height * .18f))
        drawCircle(Brush.radialGradient(listOf(violet.copy(alpha = if (dark) .18f else .16f), Color.Transparent),
            center = Offset(size.width * .92f, size.height * .72f), radius = size.width * .9f),
            radius = size.width * .9f, center = Offset(size.width * .92f, size.height * .72f))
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
