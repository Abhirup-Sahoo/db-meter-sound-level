package com.ninemoonsmusic.dbmeter.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninemoonsmusic.dbmeter.ui.glass.*
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import kotlin.math.abs

/**
 * Floating Continuous Liquid Glass Pill Navigation Bar.
 *
 * Implements genuine compose-glass rendering:
 * - Samples the live scrolling page backdrop ([backdrop]) via GPU AGSL refraction (API 33+)
 * - Continuous rounded capsule (`cornerRadius = null`) with curved rim dispersion & TiltKeyLight
 * - Traveling water-drop selection glow integrated directly inside the glass shader (`selection`)
 * - Interactive finger lamp glow (`glassLampFollowsFinger`) without intercepting tab taps
 * - Engraved icons and labels that illuminate smoothly inside the selection droplet
 */
@Composable
fun FloatingLiquidGlassNavBar(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = LocalAmbientGlassBackdrop.current
) {
    val items = Screen.bottomNavItems
    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.let { if (it >= 0) it else 0 }

    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val roomLight = LocalTiltKeyLight.current
    val lamp = rememberGlassLamp()

    val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, reducedMotion) {
        if (reducedMotion) {
            animatedIndex.snapTo(selectedIndex.toFloat())
        } else {
            animatedIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 340f
                )
            )
        }
    }

    val density = LocalDensity.current
    val view = LocalView.current
    val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
    val insetPx = with(density) { 5.dp.toPx() }
    val dockMaterial = remember(dark) { GlassMaterial.liquid(dark) }
    val selectionAccent = if (dark) ElectricCyan else Color(0xFF0092A8)
    val baseInk = MaterialTheme.colorScheme.onSurfaceVariant
    val activeEngravedInk = Color.White

    GlassSurface(
        modifier = modifier
            .padding(horizontal = if (isCompactWidth) 10.dp else 16.dp, vertical = 10.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(66.dp)
            .glassLampFollowsFinger(lamp),
        backdrop = backdrop,
        material = dockMaterial,
        cornerRadius = null, // Full continuous liquid capsule
        lamp = lamp,
        dark = dark,
        lampInk = if (dark) ElectricCyan else Color(0xFF007A8A),
        engravedInk = true,
        lighting = { size ->
            keyLight = roomLight()
            val count = items.size.coerceAtLeast(1)
            val cellWidth = size.width / count
            val travelDelta = abs(animatedIndex.value - selectedIndex).coerceIn(0f, 1f)
            val stretchPx = cellWidth * 0.08f * travelDelta
            val rawLeft = animatedIndex.value * cellWidth + insetPx - stretchPx * 0.5f
            val rawRight = (animatedIndex.value + 1f) * cellWidth - insetPx + stretchPx * 0.5f
            selection = Rect(
                left = rawLeft.coerceAtLeast(insetPx),
                top = insetPx,
                right = rawRight.coerceAtMost(size.width - insetPx),
                bottom = size.height - insetPx
            )
            selectionOn = 0.90f
            selectionColor = selectionAccent
            selectionInk = activeEngravedInk
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { screen ->
                val isSelected = screen.route == currentRoute
                val interactionSource = remember { MutableInteractionSource() }
                val tintColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else baseInk.copy(alpha = 0.85f),
                    label = "navItemInkColor"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = interactionSource,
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
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = screen.icon,
                            contentDescription = screen.title,
                            modifier = Modifier.size(if (isCompactWidth) 20.dp else 22.dp),
                            tint = tintColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = screen.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = if (isCompactWidth) 9.sp else 10.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            color = tintColor
                        )
                    }
                }
            }
        }
    }
}
