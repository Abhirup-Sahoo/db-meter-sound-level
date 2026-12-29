package com.ninemoonsmusic.dbmeter.ui.glass

import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelAmber
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.LevelRed
import com.ninemoonsmusic.dbmeter.ui.theme.LevelYellow
import com.ninemoonsmusic.dbmeter.ui.theme.SonicTeal
import io.github.angelomarzocchi.glass.GlassBackdrop
import io.github.angelomarzocchi.glass.GlassLighting
import io.github.angelomarzocchi.glass.GlassLamp
import io.github.angelomarzocchi.glass.GlassMaterial
import io.github.angelomarzocchi.glass.GlassQuality
import io.github.angelomarzocchi.glass.GlassStretch
import io.github.angelomarzocchi.glass.GlassStretchAxes
import io.github.angelomarzocchi.glass.GlassSurface
import io.github.angelomarzocchi.glass.glassLampFollowsFinger
import io.github.angelomarzocchi.glass.glassShaderError
import io.github.angelomarzocchi.glass.rememberGlassLamp
import io.github.angelomarzocchi.glass.rememberGlassQuality
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

enum class AppGlassPreset { REGULAR, CLEAR, CRYSTAL, LIQUID, MATTE, LENS }
enum class AppGlassProgressStyle { LinearPill, CircularRing }

data class AppGlassTabItem<T>(val id: T, val label: String, val icon: ImageVector? = null)

/** Shared geometry, motion, and ink values for the unified compose-glass 2.4.0 design system. */
object AppGlassTokens {
    val HeroCornerRadius = 28.dp
    val CardCornerRadius = 22.dp
    val ControlCornerRadius = 18.dp
    val PillCornerRadius = 999.dp
    val DialogCornerRadius = 28.dp
    val HeroRadius = 24.dp
    val ExpressiveHeroRadius = 26.dp
    val CapsuleRadius = 26.dp
    val SurfaceRadius get() = CardCornerRadius
    val SearchFieldHeight = 48.dp
    val TopBarHeight = 56.dp
    val NavBarHeight = 64.dp
    val DialogRadius get() = DialogCornerRadius
    val BottomSheetRadius = 28.dp
    val ControlHeight = 48.dp
    val HairlineWidth = 1.dp
    val FocusBorderWidth = 1.35.dp
    val NavDockHeight = 64.dp
    val TabBarHeight = 48.dp
    const val MotionFastMs = 150
    const val MotionMediumMs = 220
    const val HoldToDeleteDurationMs = 750L
    const val CopyFeedbackDurationMs = 1500L
    const val SaveFeedbackDurationMs = 1600L
    const val SearchDebounceMs = 180L
    const val DropletSpringDamping = 0.72f
    const val DropletSpringStiffness = 420f
    const val PressSpringDamping = 0.64f
    const val PressSpringStiffness = 540f
    const val DialogSpringDamping = 0.78f
    const val DialogSpringStiffness = 380f
    const val DefaultPressScale = 0.962f
    const val IconPressScale = 0.925f
    const val ExpressiveDamping = 0.76f
    const val ExpressiveStiffness = 380f
    const val EntranceStaggerStepMs = 38L
    val DarkBackdropBase = Color(0xFF04070E)
    val LightBackdropBase = Color(0xFFEDF3FA)
    val CyanAccent = Color(0xFF00D9EC)
    val TealAccent = Color(0xFF14B8AD)
    val VioletAccent = Color(0xFF7B68EE)
    val LightCyanAccent = Color(0xFF007A8C)
    val DarkAccentPrimary = Color(0xFF00D9EC)
    val DarkSelectionFill = Color(0x6638DCEC)
    val LightAccentPrimary = Color(0xFF007A8C)
    val LightSelectionFill = Color(0x4439C8D8)
    val DarkSuccess = Color(0xFF2ED573)
    val LightSuccess = Color(0xFF14804A)
    val DarkWarningRed = Color(0xFFFF5A5F)
    val LightWarningRed = Color(0xFFC62828)
    val DarkTextPrimary = Color(0xFFF3F7FD)
    val DarkTextMuted = Color(0xFFC2C3D0)
    val LightTextPrimary = Color(0xFF0E1B2A)
    val LightTextMuted = Color(0xFF3D5068)
    val DarkLiquidTop = Color(0x6B18263B)
    val DarkLiquidMid = Color(0x52101B2B)
    val DarkLiquidBottom = Color(0x8A0A111D)
    val DarkSmokedBottom = Color(0xB3090E18)
    val DarkBorderTop = Color(0x78FFFFFF)
    val DarkBorderBottom = Color(0x14FFFFFF)
    val LightBorderTop = Color(0xEDFFFFFF)
    val LightBorderBottom = Color(0x2E122C46)
    const val DarkShadowAlpha = 0.34f
    const val LightShadowAlpha = 0.11f
    val CardRadius get() = CardCornerRadius
    val ButtonRadius get() = ControlCornerRadius
    val CompactRadius get() = 14.dp
    fun primaryInk(dark: Boolean) = if (dark) Color(0xFFF5F8FE) else Color(0xFF0B1626)
    fun secondaryInk(dark: Boolean) = if (dark) Color(0xFFAAB9CF) else Color(0xFF42546B)
    fun activeTabInk(dark: Boolean) = if (dark) Color(0xFFF7FCFF) else Color(0xFF006474)
    fun dialogScrim(dark: Boolean) = if (dark) Color(0xAC030710) else Color(0x660F1D32)
    val DarkTealPrimary get() = DarkAccentPrimary
    val DarkTealSecondary get() = DarkSelectionFill
    val LightTealPrimary get() = LightAccentPrimary
    val LightTealSecondary get() = LightSelectionFill
    val MotionQuickMs get() = MotionFastMs
}

internal fun appGlassMaterialFor(preset: AppGlassPreset, dark: Boolean): GlassMaterial = when (preset) {
    AppGlassPreset.REGULAR -> GlassMaterial.liquid(dark, finish = 0.24f).copy(
        bevel = 20.dp,
        refraction = 8.dp,
        falloff = 2.15f,
        dispersion = 0.032f,
        frost = 12.dp,
        tint = if (dark) Color(0xFF0F1E34) else Color(0xFFF3F8FF),
        tintAmount = if (dark) 0.26f else 0.28f,
        edge = 0.07f,
        rim = if (dark) 0.16f else 0.20f,
        specular = 0.14f,
        hairline = if (dark) 0.44f else 0.56f,
        farHairline = if (dark) 0.18f else 0.24f,
        hairlineWidth = 0.80.dp,
        hairlineFocus = 2.25f,
        saturation = 1.32f,
        rimGlow = if (dark) 0.11f else 0.13f,
        shadow = if (dark) 0.24f else 0.09f,
        selectionSpill = 0.12f
    )
    AppGlassPreset.CLEAR -> GlassMaterial.clear(dark).copy(
        bevel = 18.dp,
        refraction = 9.dp,
        falloff = 1.95f,
        dispersion = 0.038f,
        frost = 3.5.dp,
        tint = if (dark) Color(0xFF0C182B) else Color(0xFFF5F9FF),
        tintAmount = if (dark) 0.24f else 0.20f,
        edge = 0.10f,
        rim = if (dark) 0.18f else 0.26f,
        specular = 0.18f,
        hairline = if (dark) 0.48f else 0.62f,
        farHairline = if (dark) 0.22f else 0.30f,
        hairlineWidth = 0.85.dp,
        hairlineFocus = 2.15f,
        saturation = 1.34f,
        rimGlow = if (dark) 0.11f else 0.15f
    )
    // Primary floating optical glass (dock, top bar, tabs, primary controls).
    // Note: refraction * falloff = 11.5 * 1.95 = 22.425 < bevel (24) so edges never fold over.
    AppGlassPreset.LIQUID -> GlassMaterial.liquid(dark, finish = 0.11f).copy(
        bevel = 24.dp,
        refraction = 11.5.dp,
        falloff = 1.95f,
        dispersion = 0.048f,
        frost = 2.8.dp,
        tint = if (dark) Color(0xFF091322) else Color(0xFFF2F8FF),
        tintAmount = if (dark) 0.20f else 0.14f,
        edge = 0f,
        rim = 0f,
        specular = 0.08f,
        hairline = if (dark) 0.68f else 0.78f,
        farHairline = if (dark) 0.30f else 0.40f,
        hairlineWidth = 0.85.dp,
        hairlineFocus = 2.35f,
        saturation = 1.36f,
        rimGlow = if (dark) 0.16f else 0.20f,
        shadow = if (dark) 0.36f else 0.12f,
        selectionSpill = 0f
    )
    AppGlassPreset.MATTE -> GlassMaterial.liquid(dark, finish = 0.42f).copy(
        bevel = 14.dp,
        refraction = 5.dp,
        falloff = 2.2f,
        dispersion = 0.016f,
        frost = 16.dp,
        tint = if (dark) Color(0xFF0F1B2E) else Color(0xFFF4F8FE),
        tintAmount = if (dark) 0.42f else 0.44f,
        edge = 0.06f,
        rim = if (dark) 0.14f else 0.18f,
        specular = 0.10f,
        hairline = if (dark) 0.52f else 0.62f,
        farHairline = if (dark) 0.24f else 0.32f,
        hairlineWidth = 0.85.dp,
        hairlineFocus = 1.9f,
        saturation = 1.22f,
        rimGlow = if (dark) 0.09f else 0.10f,
        shadow = if (dark) 0.20f else 0.07f
    )
    AppGlassPreset.CRYSTAL -> GlassMaterial.liquid(dark, finish = 0.06f).copy(
        bevel = 20.dp,
        refraction = 10.dp,
        falloff = 1.9f,
        dispersion = 0.04f,
        frost = 1.dp,
        tint = if (dark) Color(0xFF0B1526) else Color(0xFFF4F9FF),
        tintAmount = if (dark) 0.22f else 0.14f,
        hairline = if (dark) 0.82f else 0.90f,
        farHairline = if (dark) 0.48f else 0.52f,
        hairlineWidth = 1.dp,
        hairlineFocus = 2.4f,
        saturation = 1.36f,
        rimGlow = if (dark) 0.16f else 0.20f
    )
    AppGlassPreset.LENS -> GlassMaterial.lens(dark).copy(
        bevel = 18.dp,
        refraction = 12.dp,
        falloff = 1.45f,
        dispersion = 0.055f,
        frost = 2.5.dp,
        tint = if (dark) Color(0xFF0D182A) else Color(0xFFF4F9FF),
        tintAmount = if (dark) 0.44f else 0.34f,
        edge = 0.08f,
        rim = if (dark) 0.32f else 0.45f,
        specular = 0.28f,
        hairline = if (dark) 0.72f else 0.84f,
        farHairline = if (dark) 0.40f else 0.46f,
        hairlineWidth = 1.dp,
        hairlineFocus = 2.0f,
        saturation = 1.28f,
        rimGlow = if (dark) 0.12f else 0.16f
    )
}

private val HorizontalControlStretch = GlassStretch(
    axes = GlassStretchAxes.Horizontal,
    inside = 3.dp,
    most = 8.dp,
    narrowing = 0.06f
)

@Composable
fun AppGlassSurface(
    modifier: Modifier = Modifier,
    preset: AppGlassPreset = AppGlassPreset.REGULAR,
    cornerRadius: Dp = AppGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    backdrop: GlassBackdrop? = LocalAmbientGlassBackdrop.current,
    useLiveBackdrop: Boolean = true,
    elevation: Dp = 0.dp,
    dark: Boolean = isAppDarkTheme(),
    lamp: GlassLamp? = null,
    lampInk: Color = Color.Unspecified,
    stretch: GlassStretch? = null,
    lighting: GlassLighting.(Size) -> Unit = {},
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val base = appGlassMaterialFor(preset, dark)
    val blendedTint = if (accentColor != null) {
        lerp(base.tint, accentColor, if (dark) 0.22f else 0.14f)
    } else {
        base.tint
    }
    val material = base.copy(
        tint = blendedTint,
        shadow = maxOf(base.shadow, if (elevation > 0.dp) (if (dark) 0.22f else 0.10f) else 0f)
    )
    val shape = if (cornerRadius >= 500.dp) CircleShape else RoundedCornerShape(cornerRadius)
    val roomLight = appGlassKeyLight()
    val resolvedLampInk = if (lampInk != Color.Unspecified) {
        lampInk
    } else if (accentColor != null) {
        accentColor
    } else {
        if (dark) AppGlassTokens.CyanAccent else AppGlassTokens.LightCyanAccent
    }

    if (backdrop != null && useLiveBackdrop) {
        GlassSurface(
            backdrop = backdrop,
            material = material,
            modifier = if (elevation > 0.dp) modifier.shadow(elevation, shape) else modifier,
            cornerRadius = if (cornerRadius >= 500.dp) null else cornerRadius,
            lamp = lamp,
            dark = dark,
            lampInk = resolvedLampInk,
            stretch = stretch,
            lighting = { size ->
                keyLight = roomLight()
                lighting(size)
            },
            content = {
                Box(
                    modifier = Modifier.align(contentAlignment),
                    contentAlignment = contentAlignment,
                    content = content
                )
            }
        )
    } else {
        val fallbackTop = if (dark) {
            lerp(Color(0xFF13243B), accentColor ?: Color(0xFF13243B), 0.14f).copy(alpha = 0.80f)
        } else {
            lerp(Color(0xFFFFFFFF), accentColor ?: Color(0xFFFFFFFF), 0.05f).copy(alpha = 0.88f)
        }
        val fallbackBottom = if (dark) {
            lerp(Color(0xFF0A1221), accentColor ?: Color(0xFF0A1221), 0.10f).copy(alpha = 0.86f)
        } else {
            lerp(Color(0xFFECF3FC), accentColor ?: Color(0xFFECF3FC), 0.07f).copy(alpha = 0.92f)
        }
        val borderBrush = Brush.verticalGradient(
            if (dark) {
                listOf(Color(0x8CD8ECFF), Color(0x2EFFFFFF), Color(0x4586B2E6))
            } else {
                listOf(Color(0xF5FFFFFF), Color(0x4A122A46), Color(0x3C204064))
            }
        )
        Box(
            modifier = modifier
                .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(fallbackTop, fallbackBottom)), shape)
                .border(0.95.dp, borderBrush, shape),
            contentAlignment = contentAlignment,
            content = content
        )
    }
}

@Composable
fun AppGlassCard(
    modifier: Modifier = Modifier,
    preset: AppGlassPreset = AppGlassPreset.REGULAR,
    cornerRadius: Dp = AppGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    useLiveBackdrop: Boolean = true,
    onClick: (() -> Unit)? = null,
    backdrop: GlassBackdrop? = LocalAmbientGlassBackdrop.current,
    content: @Composable BoxScope.() -> Unit
) {
    val clickable = if (onClick == null) modifier else modifier.clickable(role = Role.Button, onClick = onClick)
    AppGlassSurface(
        modifier = clickable,
        preset = preset,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        backdrop = backdrop,
        useLiveBackdrop = useLiveBackdrop,
        content = content
    )
}

@Composable
fun AppGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    isDestructive: Boolean = false,
    accentColor: Color = AppGlassTokens.CyanAccent,
    cornerRadius: Dp = AppGlassTokens.ControlCornerRadius,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val lamp = rememberGlassLamp()
    val resolvedAccent = when {
        isDestructive -> Color(0xFFD93B48)
        isPrimary -> accentColor
        else -> null
    }
    val contentTint = when {
        isPrimary || isDestructive -> Color.White
        else -> AppGlassTokens.primaryInk(dark)
    }

    AppGlassSurface(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.46f }
            .then(if (enabled && !reducedMotion) Modifier.glassLampFollowsFinger(lamp) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        preset = if (isPrimary || isDestructive) AppGlassPreset.LIQUID else AppGlassPreset.REGULAR,
        cornerRadius = cornerRadius,
        accentColor = resolvedAccent,
        lamp = lamp,
        lampInk = contentTint,
        stretch = if (enabled && !reducedMotion) GlassStretch.Subtle else null,
        elevation = if (isPrimary || isDestructive) 4.dp else 1.dp,
        dark = dark,
        lighting = { size ->
            lampColor = (resolvedAccent ?: if (dark) AppGlassTokens.CyanAccent else AppGlassTokens.LightCyanAccent)
                .copy(alpha = if (dark) 0.45f else 0.35f)
            if ((isPrimary || isDestructive) && resolvedAccent != null && size.width > 2f && size.height > 2f) {
                val inset = 1.5f
                selection = Rect(inset, inset, size.width - inset, size.height - inset)
                selectionOn = if (enabled) 0.88f else 0.32f
                selectionColor = resolvedAccent.copy(alpha = if (dark) 0.48f else 0.40f)
                selectionInk = Color.White
            }
        },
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

@Composable
fun AppGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = AppGlassTokens.CyanAccent,
    cornerRadius: Dp = AppGlassTokens.ControlCornerRadius,
    content: @Composable () -> Unit
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val lamp = rememberGlassLamp()

    AppGlassSurface(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.44f }
            .then(if (enabled && !reducedMotion) Modifier.glassLampFollowsFinger(lamp) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        preset = AppGlassPreset.LIQUID,
        cornerRadius = cornerRadius,
        accentColor = if (enabled) accentColor else null,
        lamp = lamp,
        lampInk = if (dark) AppGlassTokens.primaryInk(true) else accentColor,
        stretch = if (enabled && !reducedMotion) GlassStretch.Subtle else null,
        elevation = 2.dp,
        dark = dark,
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun <T> AppGlassTabBar(
    items: List<AppGlassTabItem<T>>,
    selectedId: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    height: Dp = AppGlassTokens.TabBarHeight
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val lamp = rememberGlassLamp()
    val activeAccent = accentColor ?: if (dark) AppGlassTokens.CyanAccent else AppGlassTokens.LightCyanAccent
    val count = items.size.coerceAtLeast(1)
    val targetIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = targetIndex.toFloat(),
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = AppGlassTokens.DropletSpringDamping,
            stiffness = AppGlassTokens.DropletSpringStiffness
        ),
        label = "appGlassTabIndex"
    )
    val insetPx = with(LocalDensity.current) { 4.dp.toPx() }

    AppGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (!reducedMotion) Modifier.glassLampFollowsFinger(lamp) else Modifier),
        cornerRadius = AppGlassTokens.PillCornerRadius,
        preset = AppGlassPreset.LIQUID,
        lamp = lamp,
        lampInk = activeAccent,
        stretch = if (!reducedMotion) HorizontalControlStretch else null,
        dark = dark,
        lighting = { size ->
            lampColor = activeAccent.copy(alpha = if (dark) 0.42f else 0.32f)
            if (size.width > insetPx * 2f) {
                val cellW = (size.width - insetPx * 2f) / count.toFloat()
                val left = insetPx + cellW * animatedIndex
                selection = Rect(left, insetPx, left + cellW, size.height - insetPx)
                selectionOn = 0.84f
                selectionColor = activeAccent.copy(alpha = if (dark) 0.28f else 0.20f)
                selectionInk = AppGlassTokens.activeTabInk(dark)
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.id == selectedId
                val ink = if (isSelected) AppGlassTokens.activeTabInk(dark) else AppGlassTokens.secondaryInk(dark)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(height - 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(role = Role.Tab, onClick = { onSelect(item.id) })
                        .semantics { this.selected = isSelected },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    item.icon?.let {
                        Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = item.label,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = ink,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun AppGlassNavigation(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = LocalAmbientGlassBackdrop.current
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
    val items = remember { Screen.bottomNavItems }
    val lamp = rememberGlassLamp()
    val activeAccent = if (dark) AppGlassTokens.CyanAccent else AppGlassTokens.LightCyanAccent
    val count = items.size.coerceAtLeast(1)
    val targetIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = targetIndex.toFloat(),
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = AppGlassTokens.DropletSpringDamping,
            stiffness = AppGlassTokens.DropletSpringStiffness
        ),
        label = "appGlassNavIndex"
    )
    val insetPx = with(LocalDensity.current) { 5.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
            .padding(horizontal = if (isCompactWidth) 10.dp else 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AppGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppGlassTokens.NavDockHeight)
                .then(if (!reducedMotion) Modifier.glassLampFollowsFinger(lamp) else Modifier),
            backdrop = backdrop,
            preset = AppGlassPreset.LIQUID,
            cornerRadius = AppGlassTokens.PillCornerRadius,
            elevation = 8.dp,
            dark = dark,
            lamp = lamp,
            lampInk = activeAccent,
            stretch = if (!reducedMotion) HorizontalControlStretch else null,
            lighting = { size ->
                lampColor = activeAccent.copy(alpha = if (dark) 0.40f else 0.30f)
                if (size.width > insetPx * 2f) {
                    val cellW = (size.width - insetPx * 2f) / count.toFloat()
                    val left = insetPx + cellW * animatedIndex
                    selection = Rect(left, insetPx, left + cellW, size.height - insetPx)
                    selectionOn = 0.82f
                    selectionColor = activeAccent.copy(alpha = if (dark) 0.24f else 0.18f)
                    selectionInk = AppGlassTokens.activeTabInk(dark)
                }
            },
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    val tint = if (isSelected) AppGlassTokens.activeTabInk(dark) else AppGlassTokens.secondaryInk(dark)
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.07f else 1f,
                        animationSpec = if (reducedMotion) snap() else spring(
                            dampingRatio = AppGlassTokens.PressSpringDamping,
                            stiffness = AppGlassTokens.PressSpringStiffness
                        ),
                        label = "navIconScale"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(role = Role.Tab, onClick = { onNavigate(screen) })
                            .semantics(mergeDescendants = true) { this.selected = isSelected }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = screen.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = screen.title,
                            color = tint,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppGlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppGlassTokens.DialogCornerRadius,
    accentColor: Color? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(22.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            AppGlassSurface(
                modifier = modifier.fillMaxWidth(),
                preset = AppGlassPreset.REGULAR,
                cornerRadius = cornerRadius,
                accentColor = accentColor,
                useLiveBackdrop = false,
                elevation = 10.dp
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

@Composable
fun AppGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = AppGlassTokens.CyanAccent
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val resolvedAccent = if (dark) accentColor else AppGlassTokens.LightCyanAccent
    val trackW = 50.dp
    val trackH = 28.dp
    val thumbSize = 22.dp
    val maxSlide = trackW - thumbSize - 6.dp
    val frac by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = AppGlassTokens.DropletSpringDamping,
            stiffness = AppGlassTokens.DropletSpringStiffness
        ),
        label = "appGlassToggle"
    )
    val trackShape = RoundedCornerShape(999.dp)
    val trackFill = if (checked) {
        resolvedAccent.copy(alpha = if (dark) 0.48f else 0.40f)
    } else {
        if (dark) Color(0x88162338) else Color(0x77C2D3E6)
    }
    val trackBorder = if (checked) {
        resolvedAccent.copy(alpha = 0.90f)
    } else {
        if (dark) Color(0x529AB7DA) else Color(0x66425C7A)
    }
    val thumbBrush = Brush.verticalGradient(
        if (checked) {
            listOf(Color.White, Color(0xFFDDF7FB))
        } else if (dark) {
            listOf(Color(0xFFE7F0FC), Color(0xFF9FB4CE))
        } else {
            listOf(Color.White, Color(0xFFDCE7F3))
        }
    )

    Box(
        modifier = modifier
            .size(width = trackW, height = trackH)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(trackShape)
            .background(trackFill, trackShape)
            .border(1.dp, trackBorder, trackShape)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .offset(x = maxSlide * frac)
                .size(thumbSize)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(thumbBrush, CircleShape)
                .border(
                    width = 0.8.dp,
                    color = if (checked) Color.White else if (dark) Color(0x88FFFFFF) else Color(0x55122A46),
                    shape = CircleShape
                )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    accentColor: Color = AppGlassTokens.CyanAccent,
    showCenterTick: Boolean = false
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val isInteracting = isPressed || isDragged
    val scale by animateFloatAsState(
        targetValue = if (isInteracting && !reducedMotion) 1.14f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = AppGlassTokens.PressSpringDamping,
            stiffness = AppGlassTokens.PressSpringStiffness
        ),
        label = "appGlassSliderThumb"
    )
    val start = valueRange.start
    val end = valueRange.endInclusive
    val span = (end - start).coerceAtLeast(1e-5f)
    val resolvedAccent = if (dark) accentColor else AppGlassTokens.LightCyanAccent
    val inactiveTrackColor = if (dark) Color(0xFF283E5E) else Color(0xFFB8CCE0)
    val inactiveTrackBorder = if (dark) Color(0x6688B2E6) else Color(0x70456488)
    val zeroTickColor = if (dark) Color(0xEAE6F4FF) else Color(0xD91A324D)

    Slider(
        value = value.coerceIn(start, end),
        onValueChange = { next -> onValueChange(next.coerceIn(start, end)) },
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
            val frac = ((sliderState.value - start) / span).coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                val trackH = 7.dp.toPx()
                val trackY = (size.height - trackH) / 2f
                val corner = CornerRadius(trackH / 2f)
                drawRoundRect(
                    color = inactiveTrackColor,
                    topLeft = Offset(0f, trackY),
                    size = Size(size.width, trackH),
                    cornerRadius = corner
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(inactiveTrackBorder, Color.Transparent),
                        startY = trackY,
                        endY = trackY + trackH
                    ),
                    topLeft = Offset(0f, trackY),
                    size = Size(size.width, trackH),
                    cornerRadius = corner,
                    style = Stroke(width = 0.9.dp.toPx())
                )
                val fillX = size.width * frac
                if (showCenterTick) {
                    val centerX = size.width * 0.5f
                    val left = minOf(centerX, fillX)
                    val right = maxOf(centerX, fillX)
                    if (right - left > 1f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(SonicTeal, resolvedAccent), startX = left, endX = right),
                            topLeft = Offset(left, trackY),
                            size = Size(right - left, trackH),
                            cornerRadius = corner
                        )
                    }
                    drawLine(
                        color = zeroTickColor,
                        start = Offset(centerX, trackY - 5.dp.toPx()),
                        end = Offset(centerX, trackY + trackH + 5.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                } else if (fillX > 1f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(SonicTeal, resolvedAccent), startX = 0f, endX = fillX),
                        topLeft = Offset(0f, trackY),
                        size = Size(fillX, trackH),
                        cornerRadius = corner
                    )
                }
            }
        },
        thumb = {
            val thumbBrush = Brush.verticalGradient(
                if (dark) {
                    listOf(Color(0xFFFFFFFF), Color(0xFFD2F4F9), Color(0xFF9DE6F0))
                } else {
                    listOf(Color(0xFFFFFFFF), Color(0xFFE7F6F9), Color(0xFFCAEAF0))
                }
            )
            val rimBrush = Brush.verticalGradient(
                if (dark) {
                    listOf(Color(0xFFFFFFFF), resolvedAccent.copy(alpha = 0.85f))
                } else {
                    listOf(Color(0xFFFFFFFF), resolvedAccent.copy(alpha = 0.72f))
                }
            )
            Box(
                modifier = Modifier
                    .size(width = 30.dp, height = 22.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(if (isInteracting) 7.dp else 4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(thumbBrush, CircleShape)
                    .border(width = 1.dp, brush = rimBrush, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 8.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(resolvedAccent.copy(alpha = 0.88f), CircleShape)
                )
            }
        }
    )
}

@Composable
fun AppGlassGauge(
    currentDb: Float,
    category: NoiseCategory,
    modifier: Modifier = Modifier,
    minDbScale: Float = 0f,
    maxDbScale: Float = 120f,
    showIdlePlaceholder: Boolean = false
) {
    val dark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val value = currentDb.coerceIn(minDbScale, maxDbScale)
    val targetFrac = if (showIdlePlaceholder) {
        0f
    } else {
        ((value - minDbScale) / (maxDbScale - minDbScale).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }
    val frac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = if (reducedMotion || showIdlePlaceholder) {
            snap()
        } else {
            tween(durationMillis = 140)
        },
        label = "gaugeArcSweep"
    )
    val statusAccent = if (showIdlePlaceholder) ElectricCyan else category.color
    val trackChannelColor = if (dark) Color(0x45182844) else Color(0x66BBD0E6)
    val tickLineColor = if (dark) Color(0x70BFD2EA) else Color(0x7A324861)
    val tickTextColor = if (dark) Color(0xCCAFC2DA) else Color(0xDD324861)
    val jewelRimColor = if (dark) AppGlassTokens.DarkBackdropBase else Color.White
    val readout = if (showIdlePlaceholder) "--" else String.format(Locale.US, "%.1f", value)

    AppGlassSurface(
        modifier = modifier.aspectRatio(1f),
        preset = AppGlassPreset.LENS,
        cornerRadius = AppGlassTokens.PillCornerRadius,
        accentColor = statusAccent,
        elevation = 8.dp,
        dark = dark,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val startAngle = 135f
            val sweepTotal = 270f
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokeW = 12.dp.toPx()
            val radius = (size.minDimension / 2f) - 14.dp.toPx() - (strokeW / 2f)
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)
            val arcStroke = Stroke(width = strokeW, cap = StrokeCap.Round)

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

            drawCircle(
                color = statusAccent.copy(alpha = if (dark) 0.16f else 0.14f),
                radius = radius + strokeW * 0.72f,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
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
            val curSweep = sweepTotal * frac
            if (!showIdlePlaceholder && curSweep > 1f) {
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

            val tickPaint = Paint().apply {
                color = tickTextColor.toArgb()
                textSize = 8.5f.sp.toPx()
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            for (idx in 0..6) {
                val stepDb = idx * 20
                val tFrac = stepDb / maxDbScale
                val angleRad = Math.toRadians((startAngle + sweepTotal * tFrac).toDouble())
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                val rIn = radius - strokeW / 2f - 5.dp.toPx()
                val rOut = radius - strokeW / 2f - 11.dp.toPx()
                val rLabel = radius - strokeW / 2f - 20.dp.toPx()
                drawLine(
                    color = tickLineColor,
                    start = Offset(center.x + rIn * cosA, center.y + rIn * sinA),
                    end = Offset(center.x + rOut * cosA, center.y + rOut * sinA),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawContext.canvas.nativeCanvas.drawText(
                    stepDb.toString(),
                    center.x + rLabel * cosA,
                    center.y + rLabel * sinA + 3.dp.toPx(),
                    tickPaint
                )
            }

            val tipRad = Math.toRadians((startAngle + if (showIdlePlaceholder) 0f else curSweep).toDouble())
            val marker = Offset(
                center.x + radius * cos(tipRad).toFloat(),
                center.y + radius * sin(tipRad).toFloat()
            )
            drawCircle(statusAccent.copy(alpha = if (showIdlePlaceholder) 0.22f else 0.36f), radius = 11.dp.toPx(), center = marker)
            drawCircle(jewelRimColor, radius = 7.2.dp.toPx(), center = marker)
            drawCircle(statusAccent, radius = 5.8.dp.toPx(), center = marker)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 4.dp)
        ) {
            androidx.compose.animation.Crossfade(
                targetState = showIdlePlaceholder,
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
                label = "gaugeReadoutCrossfade"
            ) { idle ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (idle) "--" else readout,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = if (idle) "-- dB • READY" else "dB SPL",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppGlassTokens.secondaryInk(dark)
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusAccent.copy(alpha = if (dark) 0.16f else 0.12f))
                    .border(0.8.dp, statusAccent.copy(alpha = 0.42f), CircleShape)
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

@Composable
fun AppGlassProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    indeterminate: Boolean = false,
    style: AppGlassProgressStyle = AppGlassProgressStyle.LinearPill,
    accentColor: Color = AppGlassTokens.CyanAccent,
    centerContent: (@Composable BoxScope.() -> Unit)? = null
) {
    val dark = isAppDarkTheme()
    val clamped = progress.coerceIn(0f, 1f)
    if (style == AppGlassProgressStyle.CircularRing) {
        Box(modifier, contentAlignment = Alignment.Center) {
            if (indeterminate) {
                CircularProgressIndicator(color = accentColor, trackColor = accentColor.copy(alpha = 0.18f))
            } else {
                CircularProgressIndicator(
                    progress = { clamped },
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.18f)
                )
            }
            centerContent?.invoke(this)
        }
    } else {
        AppGlassSurface(
            modifier = modifier
                .fillMaxWidth()
                .height(14.dp),
            preset = AppGlassPreset.REGULAR,
            cornerRadius = AppGlassTokens.PillCornerRadius,
            accentColor = accentColor,
            dark = dark,
            contentAlignment = Alignment.CenterStart
        ) {
            if (indeterminate) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .clip(CircleShape),
                    color = accentColor,
                    trackColor = Color.Transparent
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val h = size.height
                    val r = h / 2f
                    if (clamped > 0f) {
                        val w = (size.width * clamped).coerceAtLeast(h).coerceAtMost(size.width)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(SonicTeal, accentColor)),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(r, r)
                        )
                    }
                }
            }
            centerContent?.invoke(this)
        }
    }
}

@Composable
fun GlassQualityName(): String = when (rememberGlassQuality()) {
    GlassQuality.Full -> "Full"
    GlassQuality.Frosted -> "Frosted"
    GlassQuality.Tinted -> "Tinted"
}

@Composable
fun AppGlassShaderIssue(): String? = remember { glassShaderError() }
