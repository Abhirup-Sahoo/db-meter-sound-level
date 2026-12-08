package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.ninemoonsmusic.dbmeter.ui.glass.GlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

/**
 * Compatibility aliases delegating directly to the unified [GlassComponents.kt] system.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(GlassTokens.CardRadius),
    cornerRadius: Dp = GlassTokens.CardRadius,
    accentColor: Color? = null,
    useLiveBackdrop: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        backdrop = null,
        content = content
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    accentColor: Color = ElectricCyan,
    shape: Shape = RoundedCornerShape(GlassTokens.ButtonRadius),
    cornerRadius: Dp = GlassTokens.ButtonRadius,
    content: @Composable RowScope.() -> Unit
) {
    GlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        isPrimary = isPrimary,
        accentColor = accentColor,
        cornerRadius = cornerRadius,
        content = content
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    shape: Shape = RoundedCornerShape(GlassTokens.ButtonRadius),
    cornerRadius: Dp = GlassTokens.ButtonRadius,
    content: @Composable () -> Unit
) {
    GlassIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        accentColor = accentColor,
        cornerRadius = cornerRadius,
        content = content
    )
}

@Composable
fun <T> LiquidGlassSegmentedControl(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    itemLabel: (T) -> String
) {
    GlassSegmentedControl(
        items = items,
        selectedItem = selectedItem,
        onItemSelected = onItemSelected,
        modifier = modifier,
        itemLabel = itemLabel
    )
}
