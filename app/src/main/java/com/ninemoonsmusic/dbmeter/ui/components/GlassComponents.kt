package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.glass.*
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.OceanBlue
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Unified compose-glass Component System for dB Meter – Sound Level (v1.2.6 Beta).
 *
 * All components share the hardware-accelerated compose-glass AGSL shader pipeline (API 33+),
 * RenderEffect frosted blur fallback (API 31–32), and translucent multi-pass glass fallback (API 24–30),
 * ensuring zero rectangular rendering artifacts and consistent theme fidelity.
 */

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassTokens.CardRadius,
    accentColor: Color? = null,
    backdrop: GlassBackdrop? = null,
    dark: Boolean = isAppDarkTheme(),
    engravedInk: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val material = remember(accentColor, dark) {
        if (accentColor != null) GlassMaterial.accent(accentColor, dark)
        else GlassMaterial.frosted(dark)
    }

    GlassSurface(
        modifier = modifier,
        backdrop = backdrop,
        material = material,
        cornerRadius = cornerRadius,
        dark = dark,
        accentColor = accentColor,
        engravedInk = engravedInk,
        content = content
    )
}

/**
 * Restrained Liquid Glass Statistics Card (MIN, AVG, MAX) with zero offscreen FBO overhead.
 */
@Composable
fun GlassStatCard(
    label: String,
    value: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null
) {
    val dark = isAppDarkTheme()
    val material = remember(accentColor, dark) { GlassMaterial.restrained(dark, accentColor) }

    GlassSurface(
        modifier = modifier,
        backdrop = backdrop,
        material = material,
        cornerRadius = 18.dp,
        lamp = null,
        dark = dark,
        accentColor = accentColor,
        lampInk = accentColor,
        engravedInk = false
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp, horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = accentColor
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (value <= 0.0f) "--" else String.format(Locale.US, "%.1f", value),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "dB",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Interactive Liquid Glass Action Button backed by compose-glass AGSL lighting.
 * Primary buttons fill internally via the shader `selection` plate light rather than opaque gradient strips.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    accentColor: Color = ElectricCyan,
    cornerRadius: Dp = GlassTokens.ButtonRadius,
    backdrop: GlassBackdrop? = null,
    content: @Composable RowScope.() -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) 0.96f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 460f
        ),
        label = "glassButtonScale"
    )

    val material = remember(isPrimary, dark) {
        if (isPrimary) GlassMaterial.clear(dark) else GlassMaterial.restrained(dark)
    }

    val effectiveSelectionColor = if (accentColor == ElectricCyan) {
        if (dark) GlassTokens.DarkSelectionFill else GlassTokens.LightSelectionFill
    } else {
        accentColor
    }

    val density = LocalDensity.current
    val insetPx = with(density) { 2.dp.toPx() }

    GlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        backdrop = backdrop,
        material = material,
        cornerRadius = cornerRadius,
        lamp = null,
        dark = dark,
        accentColor = if (isPrimary) accentColor else null,
        lampInk = if (isPrimary) Color.White else MaterialTheme.colorScheme.onSurface,
        engravedInk = false,
        lighting = { size ->
            if (isPrimary) {
                selection = Rect(
                    insetPx,
                    insetPx,
                    (size.width - insetPx).coerceAtLeast(insetPx + 1f),
                    (size.height - insetPx).coerceAtLeast(insetPx + 1f)
                )
                selectionOn = if (enabled) (if (isPressed) 1.0f else 0.90f) else 0.30f
                selectionColor = effectiveSelectionColor
                selectionInk = Color.White
            } else {
                selectionOn = if (isPressed && enabled) 0.30f else 0f
                selection = Rect(0f, 0f, size.width, size.height)
                selectionColor = accentColor
            }
        }
    ) {
        val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompactWidth) 8.dp else 12.dp, vertical = 8.dp)
        ) {
            content()
        }
    }
}

/**
 * Compact Squircle Glass Icon Button for Reset, Save, and Edit actions.
 */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    cornerRadius: Dp = GlassTokens.ButtonRadius,
    backdrop: GlassBackdrop? = null,
    content: @Composable () -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) 0.93f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 460f
        ),
        label = "glassIconButtonScale"
    )

    val material = remember(dark) { GlassMaterial.clear(dark) }

    GlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        backdrop = backdrop,
        material = material,
        cornerRadius = cornerRadius,
        lamp = null,
        dark = dark,
        accentColor = if (enabled) accentColor else null,
        engravedInk = false,
        lighting = { size ->
            if (isPressed && enabled) {
                selection = Rect(2f, 2f, size.width - 2f, size.height - 2f)
                selectionOn = 0.38f
                selectionColor = accentColor
            }
        }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Liquid Glass Segmented Control with integrated sliding shader selection droplet & engraved labels.
 */
@Composable
fun <T> GlassSegmentedControl(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null,
    itemLabel: (T) -> String
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val selectedIndex = items.indexOf(selectedItem).coerceAtLeast(0)
    val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex, reducedMotion) {
        if (reducedMotion) {
            animatedIndex.snapTo(selectedIndex.toFloat())
        } else {
            animatedIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 190)
            )
        }
    }

    val material = remember(dark) { GlassMaterial.clear(dark) }
    val density = LocalDensity.current
    val insetPx = with(density) { 4.dp.toPx() }
    val selectionAccent = if (dark) GlassTokens.DarkSelectionFill else GlassTokens.LightSelectionFill
    val unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    GlassSurface(
        modifier = modifier.height(GlassTokens.ControlHeight),
        backdrop = backdrop,
        material = material,
        cornerRadius = GlassTokens.ButtonRadius,
        lamp = null,
        dark = dark,
        engravedInk = false,
        lighting = { size ->
            val count = items.size.coerceAtLeast(1)
            val cellWidth = size.width / count
            val travelDelta = abs(animatedIndex.value - selectedIndex).coerceIn(0f, 1f)
            val stretch = cellWidth * 0.06f * travelDelta
            val rawLeft = animatedIndex.value * cellWidth + insetPx - stretch * 0.5f
            val rawRight = (animatedIndex.value + 1f) * cellWidth - insetPx + stretch * 0.5f
            selection = Rect(
                left = rawLeft.coerceAtLeast(insetPx),
                top = insetPx,
                right = rawRight.coerceAtMost(size.width - insetPx),
                bottom = size.height - insetPx
            )
            selectionOn = 0.90f
            selectionColor = selectionAccent
            selectionInk = Color.White
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item == selectedItem
                val itemInteraction = remember(item) { MutableInteractionSource() }
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else unselectedTextColor,
                    label = "segTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = itemInteraction,
                            indication = null
                        ) { onItemSelected(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = itemLabel(item),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        maxLines = 1,
                        color = textColor
                    )
                }
            }
        }
    }
}

/**
 * Refractive Liquid Glass Slider.
 *
 * Uses a self-contained local [GlassBackdrop] on the track groove + cyan progress fill bar
 * and renders a draggable optical [GlassMaterial.lens] droplet thumb as a sibling on top,
 * creating genuine optical magnification and refraction over the track and notch ticks.
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    accentColor: Color = ElectricCyan,
    showCenterTick: Boolean = false
) {
    val dark = isAppDarkTheme()
    val start = valueRange.start
    val end = valueRange.endInclusive
    val span = (end - start).coerceAtLeast(1e-5f)
    val fraction = ((value - start) / span).coerceIn(0f, 1f)

    val trackBackdrop = rememberGlassBackdrop()
    val lamp = rememberGlassLamp()
    val lensMaterial = remember(dark) { GlassMaterial.lens(dark) }

    val thumbWidth = 38.dp
    val thumbHeight = 24.dp
    val density = LocalDensity.current
    val thumbWidthPx = with(density) { thumbWidth.toPx() }
    val halfThumbPx = thumbWidthPx / 2f

    fun snapValue(rawFraction: Float): Float {
        val clamped = rawFraction.coerceIn(0f, 1f)
        val snappedFraction = if (steps > 0) {
            val intervals = steps + 1
            (clamped * intervals).roundToInt().toFloat() / intervals
        } else {
            clamped
        }
        return start + snappedFraction * span
    }

    val trackBaseColor = if (dark) Color(0xFF1A2535) else Color(0xFFDCE6F2)
    val tickColor = if (dark) Color(0x55FFFFFF) else Color(0x550F172A)

    BoxWithConstraints(
        modifier = modifier
            .height(38.dp)
            .pointerInput(start, end, steps) {
                detectTapGestures { offset ->
                    val usable = (size.width - thumbWidthPx).coerceAtLeast(1f)
                    val f = (offset.x - halfThumbPx) / usable
                    onValueChange(snapValue(f))
                }
            }
            .pointerInput(start, end, steps) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val usable = (size.width - thumbWidthPx).coerceAtLeast(1f)
                    val f = (change.position.x - halfThumbPx) / usable
                    onValueChange(snapValue(f))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val usableWidthPx = (totalWidthPx - thumbWidthPx).coerceAtLeast(1f)
        val thumbOffsetX = (usableWidthPx * fraction).roundToInt()

        // Recorded Track Layer (under the refractive lens droplet thumb)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdrop(trackBackdrop)
        ) {
            val trackH = 8.dp.toPx()
            val trackY = (size.height - trackH) / 2f
            val corner = CornerRadius(trackH / 2f)
            val usableW = (size.width - thumbWidthPx).coerceAtLeast(1f)
            val fillX = halfThumbPx + usableW * fraction

            // Frosted groove background
            drawRoundRect(
                color = trackBaseColor,
                topLeft = Offset(halfThumbPx, trackY),
                size = Size(usableW, trackH),
                cornerRadius = corner
            )

            // Active luminous acoustic fill bar
            if (showCenterTick) {
                val centerX = halfThumbPx + usableW * 0.5f
                val left = minOf(centerX, fillX)
                val right = maxOf(centerX, fillX)
                if (right - left > 1f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(OceanBlue, accentColor),
                            startX = left,
                            endX = right
                        ),
                        topLeft = Offset(left, trackY),
                        size = Size(right - left, trackH),
                        cornerRadius = corner
                    )
                }
                // Center zero mark (visible & magnified under thumb)
                drawLine(
                    color = tickColor,
                    start = Offset(centerX, trackY - 4.dp.toPx()),
                    end = Offset(centerX, trackY + trackH + 4.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
            } else {
                val width = (fillX - halfThumbPx).coerceAtLeast(0f)
                if (width > 1f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(OceanBlue, accentColor),
                            startX = halfThumbPx,
                            endX = fillX
                        ),
                        topLeft = Offset(halfThumbPx, trackY),
                        size = Size(width, trackH),
                        cornerRadius = corner
                    )
                }
            }
        }

        // Sibling Optical Lens Droplet Thumb (samples trackBackdrop directly for live magnification)
        GlassSurface(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX, 0) }
                .size(thumbWidth, thumbHeight)
                .glassLampFollowsFinger(lamp),
            backdrop = trackBackdrop,
            material = lensMaterial,
            cornerRadius = null,
            lamp = lamp,
            dark = dark,
            accentColor = accentColor,
            engravedInk = false,
            lighting = { s ->
                selection = Rect(3f, 3f, s.width - 3f, s.height - 3f)
                selectionOn = 0.22f
                selectionColor = accentColor
            }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 10.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.85f), CircleShape)
            )
        }
    }
}

/**
 * Organic Liquid Glass Switch with internal shader glow and sliding crystal thumb.
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    backdrop: GlassBackdrop? = null
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val animatedOffset by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
        label = "glassSwitchToggle"
    )
    val effectiveOffset = if (reducedMotion) (if (checked) 1f else 0f) else animatedOffset

    val interactionSource = remember { MutableInteractionSource() }
    val material = remember(dark) { GlassMaterial.clear(dark) }

    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbSize = 22.dp
    val maxOffset = 22.dp

    GlassSurface(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) { onCheckedChange(!checked) },
        backdrop = backdrop,
        material = material,
        cornerRadius = null,
        lamp = null,
        dark = dark,
        accentColor = if (checked) accentColor else null,
        engravedInk = false,
        lighting = { size ->
            selection = Rect(2f, 2f, size.width - 2f, size.height - 2f)
            selectionOn = effectiveOffset * 0.85f
            selectionColor = if (accentColor == ElectricCyan) {
                if (dark) GlassTokens.DarkSelectionFill else GlassTokens.LightSelectionFill
            } else accentColor
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = maxOffset * effectiveOffset)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = if (checked) {
                                listOf(Color.White, Color(0xFFD6F9FF))
                            } else if (dark) {
                                listOf(Color(0xFFE4ECF7), Color(0xFFA0B0C8))
                            } else {
                                listOf(Color.White, Color(0xFFD7E1ED))
                            }
                        ),
                        CircleShape
                    )
                    .border(1.dp, Color(0xAAFFFFFF), CircleShape)
            )
        }
    }
}

/**
 * Floating Circular Liquid Glass Lens Surface (`GlassMaterial.lens`) for optical dial gauges.
 */
@Composable
fun GlassGaugeSurface(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    backdrop: GlassBackdrop? = LocalAmbientGlassBackdrop.current,
    dark: Boolean = isAppDarkTheme(),
    lamp: GlassLamp = rememberGlassLamp(),
    lighting: (GlassLighting.(Size) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val lensMaterial = remember(dark) { GlassMaterial.lens(dark) }
    GlassSurface(
        modifier = modifier.glassLampFollowsFinger(lamp),
        backdrop = backdrop,
        material = lensMaterial,
        cornerRadius = null,
        lamp = lamp,
        dark = dark,
        accentColor = accentColor,
        engravedInk = false,
        lighting = lighting,
        content = content
    )
}

@Composable
fun GlassNavigationDock(
    currentRoute: String,
    onNavigate: (com.ninemoonsmusic.dbmeter.ui.navigation.Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassNavigationBar(
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        modifier = modifier
    )
}

/**
 * Unified Liquid Glass modal dialog container backed by shared [GlassTokens].
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        GlassCard(
            modifier = modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp),
            cornerRadius = GlassTokens.DialogRadius,
            accentColor = accentColor,
            backdrop = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                content = content
            )
        }
    }
}

/**
 * Unified Liquid Glass modal bottom sheet container backed by shared [GlassTokens].
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isAppDarkTheme()
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        containerColor = Color.Transparent,
        scrimColor = GlassTokens.dialogScrimColor(dark),
        dragHandle = null
    ) {
        GlassCard(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            cornerRadius = GlassTokens.BottomSheetRadius,
            accentColor = accentColor,
            backdrop = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                content = content
            )
        }
    }
}
