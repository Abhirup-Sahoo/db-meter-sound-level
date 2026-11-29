package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.glass.LocalAmbientGlassBackdrop
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

/**
 * Wrappers delegating to the compose-glass [GlassComponents.kt] system.
 */

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    cornerRadius: Dp = 22.dp,
    accentColor: Color? = null,
    useLiveBackdrop: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        backdrop = if (useLiveBackdrop) LocalAmbientGlassBackdrop.current else null,
        content = content
    )
}

@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    accentColor: Color = ElectricCyan,
    shape: Shape = RoundedCornerShape(18.dp),
    cornerRadius: Dp = 18.dp,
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

@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    shape: Shape = RoundedCornerShape(18.dp),
    cornerRadius: Dp = 18.dp,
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
