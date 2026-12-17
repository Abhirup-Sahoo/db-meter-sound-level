package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.glass.OpticTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.glass.rememberPrefersReducedMotion
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassDialog
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassSurface
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Optical material preset mapping for legacy callsites transitioning onto NativeLiquidGlass.
 */
enum class OpticSurfaceStyle {
    CLEAR_LIQUID,
    SMOKED_OPTIC
}

/**
 * Spring pop-up entrance transition (isolated from 10 Hz sound readout ticks and never dims to 0 alpha).
 */
fun Modifier.liquidEntrance(
    index: Int = 0,
    enabled: Boolean = true,
    initialOffsetYDp: Float = 10f,
    initialScale: Float = 0.975f
): Modifier = composed {
    val reducedMotion = rememberPrefersReducedMotion()
    val shouldAnimate = enabled && !reducedMotion

    if (!shouldAnimate) {
        this
    } else {
        val alphaAnim = remember { Animatable(0.82f) }
        val offsetAnim = remember { Animatable(initialOffsetYDp.coerceAtMost(10f)) }
        val scaleAnim = remember { Animatable(initialScale.coerceAtLeast(0.975f)) }

        LaunchedEffect(Unit) {
            val staggerMs = (index.coerceIn(0, 4) * 20L)
            if (staggerMs > 0L) delay(staggerMs)
            val springSpec = spring<Float>(
                dampingRatio = NativeLiquidGlassTokens.DialogSpringDamping,
                stiffness = NativeLiquidGlassTokens.DialogSpringStiffness
            )
            launch {
                alphaAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = OpticTokens.MotionFastMs, easing = FastOutSlowInEasing)
                )
            }
            launch { offsetAnim.animateTo(targetValue = 0f, animationSpec = springSpec) }
            launch { scaleAnim.animateTo(targetValue = 1f, animationSpec = springSpec) }
        }

        this.graphicsLayer {
            alpha = alphaAnim.value
            translationY = offsetAnim.value * density
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
        }
    }
}

/**
 * Responsive spring press energize scale modifier.
 */
fun Modifier.expressivePressScale(
    isPressed: Boolean,
    pressedScale: Float = NativeLiquidGlassTokens.DefaultPressScale
): Modifier = composed {
    val reducedMotion = rememberPrefersReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = NativeLiquidGlassTokens.PressSpringDamping,
            stiffness = NativeLiquidGlassTokens.PressSpringStiffness
        ),
        label = "expressivePressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NativeLiquidGlassTokens.CardCornerRadius,
    @Suppress("UNUSED_PARAMETER")
    shape: Shape = RoundedCornerShape(cornerRadius),
    accentColor: Color? = null,
    style: OpticSurfaceStyle = OpticSurfaceStyle.CLEAR_LIQUID,
    capsuleMode: Boolean = false,
    elevation: Dp = 0.dp,
    @Suppress("UNUSED_PARAMETER")
    pressedHighlight: Boolean = false,
    @Suppress("UNUSED_PARAMETER")
    surfaceOverlayColor: Color = Color.Transparent,
    contentAlignment: Alignment = Alignment.TopStart,
    dark: Boolean = isAppDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    NativeLiquidGlassSurface(
        modifier = modifier,
        preset = if (style == OpticSurfaceStyle.CLEAR_LIQUID) NativeLiquidGlassPreset.CLEAR else NativeLiquidGlassPreset.REGULAR,
        cornerRadius = if (capsuleMode) NativeLiquidGlassTokens.PillCornerRadius else cornerRadius,
        accentColor = accentColor,
        useLiveBackdrop = true,
        elevation = elevation,
        dark = dark,
        contentAlignment = contentAlignment,
        content = content
    )
}

@Composable
fun SmokedOpticSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NativeLiquidGlassTokens.CardCornerRadius,
    @Suppress("UNUSED_PARAMETER")
    shape: Shape = RoundedCornerShape(cornerRadius),
    accentColor: Color? = null,
    capsuleMode: Boolean = false,
    elevation: Dp = 0.dp,
    @Suppress("UNUSED_PARAMETER")
    pressedHighlight: Boolean = false,
    contentAlignment: Alignment = Alignment.TopStart,
    dark: Boolean = isAppDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    NativeLiquidGlassSurface(
        modifier = modifier,
        preset = NativeLiquidGlassPreset.REGULAR,
        cornerRadius = if (capsuleMode) NativeLiquidGlassTokens.PillCornerRadius else cornerRadius,
        accentColor = accentColor,
        useLiveBackdrop = false,
        elevation = elevation,
        dark = dark,
        contentAlignment = contentAlignment,
        content = content
    )
}

@Composable
fun LiquidGlassTabIndicator(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    cornerRadius: Dp = 18.dp,
    dark: Boolean = isAppDarkTheme()
) {
    val activeAccent = accentColor ?: if (dark) NativeLiquidGlassTokens.CyanAccent else NativeLiquidGlassTokens.LightCyanAccent
    NativeLiquidGlassSurface(
        modifier = modifier,
        preset = NativeLiquidGlassPreset.CRYSTAL,
        cornerRadius = cornerRadius,
        accentColor = activeAccent,
        useLiveBackdrop = false,
        elevation = 2.dp,
        dark = dark,
        content = {}
    )
}

@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NativeLiquidGlassTokens.DialogCornerRadius,
    accentColor: Color? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(22.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    NativeLiquidGlassDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside,
        contentPadding = contentPadding,
        content = content
    )
}
