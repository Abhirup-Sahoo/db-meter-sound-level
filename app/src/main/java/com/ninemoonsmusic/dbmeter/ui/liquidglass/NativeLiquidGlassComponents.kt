/*
 * Copyright (c) 2026 lzq20121022-tech (Reference UI presets, tab droplet & slider recipes:
 * https://github.com/lzq20121022-tech/the-best-liquid-glass, MIT License)
 * Native Android Jetpack Compose component suite by Nine Moons Music (com.ninemoonsmusic.dbmeter).
 */
package com.ninemoonsmusic.dbmeter.ui.liquidglass

import android.graphics.Paint
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.glass.rememberPrefersReducedMotion
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.CoralRed
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelAmber
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.LevelRed
import com.ninemoonsmusic.dbmeter.ui.theme.LevelYellow
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue
import com.ninemoonsmusic.dbmeter.ui.theme.SonicTeal
import com.ninemoonsmusic.dbmeter.ui.theme.SonicViolet
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 1. Core Native Optical Liquid Glass Surface backed by [NativeLiquidGlassPreset].
 *
 * Uses API 33+ AGSL Snell refraction over [backdrop] when [useLiveBackdrop] is true,
 * API 31–32 RenderEffect frost fallback, and API 24–30 optical multi-pass Canvas rendering.
 */
@Composable
fun NativeLiquidGlassSurface(
    modifier: Modifier = Modifier,
    preset: NativeLiquidGlassPreset = NativeLiquidGlassPreset.REGULAR,
    specOverride: NativeGlassSpec? = null,
    cornerRadius: Dp = NativeLiquidGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    backdrop: NativeGlassBackdrop? = LocalNativeGlassBackdrop.current,
    useLiveBackdrop: Boolean = true,
    touchState: LiquidTouchState? = null,
    selectionRect: Rect = Rect.Zero,
    selectionRectProvider: (() -> Rect)? = null,
    selectionOn: Float = 0f,
    selectionColor: Color = NativeLiquidGlassTokens.CyanAccent,
    elevation: Dp = 0.dp,
    dark: Boolean = isAppDarkTheme(),
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val activeBackdrop = if (useLiveBackdrop) backdrop else null
    val painter = rememberNativeGlassPainter(useLiveBackdrop = activeBackdrop != null)
    val spec = remember(preset, specOverride, dark, accentColor) {
        specOverride ?: NativeLiquidGlassTokens.specFor(preset = preset, dark = dark, accentColor = accentColor)
    }
    val shape = if (cornerRadius >= 500.dp) CircleShape else RoundedCornerShape(cornerRadius)
    val shadowColor = Color.Black.copy(alpha = spec.shadowOpacity)

    painter.selectionPlate.selectionOn = selectionOn
    painter.selectionPlate.selectionColor = selectionColor

    Box(
        modifier = modifier
            .liquidGlassInvalidateTarget(activeBackdrop)
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = shape,
                        ambientColor = shadowColor,
                        spotColor = shadowColor
                    )
                } else {
                    Modifier
                }
            )
            .onGloballyPositioned { coords ->
                if (activeBackdrop != null) {
                    painter.origin = coords.positionInRoot()
                }
            }
            .clip(shape)
            .drawBehind {
                painter.selectionPlate.selectionRect = selectionRectProvider?.invoke() ?: selectionRect
                val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
                with(painter) {
                    drawGlass(
                        backdrop = activeBackdrop,
                        spec = spec,
                        cornerRadiusPx = radiusPx,
                        dark = dark,
                        touchState = touchState,
                        accentColor = accentColor
                    )
                }
            },
        contentAlignment = contentAlignment
    ) {
        CompositionLocalProvider(LocalContentColor provides NativeLiquidGlassTokens.primaryInk(dark)) {
            content()
        }
    }
}

/**
 * 2. Native Optical Liquid Glass Card (`REGULAR` for text-heavy content, `CLEAR` over media/charts).
 */
@Composable
fun NativeLiquidGlassCard(
    modifier: Modifier = Modifier,
    preset: NativeLiquidGlassPreset = NativeLiquidGlassPreset.REGULAR,
    cornerRadius: Dp = NativeLiquidGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    useLiveBackdrop: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val touchState = if (onClick != null) rememberLiquidTouchState() else null
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed && !reducedMotion) 0.985f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = NativeLiquidGlassTokens.PressSpringDamping,
            stiffness = NativeLiquidGlassTokens.PressSpringStiffness
        ),
        label = "nativeGlassCardPress"
    )

    val interactiveModifier = if (onClick != null && touchState != null) {
        modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .liquidTouchFeedback(touchState, jellyMultiplier = 0.65f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    } else {
        modifier
    }

    NativeLiquidGlassSurface(
        modifier = interactiveModifier,
        preset = preset,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        useLiveBackdrop = useLiveBackdrop,
        touchState = touchState,
        elevation = if (dark) 4.dp else 3.dp,
        dark = dark,
        content = content
    )
}

/**
 * 3. Native Liquid Glass Action Button (`REGULAR` material + press energize + touch glow).
 */
@Composable
fun NativeLiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    isDestructive: Boolean = false,
    accentColor: Color = NativeLiquidGlassTokens.CyanAccent,
    cornerRadius: Dp = NativeLiquidGlassTokens.ControlCornerRadius,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val touchState = rememberLiquidTouchState()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) NativeLiquidGlassTokens.DefaultPressScale else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = NativeLiquidGlassTokens.PressSpringDamping,
            stiffness = NativeLiquidGlassTokens.PressSpringStiffness
        ),
        label = "nativeBtnScale"
    )

    val resolvedAccent = when {
        isDestructive -> CoralRed
        isPrimary -> accentColor
        else -> null
    }
    val contentTint = when {
        !enabled -> NativeLiquidGlassTokens.secondaryInk(dark).copy(alpha = 0.45f)
        isDestructive -> if (dark) Color(0xFFFFD6DA) else Color(0xFFB41B29)
        isPrimary -> if (dark) Color.White else Color(0xFF042D39)
        else -> NativeLiquidGlassTokens.primaryInk(dark)
    }

    var buttonSize by remember { mutableStateOf(Size.Zero) }

    NativeLiquidGlassSurface(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .onGloballyPositioned { coords ->
                val newW = coords.size.width.toFloat()
                val newH = coords.size.height.toFloat()
                if (buttonSize.width != newW || buttonSize.height != newH) {
                    buttonSize = Size(newW, newH)
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.50f
            }
            .liquidTouchFeedback(touchState, jellyMultiplier = 0.9f, enabled = enabled)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        preset = NativeLiquidGlassPreset.REGULAR,
        cornerRadius = cornerRadius,
        accentColor = resolvedAccent,
        touchState = touchState,
        selectionRectProvider = {
            if ((isPrimary || isDestructive) && buttonSize.width > 1f && buttonSize.height > 1f) {
                Rect(0f, 0f, buttonSize.width, buttonSize.height)
            } else {
                Rect.Zero
            }
        },
        selectionOn = when {
            !isPrimary && !isDestructive -> 0f
            isPressed && enabled -> 0.95f
            else -> 0.72f
        },
        selectionColor = resolvedAccent ?: NativeLiquidGlassTokens.CyanAccent,
        elevation = if (isPrimary) 6.dp else 2.dp,
        dark = dark,
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentTint) {
            Row(
                modifier = Modifier.padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

/**
 * 4. Native Liquid Glass Icon Button (`REGULAR` dome lens with touch glow and press energize).
 */
@Composable
fun NativeLiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = NativeLiquidGlassTokens.CyanAccent,
    cornerRadius: Dp = NativeLiquidGlassTokens.ControlCornerRadius,
    content: @Composable () -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val touchState = rememberLiquidTouchState()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) NativeLiquidGlassTokens.IconPressScale else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = NativeLiquidGlassTokens.PressSpringDamping,
            stiffness = NativeLiquidGlassTokens.PressSpringStiffness
        ),
        label = "nativeIconBtnScale"
    )

    NativeLiquidGlassSurface(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.44f
            }
            .liquidTouchFeedback(touchState, jellyMultiplier = 0.8f, enabled = enabled)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        preset = NativeLiquidGlassPreset.REGULAR,
        cornerRadius = cornerRadius,
        accentColor = if (enabled) accentColor else null,
        touchState = touchState,
        elevation = 4.dp,
        dark = dark,
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * 5. Native Floating Liquid Glass Navigation Bar (`the-best-liquid-glass` Two-Pass Dock Prototype).
 *
 * Pass 0: Clear-center, curved-rim optical stadium bar sampling live scrolling page content beneath it
 *         with Snell refraction, spectral chromatic rim dispersion, OKLab specular glare, Fresnel
 *         edge reflections, and a subtle resting selection pill.
 * Pass 1: Press & slide gesture lifts a `CRYSTAL` optical droplet lens over the dock (`dockPass0Backdrop`),
 *         magnifying and bending the icons, labels, and refracted page underneath with spring/jelly physics.
 */
@Composable
fun NativeLiquidGlassNavigation(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: NativeGlassBackdrop? = LocalNativeGlassBackdrop.current
) {
    val items = remember { Screen.bottomNavItems }
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val view = LocalView.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()
    val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360

    val targetIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val animatedIndex = remember { Animatable(targetIndex.toFloat()) }
    val liftAnim = remember { Animatable(0f) }
    var isDraggingTabs by remember { mutableStateOf(false) }

    LaunchedEffect(targetIndex, isDraggingTabs, reducedMotion) {
        if (!isDraggingTabs) {
            if (reducedMotion) {
                animatedIndex.snapTo(targetIndex.toFloat())
            } else {
                animatedIndex.animateTo(
                    targetValue = targetIndex.toFloat(),
                    animationSpec = spring(
                        dampingRatio = NativeLiquidGlassTokens.DropletSpringDamping,
                        stiffness = NativeLiquidGlassTokens.DropletSpringStiffness
                    )
                )
            }
        }
    }

    val touchState = rememberLiquidTouchState()
    val dropletTouchState = rememberLiquidTouchState()
    val dockPass0Backdrop = rememberNativeGlassBackdrop()

    val horizontalInsetPx = with(density) { 4.dp.toPx() }
    val pillInsetPx = with(density) { 4.dp.toPx() }
    val activeAccent = if (dark) NativeLiquidGlassTokens.CyanAccent else NativeLiquidGlassTokens.LightCyanAccent
    val selectedInk = NativeLiquidGlassTokens.activeTabInk(dark)
    val inactiveInk = if (dark) Color(0xFFE6F0FC) else Color(0xFF102033)
    val dockSpec = remember(dark, activeAccent) {
        NativeLiquidGlassTokens.navDockSpec(dark = dark, accentColor = activeAccent)
    }
    val dropletSpec = remember(dark, activeAccent) {
        NativeLiquidGlassTokens.navDropletSpec(dark = dark, accentColor = activeAccent)
    }

    var dockWidthPx by remember { mutableStateOf(0f) }
    var dockHeightPx by remember { mutableStateOf(0f) }
    val count = items.size.coerceAtLeast(1)
    val lift = if (reducedMotion) 0f else liftAnim.value.coerceIn(0f, 1.15f)
    val dropletVisible = lift > 0.02f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
            .padding(horizontal = if (isCompactWidth) 10.dp else 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        // Pass 0 Dock + Adaptive Icons/Labels recorded cleanly into dockPass0Backdrop when lifted
        NativeLiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(NativeLiquidGlassTokens.NavDockHeight)
                .onGloballyPositioned {
                    dockWidthPx = it.size.width.toFloat()
                    dockHeightPx = it.size.height.toFloat()
                }
                .then(
                    if (dropletVisible) {
                        Modifier.nativeGlassBackdropLive(dockPass0Backdrop)
                    } else {
                        Modifier
                    }
                )
                .pointerInput(items, reducedMotion) {
                    val slop = viewConfig.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var prev = down.position
                        var movedPastSlop = false
                        touchState.onPress(down.position, scope)
                        if (!reducedMotion) {
                            scope.launch {
                                liftAnim.animateTo(
                                    1f,
                                    spring(dampingRatio = 0.66f, stiffness = 460f)
                                )
                            }
                        }
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val pos = change.position
                            val delta = pos - prev
                            prev = pos
                            touchState.onDragDelta(pos, delta, jellyMul = 0.65f, scope)

                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val contentW = (w - horizontalInsetPx * 2f).coerceAtLeast(1f)
                            val cellW = contentW / count
                            val totalDx = abs(pos.x - down.position.x)
                            if (totalDx > slop) {
                                movedPastSlop = true
                                isDraggingTabs = true
                            }
                            if (movedPastSlop) {
                                change.consume()
                                val fracIdx = ((pos.x - horizontalInsetPx) / cellW - 0.5f)
                                    .coerceIn(0f, (count - 1).toFloat())
                                val dropletLocal = Offset(
                                    x = (pos.x - (horizontalInsetPx + fracIdx * cellW)).coerceAtLeast(0f),
                                    y = (size.height * 0.5f)
                                )
                                dropletTouchState.onDragDelta(dropletLocal, delta, jellyMul = 1.15f, scope)
                                scope.launch { animatedIndex.snapTo(fracIdx) }
                            }
                        }
                        touchState.onRelease(scope)
                        dropletTouchState.onRelease(scope)
                        if (movedPastSlop) {
                            val nearest = animatedIndex.value.roundToInt().coerceIn(0, count - 1)
                            isDraggingTabs = false
                            if (items[nearest].route != currentRoute) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onNavigate(items[nearest])
                            }
                        }
                        if (!reducedMotion) {
                            scope.launch {
                                liftAnim.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.68f, stiffness = 420f)
                                )
                            }
                        }
                    }
                },
            specOverride = dockSpec,
            backdrop = backdrop,
            useLiveBackdrop = backdrop != null,
            cornerRadius = NativeLiquidGlassTokens.PillCornerRadius,
            accentColor = activeAccent,
            touchState = touchState,
            selectionRectProvider = {
                if (dockWidthPx > 1f && dockHeightPx > 1f && !dropletVisible) {
                    val contentW = (dockWidthPx - horizontalInsetPx * 2f).coerceAtLeast(1f)
                    val cellW = contentW / count
                    val curIdx = animatedIndex.value
                    val travel = abs(curIdx - targetIndex).coerceIn(0f, 1f)
                    val jellyExtra = cellW * 0.14f * travel
                    val pillLeft = (horizontalInsetPx + curIdx * cellW + pillInsetPx - jellyExtra * 0.5f)
                        .coerceAtLeast(horizontalInsetPx)
                    val pillRight = (horizontalInsetPx + (curIdx + 1f) * cellW - pillInsetPx + jellyExtra * 0.5f)
                        .coerceAtMost(dockWidthPx - horizontalInsetPx)
                    Rect(pillLeft, pillInsetPx, pillRight, dockHeightPx - pillInsetPx)
                } else {
                    Rect.Zero
                }
            },
            selectionOn = if (dropletVisible) 0f else 0.72f,
            selectionColor = activeAccent,
            elevation = if (dark) 12.dp else 8.dp,
            dark = dark,
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { screen ->
                    key(screen.route) {
                        val isSelected = screen.route == currentRoute
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected && !reducedMotion) 1.09f else 1f,
                            animationSpec = if (reducedMotion) snap() else spring(
                                dampingRatio = NativeLiquidGlassTokens.DropletSpringDamping,
                                stiffness = NativeLiquidGlassTokens.DropletSpringStiffness
                            ),
                            label = "navIconScale"
                        )
                        val ink by animateColorAsState(
                            targetValue = if (isSelected) selectedInk else inactiveInk,
                            animationSpec = if (reducedMotion) snap() else tween(NativeLiquidGlassTokens.MotionFastMs),
                            label = "navInk"
                        )
                        val itemInteraction = remember { MutableInteractionSource() }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics(mergeDescendants = true) {
                                    role = Role.Tab
                                    selected = isSelected
                                    contentDescription = screen.title
                                }
                                .clickable(
                                    interactionSource = itemInteraction,
                                    indication = null
                                ) {
                                    if (!isSelected) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                    onNavigate(screen)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            ) {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = null,
                                    tint = ink,
                                    modifier = Modifier
                                        .size(if (isCompactWidth) 19.dp else 21.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = screen.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = if (isCompactWidth) 9.5.sp else 10.5.sp,
                                        shadow = Shadow(
                                            color = if (dark) Color(0x88040B16) else Color(0x55FFFFFF),
                                            offset = Offset(0f, 1f),
                                            blurRadius = 3f
                                        )
                                    ),
                                    color = ink,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pass 1 Lifted Liquid Droplet Lens (refracts & magnifies Pass 0 icons, text, and background)
        if (dropletVisible && dockWidthPx > 1f && dockHeightPx > 1f) {
            val contentW = (dockWidthPx - horizontalInsetPx * 2f).coerceAtLeast(1f)
            val cellW = contentW / count
            val curIdx = animatedIndex.value
            val dropletBaseW = (cellW - pillInsetPx * 2f).coerceAtLeast(dockHeightPx - 8f)
            val dropletW = dropletBaseW + with(density) { 12.dp.toPx() } * lift
            val dropletH = (dockHeightPx - pillInsetPx * 2f) + with(density) { 10.dp.toPx() } * lift
            val centerX = horizontalInsetPx + (curIdx + 0.5f) * cellW
            val xOffsetPx = (centerX - dockWidthPx * 0.5f).roundToInt()

            NativeLiquidGlassSurface(
                modifier = Modifier
                    .offset { IntOffset(xOffsetPx, 0) }
                    .size(
                        width = with(density) { dropletW.toDp() },
                        height = with(density) { dropletH.toDp() }
                    )
                    .graphicsLayer {
                        alpha = lift.coerceIn(0f, 1f)
                    },
                specOverride = dropletSpec,
                backdrop = dockPass0Backdrop,
                useLiveBackdrop = true,
                cornerRadius = NativeLiquidGlassTokens.PillCornerRadius,
                accentColor = activeAccent,
                touchState = dropletTouchState,
                elevation = if (dark) 10.dp else 6.dp,
                dark = dark,
                contentAlignment = Alignment.Center
            ) { }
        }
    }
}

data class NativeGlassTabItem<T>(
    val id: T,
    val label: String,
    val icon: ImageVector? = null
)

/**
 * 6. Native Liquid Glass Tab Bar (`REGULAR` bar with floating sliding droplet selection capsule).
 */
@Composable
fun <T> NativeLiquidGlassTabBar(
    items: List<NativeGlassTabItem<T>>,
    selectedId: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    height: Dp = NativeLiquidGlassTokens.TabBarHeight
) {
    if (items.isEmpty()) return
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val activeAccent = accentColor ?: if (dark) NativeLiquidGlassTokens.CyanAccent else NativeLiquidGlassTokens.LightCyanAccent
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)

    val itemLefts = remember(items.size) { mutableStateListOf<Float>().apply { repeat(items.size) { add(0f) } } }
    val itemWidths = remember(items.size) { mutableStateListOf<Float>().apply { repeat(items.size) { add(0f) } } }
    val indicatorX = remember { Animatable(0f) }
    val indicatorW = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex, itemLefts.getOrNull(selectedIndex), itemWidths.getOrNull(selectedIndex)) {
        val left = itemLefts.getOrNull(selectedIndex) ?: 0f
        val width = itemWidths.getOrNull(selectedIndex) ?: 0f
        if (width <= 0f) return@LaunchedEffect
        if (!initialized || reducedMotion) {
            indicatorX.snapTo(left)
            indicatorW.snapTo(width)
            initialized = true
        } else {
            val spec = spring<Float>(
                dampingRatio = NativeLiquidGlassTokens.DropletSpringDamping,
                stiffness = NativeLiquidGlassTokens.DropletSpringStiffness
            )
            launch { indicatorX.animateTo(left, spec) }
            launch { indicatorW.animateTo(width, spec) }
        }
    }

    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    var barHeightPx by remember { mutableStateOf(0f) }
    val touchState = rememberLiquidTouchState()

    val dropletRect = if (indicatorW.value > 2f && barHeightPx > 2f) {
        Rect(
            left = padPx + indicatorX.value,
            top = padPx,
            right = padPx + indicatorX.value + indicatorW.value,
            bottom = (barHeightPx - padPx).coerceAtLeast(padPx + 2f)
        )
    } else {
        Rect.Zero
    }

    NativeLiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = height)
            .onGloballyPositioned { barHeightPx = it.size.height.toFloat() }
            .liquidTouchFeedback(touchState, jellyMultiplier = 0.6f),
        preset = NativeLiquidGlassPreset.REGULAR,
        cornerRadius = NativeLiquidGlassTokens.PillCornerRadius,
        accentColor = activeAccent,
        touchState = touchState,
        selectionRect = dropletRect,
        selectionOn = 0.90f,
        selectionColor = activeAccent,
        elevation = if (dark) 4.dp else 2.dp,
        dark = dark,
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                val isPressed by interaction.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (isPressed && !reducedMotion) 0.955f else 1f,
                    animationSpec = if (reducedMotion) snap() else spring(
                        dampingRatio = NativeLiquidGlassTokens.PressSpringDamping,
                        stiffness = NativeLiquidGlassTokens.PressSpringStiffness
                    ),
                    label = "tabDropletScale"
                )
                val ink by animateColorAsState(
                    targetValue = if (isSelected) NativeLiquidGlassTokens.activeTabInk(dark) else NativeLiquidGlassTokens.secondaryInk(dark),
                    animationSpec = if (reducedMotion) snap() else tween(NativeLiquidGlassTokens.MotionFastMs),
                    label = "tabDropletInk"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = (height - 8.dp).coerceAtLeast(38.dp))
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(RoundedCornerShape(NativeLiquidGlassTokens.PillCornerRadius))
                        .onGloballyPositioned { coords ->
                            val l = coords.positionInParent().x
                            val w = coords.size.width.toFloat()
                            if (itemLefts[index] != l) itemLefts[index] = l
                            if (itemWidths[index] != w) itemWidths[index] = w
                        }
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                            role = Role.Tab
                            contentDescription = item.label
                        }
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { if (!isSelected) onSelect(item.id) }
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = ink,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            ),
                            color = ink,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * 7. Native Liquid Glass Modal Dialog (`REGULAR` optical body + spring scale-and-fade entrance).
 */
@Composable
fun NativeLiquidGlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NativeLiquidGlassTokens.DialogCornerRadius,
    accentColor: Color? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(22.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        val alphaAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
        val scaleAnim = remember { Animatable(if (reducedMotion) 1f else 0.90f) }
        val translateYAnim = remember { Animatable(if (reducedMotion) 0f else 18f) }

        LaunchedEffect(Unit) {
            if (!reducedMotion) {
                val springSpec = spring<Float>(
                    dampingRatio = NativeLiquidGlassTokens.DialogSpringDamping,
                    stiffness = NativeLiquidGlassTokens.DialogSpringStiffness
                )
                launch { alphaAnim.animateTo(1f, tween(NativeLiquidGlassTokens.MotionFastMs)) }
                launch { scaleAnim.animateTo(1f, springSpec) }
                launch { translateYAnim.animateTo(0f, springSpec) }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .wrapContentHeight()
                .graphicsLayer {
                    alpha = alphaAnim.value
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationY = translateYAnim.value * density
                }
                .then(modifier),
            contentAlignment = Alignment.Center
        ) {
            NativeLiquidGlassSurface(
                preset = NativeLiquidGlassPreset.REGULAR,
                cornerRadius = cornerRadius,
                accentColor = accentColor ?: NativeLiquidGlassTokens.CyanAccent,
                useLiveBackdrop = false,
                elevation = 16.dp,
                dark = dark,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(contentPadding),
                    content = content
                )
            }
        }
    }
}

/**
 * 8. Native Liquid Glass Switch (`REGULAR` track + `CRYSTAL` sliding droplet knob).
 */
@Composable
fun NativeLiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = NativeLiquidGlassTokens.CyanAccent
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val offsetFrac by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = NativeLiquidGlassTokens.DropletSpringDamping,
            stiffness = NativeLiquidGlassTokens.DropletSpringStiffness
        ),
        label = "nativeGlassToggleFrac"
    )
    val effectiveFrac = if (reducedMotion) (if (checked) 1f else 0f) else offsetFrac
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val knobScale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) 1.12f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = NativeLiquidGlassTokens.PressSpringDamping,
            stiffness = NativeLiquidGlassTokens.PressSpringStiffness
        ),
        label = "nativeToggleKnobScale"
    )

    val trackBackdrop = rememberNativeGlassBackdrop()
    val trackWidth = 56.dp
    val trackHeight = 32.dp
    val knobWidth = 26.dp
    val knobHeight = 24.dp
    val maxSlide = trackWidth - knobWidth - 6.dp
    val knobBorder = if (checked) accentColor else (if (dark) Color(0x55FFFFFF) else Color(0x5512263F))

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        // Track bed recorded cleanly into local backdrop so Crystal knob refracts track edges
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nativeGlassBackdropStatic(trackBackdrop, stateKey = checked to dark)
                .background(
                    if (checked) accentColor.copy(alpha = if (dark) 0.48f else 0.36f)
                    else (if (dark) Color(0xFF132036) else Color(0xFFD9E4F1))
                )
                .border(
                    width = 0.9.dp,
                    color = knobBorder.copy(alpha = 0.65f),
                    shape = CircleShape
                )
        )

        // Crystal droplet thumb over track
        NativeLiquidGlassSurface(
            preset = NativeLiquidGlassPreset.CRYSTAL,
            cornerRadius = NativeLiquidGlassTokens.PillCornerRadius,
            backdrop = trackBackdrop,
            useLiveBackdrop = true,
            accentColor = if (checked) accentColor else null,
            elevation = 3.dp,
            dark = dark,
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .offset(x = maxSlide * effectiveFrac)
                .size(width = knobWidth, height = knobHeight)
                .graphicsLayer {
                    scaleX = knobScale
                    scaleY = knobScale
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (checked) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (checked) Color.White else (if (dark) Color(0x99FFFFFF) else Color(0x7713263E)),
                        CircleShape
                    )
            )
        }
    }
}

/**
 * 9. Accessible Native Liquid Glass Slider (Material 3 [Slider] with high-contrast inactive track,
 * vibrant cyan/teal active range, optional center zero reference tick, >= 48dp touch target, and
 * curved optical `CRYSTAL` refractive dome thumb with visible rim, internal highlight, and touch glow).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NativeLiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    accentColor: Color = NativeLiquidGlassTokens.CyanAccent,
    showCenterTick: Boolean = false
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val isInteracting = isPressed || isDragged
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thumbTouchState = rememberLiquidTouchState()
    val trackBackdrop = rememberNativeGlassBackdrop()

    val thumbW = 34.dp
    val thumbH = 28.dp
    val thumbCenterPx = with(density) { Offset(thumbW.toPx() * 0.5f, thumbH.toPx() * 0.5f) }

    LaunchedEffect(isInteracting) {
        if (isInteracting) {
            thumbTouchState.onPress(thumbCenterPx, scope)
        } else {
            thumbTouchState.onRelease(scope)
        }
    }

    val activeThumbScale by animateFloatAsState(
        targetValue = if (isInteracting && !reducedMotion) 1.15f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = NativeLiquidGlassTokens.PressSpringDamping,
            stiffness = NativeLiquidGlassTokens.PressSpringStiffness
        ),
        label = "nativeSliderThumbScale"
    )
    val touchGlowAlpha by animateFloatAsState(
        targetValue = if (isInteracting) 0.56f else 0.16f,
        animationSpec = if (reducedMotion) snap() else tween(NativeLiquidGlassTokens.MotionFastMs),
        label = "nativeSliderGlowAlpha"
    )

    val start = valueRange.start
    val end = valueRange.endInclusive
    val span = (end - start).coerceAtLeast(1e-5f)

    val resolvedAccent = if (dark) accentColor else NativeLiquidGlassTokens.LightCyanAccent
    val inactiveTrackColor = if (dark) Color(0xFF283E5E) else Color(0xFFB8CCE0)
    val inactiveTrackBorder = if (dark) Color(0x6688B2E6) else Color(0x70456488)
    val zeroTickColor = if (dark) Color(0xEAE6F4FF) else Color(0xD91A324D)
    val thumbRimColor = if (dark) Color(0xFFF4FBFF) else Color(0xFFFFFFFF)
    val thumbOuterContour = if (dark) accentColor.copy(alpha = 0.45f) else Color(0x5512324F)

    Slider(
        value = value.coerceIn(start, end),
        onValueChange = { next ->
            onValueChange(next.coerceIn(start, end))
        },
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        valueRange = valueRange,
        steps = steps,
        interactionSource = interactionSource,
        colors = SliderDefaults.colors(
            thumbColor = resolvedAccent,
            activeTrackColor = resolvedAccent,
            inactiveTrackColor = inactiveTrackColor
        ),
        track = { sliderState ->
            val activeFraction = ((sliderState.value - start) / span).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .nativeGlassBackdropStatic(
                        trackBackdrop,
                        stateKey = Triple(sliderState.value, dark, isInteracting)
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val trackH = 8.dp.toPx()
                    val trackY = (size.height - trackH) / 2f
                    val trackCorner = CornerRadius(trackH / 2f)

                    // Clearly visible inactive groove
                    drawRoundRect(
                        color = inactiveTrackColor,
                        topLeft = Offset(0f, trackY),
                        size = Size(size.width, trackH),
                        cornerRadius = trackCorner
                    )
                    drawRoundRect(
                        color = inactiveTrackBorder,
                        topLeft = Offset(0f, trackY),
                        size = Size(size.width, trackH),
                        cornerRadius = trackCorner,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    val fillX = size.width * activeFraction
                    if (showCenterTick) {
                        val centerX = size.width * 0.5f
                        val left = minOf(centerX, fillX)
                        val right = maxOf(centerX, fillX)
                        if (right - left > 1f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(SonicTeal, accentColor),
                                    startX = left,
                                    endX = right
                                ),
                                topLeft = Offset(left, trackY),
                                size = Size(right - left, trackH),
                                cornerRadius = trackCorner
                            )
                        }
                        // Crisp 0 dB center reference anchor tick
                        drawLine(
                            color = zeroTickColor,
                            start = Offset(centerX, trackY - 5.dp.toPx()),
                            end = Offset(centerX, trackY + trackH + 5.dp.toPx()),
                            strokeWidth = 2.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    } else {
                        val w = fillX.coerceAtLeast(0f)
                        if (w > 1f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(SonicTeal, accentColor),
                                    startX = 0f,
                                    endX = fillX
                                ),
                                topLeft = Offset(0f, trackY),
                                size = Size(w, trackH),
                                cornerRadius = trackCorner
                            )
                        }
                    }
                }
            }
        },
        thumb = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = touchGlowAlpha),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension * 0.50f
                            )
                        )
                    }
                    .graphicsLayer {
                        scaleX = activeThumbScale
                        scaleY = activeThumbScale
                    }
            ) {
                NativeLiquidGlassSurface(
                    preset = NativeLiquidGlassPreset.CRYSTAL,
                    cornerRadius = NativeLiquidGlassTokens.PillCornerRadius,
                    backdrop = trackBackdrop,
                    useLiveBackdrop = true,
                    touchState = thumbTouchState,
                    accentColor = resolvedAccent,
                    elevation = if (isInteracting) 8.dp else 4.dp,
                    dark = dark,
                    modifier = Modifier
                        .size(width = thumbW, height = thumbH)
                        .border(0.8.dp, thumbOuterContour, CircleShape)
                        .padding(0.8.dp)
                        .border(1.7.dp, thumbRimColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    // Visible cyan optical core + upper specular highlight crescent
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 18.dp, height = 11.dp)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lerp(resolvedAccent, Color.White, 0.35f).copy(alpha = if (isInteracting) 0.92f else 0.78f),
                                        lerp(resolvedAccent, SonicTeal, 0.45f).copy(alpha = if (isInteracting) 0.92f else 0.80f)
                                    )
                                ),
                                shape = CircleShape
                            )
                            .border(0.8.dp, Color.White.copy(alpha = 0.70f), CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 1.8.dp)
                                .size(width = 10.dp, height = 3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.65f), CircleShape)
                        )
                    }
                }
            }
        }
    )
}

private data class NativeGaugeTick(
    val label: String,
    val start: Offset,
    val end: Offset,
    val labelPos: Offset
)

/**
 * 10. Showcase Native Optical Liquid Glass dB Gauge (`CRYSTAL` curved optical bezel +
 * 10 Hz isolated smooth measurement arc & `-- dB` idle placeholder).
 */
@Composable
fun NativeLiquidGlassGauge(
    currentDb: Float,
    category: NoiseCategory,
    modifier: Modifier = Modifier,
    minDbScale: Float = 0.0f,
    maxDbScale: Float = 120.0f,
    showIdlePlaceholder: Boolean = false
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val targetDb = if (showIdlePlaceholder) minDbScale else currentDb.coerceIn(minDbScale, maxDbScale)
    val animatedDb by animateFloatAsState(
        targetValue = targetDb,
        animationSpec = if (reducedMotion) snap() else tween(85, easing = FastOutSlowInEasing),
        label = "nativeCrystalGaugeDb"
    )
    val displayIntTenth = remember(currentDb, showIdlePlaceholder) {
        if (showIdlePlaceholder || currentDb <= 0f) -1 else (currentDb * 10f).roundToInt()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(max = 268.dp)
            .aspectRatio(1f)
    ) {
        // Outer Showcase CRYSTAL Lens Ring (samples static Layer-0 backdrop only; zero 10Hz re-recording)
        NativeLiquidGlassSurface(
            preset = NativeLiquidGlassPreset.CRYSTAL,
            cornerRadius = 500.dp,
            accentColor = if (showIdlePlaceholder) ElectricCyan else category.color,
            useLiveBackdrop = true,
            elevation = if (dark) 12.dp else 8.dp,
            dark = dark,
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            GaugeDialContents(
                animatedDbProvider = { animatedDb },
                displayIntTenth = displayIntTenth,
                showIdlePlaceholder = showIdlePlaceholder,
                category = category,
                minDbScale = minDbScale,
                maxDbScale = maxDbScale,
                dark = dark,
                reducedMotion = reducedMotion
            )
        }
    }
}

@Composable
private fun GaugeDialContents(
    animatedDbProvider: () -> Float,
    displayIntTenth: Int,
    showIdlePlaceholder: Boolean,
    category: NoiseCategory,
    minDbScale: Float,
    maxDbScale: Float,
    dark: Boolean,
    reducedMotion: Boolean
) {
    val startAngle = 135f
    val sweepTotal = 270f
    val statusAccent = if (showIdlePlaceholder) ElectricCyan else category.color
    val trackChannelColor = if (dark) Color(0x45182844) else Color(0x66BBD0E6)
    val tickLineColor = if (dark) Color(0x70BFD2EA) else Color(0x7A324861)
    val tickTextColor = if (dark) Color(0xCCAFC2DA) else Color(0xDD324861)
    val jewelRimColor = if (dark) NativeLiquidGlassTokens.DarkBackdropBase else Color.White

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRimPad = 14.dp.toPx()
                    val strokeW = 12.dp.toPx()
                    val radius = (size.minDimension / 2f) - outerRimPad - (strokeW / 2f)
                    val arcTopLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)
                    val arcStroke = Stroke(width = strokeW, cap = StrokeCap.Round)
                    val haloStroke = Stroke(width = 1.6.dp.toPx())

                    val sweepBrush = Brush.sweepGradient(
                        0.00f to LevelOrange,
                        0.14f to LevelRed,
                        0.36f to SonicTeal,
                        0.52f to ElectricCyan,
                        0.66f to LevelGreen,
                        0.80f to LevelYellow,
                        0.92f to LevelAmber,
                        1.00f to LevelOrange,
                        center = center
                    )

                    val tickPaint = Paint().apply {
                        color = tickTextColor.toArgb()
                        textSize = 8.5f.sp.toPx()
                        textAlign = Paint.Align.CENTER
                        isAntiAlias = true
                    }

                    val ticks = List(7) { idx ->
                        val stepDb = idx * 20
                        val frac = stepDb / maxDbScale
                        val angleRad = Math.toRadians((startAngle + sweepTotal * frac).toDouble())
                        val rInner = radius - strokeW / 2f - 5.dp.toPx()
                        val rOuter = radius - strokeW / 2f - 11.dp.toPx()
                        val rLabel = radius - strokeW / 2f - 20.dp.toPx()
                        val cosA = cos(angleRad).toFloat()
                        val sinA = sin(angleRad).toFloat()
                        NativeGaugeTick(
                            label = stepDb.toString(),
                            start = Offset(center.x + rInner * cosA, center.y + rInner * sinA),
                            end = Offset(center.x + rOuter * cosA, center.y + rOuter * sinA),
                            labelPos = Offset(center.x + rLabel * cosA, center.y + rLabel * sinA + 3.dp.toPx())
                        )
                    }

                    val markerHaloR = 11.dp.toPx()
                    val markerBeadR = 5.8.dp.toPx()

                    onDrawBehind {
                        val current = animatedDbProvider()
                        val frac = ((current - minDbScale) / (maxDbScale - minDbScale)).coerceIn(0f, 1f)
                        val curSweep = sweepTotal * frac

                        // Inner optical contrast ring
                        drawCircle(
                            color = statusAccent.copy(alpha = if (dark) 0.16f else 0.14f),
                            radius = radius + strokeW * 0.72f,
                            center = center,
                            style = haloStroke
                        )

                        drawArc(
                            color = trackChannelColor,
                            startAngle = startAngle,
                            sweepAngle = sweepTotal,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = arcStroke
                        )
                        if (curSweep > 1f) {
                            drawArc(
                                brush = sweepBrush,
                                startAngle = startAngle,
                                sweepAngle = curSweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = arcStroke
                            )
                        }

                        for (tick in ticks) {
                            drawLine(
                                color = tickLineColor,
                                start = tick.start,
                                end = tick.end,
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                tick.label,
                                tick.labelPos.x,
                                tick.labelPos.y,
                                tickPaint
                            )
                        }

                        val tipRad = Math.toRadians((startAngle + curSweep).toDouble())
                        val markerPos = Offset(
                            center.x + radius * cos(tipRad).toFloat(),
                            center.y + radius * sin(tipRad).toFloat()
                        )
                        drawCircle(
                            color = statusAccent.copy(alpha = if (showIdlePlaceholder) 0.22f else 0.36f),
                            radius = markerHaloR,
                            center = markerPos
                        )
                        drawCircle(
                            color = jewelRimColor,
                            radius = markerBeadR + 1.4.dp.toPx(),
                            center = markerPos
                        )
                        drawCircle(
                            color = statusAccent,
                            radius = markerBeadR,
                            center = markerPos
                        )
                    }
                }
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 4.dp)
        ) {
            val readout = if (showIdlePlaceholder || displayIntTenth < 0) {
                "--"
            } else {
                String.format(Locale.US, "%.1f", displayIntTenth / 10f)
            }
            if (reducedMotion || showIdlePlaceholder) {
                Text(
                    text = readout,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1
                )
            } else {
                AnimatedContent(
                    targetState = readout,
                    transitionSpec = { fadeIn(tween(70)) togetherWith fadeOut(tween(55)) },
                    label = "nativeCrystalReadout"
                ) { txt ->
                    Text(
                        text = txt,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 1
                    )
                }
            }

            Text(
                text = if (showIdlePlaceholder) "-- dB • READY" else "dB SPL",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NativeLiquidGlassTokens.secondaryInk(dark)
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusAccent.copy(alpha = if (dark) 0.16f else 0.12f))
                    .border(0.9.dp, statusAccent.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 11.dp, vertical = 3.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(statusAccent, CircleShape)
                )
                Text(
                    text = if (showIdlePlaceholder) "STANDBY" else category.title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = statusAccent,
                    maxLines = 1
                )
            }
        }
    }
}

enum class NativeGlassProgressStyle { LinearPill, CircularRing }

/**
 * 11. Native Liquid Glass Progress Indicator (`REGULAR` track capsule + animated fill).
 */
@Composable
fun NativeLiquidGlassProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    indeterminate: Boolean = false,
    style: NativeGlassProgressStyle = NativeGlassProgressStyle.LinearPill,
    accentColor: Color = NativeLiquidGlassTokens.CyanAccent,
    centerContent: (@Composable BoxScope.() -> Unit)? = null
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "nativeGlassProgress"
    )
    val sweepOffset = if (indeterminate && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "nativeGlassSweep")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sweepFrac"
        )
        value
    } else {
        0f
    }

    val trackColor = if (dark) Color(0x33FFFFFF) else Color(0x220E243C)

    when (style) {
        NativeGlassProgressStyle.LinearPill -> {
            NativeLiquidGlassSurface(
                modifier = modifier
                    .fillMaxWidth()
                    .height(11.dp),
                preset = NativeLiquidGlassPreset.REGULAR,
                cornerRadius = NativeLiquidGlassTokens.PillCornerRadius,
                accentColor = accentColor,
                useLiveBackdrop = false,
                dark = dark,
                contentAlignment = Alignment.CenterStart
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val h = size.height
                    val radius = h / 2f
                    if (indeterminate) {
                        val segW = size.width * 0.34f
                        val startX = (size.width + segW) * sweepOffset - segW
                        val clampedStart = startX.coerceAtLeast(0f)
                        val clampedW = ((startX + segW).coerceAtMost(size.width) - clampedStart).coerceAtLeast(0f)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color.Transparent, accentColor, Color.Transparent),
                                startX = startX,
                                endX = startX + segW
                            ),
                            topLeft = Offset(clampedStart, 0f),
                            size = Size(clampedW, h),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    } else if (animatedProgress > 0f) {
                        val fillW = (size.width * animatedProgress).coerceAtLeast(h).coerceAtMost(size.width)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(OceanBlue, accentColor)),
                            size = Size(fillW, h),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
                }
            }
        }

        NativeGlassProgressStyle.CircularRing -> {
            Box(
                modifier = modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 5.5.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (indeterminate) {
                        drawArc(
                            color = accentColor,
                            startAngle = sweepOffset * 360f - 90f,
                            sweepAngle = 92f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    } else if (animatedProgress > 0f) {
                        drawArc(
                            color = accentColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                centerContent?.invoke(this)
            }
        }
    }
}
