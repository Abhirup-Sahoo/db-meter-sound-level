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
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTabItem
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassCard
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassIconButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTabBar
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    shape: Shape = RoundedCornerShape(AppGlassTokens.CardCornerRadius),
    cornerRadius: Dp = AppGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    useLiveBackdrop: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    AppGlassCard(
        modifier = modifier,
        preset = AppGlassPreset.CLEAR,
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
    shape: Shape = RoundedCornerShape(AppGlassTokens.ControlCornerRadius),
    cornerRadius: Dp = AppGlassTokens.ControlCornerRadius,
    content: @Composable RowScope.() -> Unit
) {
    AppGlassButton(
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
    shape: Shape = RoundedCornerShape(AppGlassTokens.ControlCornerRadius),
    cornerRadius: Dp = AppGlassTokens.ControlCornerRadius,
    content: @Composable () -> Unit
) {
    AppGlassIconButton(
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
        items.map { item -> AppGlassTabItem(id = item, label = itemLabel(item)) }
    }
    AppGlassTabBar(
        items = tabs,
        selectedId = selectedItem,
        onSelect = onItemSelected,
        modifier = modifier,
        height = AppGlassTokens.TabBarHeight
    )
}
