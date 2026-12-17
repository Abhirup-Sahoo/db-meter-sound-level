package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeGlassTabItem
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassButton
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassCard
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassIconButton
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTabBar
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    shape: Shape = RoundedCornerShape(NativeLiquidGlassTokens.CardCornerRadius),
    cornerRadius: Dp = NativeLiquidGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    useLiveBackdrop: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    NativeLiquidGlassCard(
        modifier = modifier,
        preset = NativeLiquidGlassPreset.CLEAR,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        useLiveBackdrop = useLiveBackdrop,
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
    @Suppress("UNUSED_PARAMETER")
    shape: Shape = RoundedCornerShape(NativeLiquidGlassTokens.ControlCornerRadius),
    cornerRadius: Dp = NativeLiquidGlassTokens.ControlCornerRadius,
    content: @Composable RowScope.() -> Unit
) {
    NativeLiquidGlassButton(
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
    @Suppress("UNUSED_PARAMETER")
    shape: Shape = RoundedCornerShape(NativeLiquidGlassTokens.ControlCornerRadius),
    cornerRadius: Dp = NativeLiquidGlassTokens.ControlCornerRadius,
    content: @Composable () -> Unit
) {
    NativeLiquidGlassIconButton(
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
    val tabs = remember(items) {
        items.map { item -> NativeGlassTabItem(id = item, label = itemLabel(item)) }
    }
    NativeLiquidGlassTabBar(
        items = tabs,
        selectedId = selectedItem,
        onSelect = onItemSelected,
        modifier = modifier,
        height = NativeLiquidGlassTokens.TabBarHeight
    )
}
