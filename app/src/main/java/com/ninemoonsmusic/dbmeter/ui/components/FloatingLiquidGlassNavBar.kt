package com.ninemoonsmusic.dbmeter.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.glass.GlassBackdrop
import com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.glass.rememberPrefersReducedMotion
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen

private const val NavTransitionDurationMs = 180

/**
 * High-performance translucent Floating Liquid Glass Bottom Navigation Bar (`GlassNavigationBar`).
 *
 * Uses cached layered acrylic/glass gradients and draw-phase pill translation rather than
 * full-bar offscreen RenderEffect/AGSL passes, preventing dark-rect occlusion and frame drops.
 */
@Composable
fun GlassNavigationBar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") backdrop: GlassBackdrop? = null
) {
    val items = remember { Screen.bottomNavItems }
    val selectedIndex = remember(items, currentRoute) {
        items.indexOfFirst { it.route == currentRoute }.let { if (it >= 0) it else 0 }
    }

    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()

    val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, reducedMotion) {
        if (reducedMotion) {
            animatedIndex.snapTo(selectedIndex.toFloat())
        } else {
            animatedIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = tween(durationMillis = NavTransitionDurationMs, easing = FastOutSlowInEasing)
            )
        }
    }

    val density = LocalDensity.current
    val view = LocalView.current
    val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
    val horizontalInsetPx = with(density) { 4.dp.toPx() }
    val pillInsetPx = with(density) { 5.dp.toPx() }
    val dockShape = remember { RoundedCornerShape(50) }

    val selectedInk = GlassTokens.navItemSelectedInk(dark)
    val inactiveInk = GlassTokens.navItemInactiveInk(dark)

    Box(
        modifier = modifier
            .padding(horizontal = if (isCompactWidth) 10.dp else 16.dp, vertical = 8.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(GlassTokens.NavBarHeight)
            .shadow(
                elevation = if (dark) 14.dp else 10.dp,
                shape = dockShape,
                ambientColor = if (dark) Color(0x88020712) else Color(0x280F172A),
                spotColor = if (dark) Color(0xAA020712) else Color(0x330F172A)
            )
            .clip(dockShape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val capsuleCorner = CornerRadius(h / 2f, h / 2f)
                val rimStrokePx = 1.dp.toPx()
                val sheenH = (h * 0.44f).coerceAtLeast(1f)

                val bodyBrush = Brush.verticalGradient(
                    0.0f to GlassTokens.navDockTopColor(dark),
                    0.52f to GlassTokens.navDockMidColor(dark),
                    1.0f to GlassTokens.navDockBottomColor(dark)
                )

                val topSheenBrush = Brush.verticalGradient(
                    colors = listOf(
                        GlassTokens.navDockSheenTopColor(dark),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = sheenH
                )

                val subtleCyanGlint = Brush.radialGradient(
                    colors = listOf(
                        if (dark) Color(0x1E29D4FF) else Color(0x33FFFFFF),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.22f, h * 0.12f),
                    radius = w * 0.48f
                )

                val rimBrush = Brush.verticalGradient(
                    0.0f to GlassTokens.navDockRimTopColor(dark),
                    0.45f to GlassTokens.navDockRimMidColor(dark),
                    1.0f to GlassTokens.navDockRimBottomColor(dark)
                )

                val count = items.size.coerceAtLeast(1)
                val contentWidth = (w - horizontalInsetPx * 2f).coerceAtLeast(1f)
                val cellWidth = contentWidth / count
                val pillWidth = (cellWidth - pillInsetPx * 2f).coerceAtLeast(1f)
                val pillHeight = (h - pillInsetPx * 2f).coerceAtLeast(1f)
                val pillCorner = CornerRadius(pillHeight / 2f, pillHeight / 2f)

                val pillFillBrush = Brush.verticalGradient(
                    colors = listOf(
                        GlassTokens.navDockPillTopColor(dark),
                        GlassTokens.navDockPillBottomColor(dark)
                    ),
                    startY = 0f,
                    endY = pillHeight
                )

                val pillSheenBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (dark) 0.16f else 0.42f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = pillHeight * 0.5f
                )

                val pillRimBrush = Brush.verticalGradient(
                    colors = listOf(
                        GlassTokens.navDockPillBorderTop(dark),
                        GlassTokens.navDockPillBorderBottom(dark)
                    ),
                    startY = 0f,
                    endY = pillHeight
                )

                val pillStroke = Stroke(width = 1.dp.toPx())
                val outerStroke = Stroke(width = rimStrokePx)

                onDrawBehind {
                    // 1. Translucent Glass Base
                    drawRoundRect(
                        brush = bodyBrush,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = capsuleCorner
                    )
                    // 2. Restrained Top Reflection & Ambient Optical Sheen
                    drawRoundRect(
                        brush = subtleCyanGlint,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = capsuleCorner
                    )
                    drawRoundRect(
                        brush = topSheenBrush,
                        topLeft = Offset.Zero,
                        size = Size(w, sheenH),
                        cornerRadius = capsuleCorner
                    )

                    // 3. Draw-Phase Sliding Selection Indicator (zero recomposition/allocations)
                    val pillLeft = horizontalInsetPx + animatedIndex.value * cellWidth + pillInsetPx
                    translate(left = pillLeft, top = pillInsetPx) {
                        val pillSize = Size(pillWidth, pillHeight)
                        drawRoundRect(
                            brush = pillFillBrush,
                            topLeft = Offset.Zero,
                            size = pillSize,
                            cornerRadius = pillCorner
                        )
                        drawRoundRect(
                            brush = pillSheenBrush,
                            topLeft = Offset.Zero,
                            size = Size(pillWidth, pillHeight * 0.5f),
                            cornerRadius = pillCorner
                        )
                        drawRoundRect(
                            brush = pillRimBrush,
                            topLeft = Offset.Zero,
                            size = pillSize,
                            cornerRadius = pillCorner,
                            style = pillStroke
                        )
                    }

                    // 4. Crisp Glass Rim Hairline
                    val halfStroke = rimStrokePx / 2f
                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = Size((w - rimStrokePx).coerceAtLeast(1f), (h - rimStrokePx).coerceAtLeast(1f)),
                        cornerRadius = capsuleCorner,
                        style = outerStroke
                    )
                }
            }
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
                    NavBarDestinationItem(
                        screen = screen,
                        isSelected = isSelected,
                        selectedInk = selectedInk,
                        inactiveInk = inactiveInk,
                        isCompactWidth = isCompactWidth,
                        reducedMotion = reducedMotion,
                        onClick = {
                            if (!isSelected) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            onNavigate(screen)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavBarDestinationItem(
    screen: Screen,
    isSelected: Boolean,
    selectedInk: Color,
    inactiveInk: Color,
    isCompactWidth: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tintColor by animateColorAsState(
        targetValue = if (isSelected) selectedInk else inactiveInk,
        animationSpec = tween(durationMillis = NavTransitionDurationMs, easing = FastOutSlowInEasing),
        label = "navItemTint"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected && !reducedMotion) 1.06f else 1.0f,
        animationSpec = tween(durationMillis = NavTransitionDurationMs, easing = FastOutSlowInEasing),
        label = "navItemScale"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = screen.title
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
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
                modifier = Modifier
                    .size(if (isCompactWidth) 19.dp else 21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
                tint = tintColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = screen.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = if (isCompactWidth) 9.5.sp else 10.5.sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                color = tintColor
            )
        }
    }
}

@Composable
fun FloatingLiquidGlassNavBar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null
) {
    GlassNavigationBar(
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        modifier = modifier,
        backdrop = backdrop
    )
}
