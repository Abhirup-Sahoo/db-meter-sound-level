package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.ui.glass.GlassBackdrop
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeGlassTabItem
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassButton
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassCard
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassDialog
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassIconButton
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassNavigation
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassPreset
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassSlider
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTabBar
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassToggle
import com.ninemoonsmusic.dbmeter.ui.liquidglass.NativeLiquidGlassTokens
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

/**
 * Legacy component facade bridged cleanly to the v1.4.9 NativeLiquidGlass design system
 * (`Regular`, `Clear`, and `Crystal` presets).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NativeLiquidGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null,
    @Suppress("UNUSED_PARAMETER")
    dark: Boolean = isAppDarkTheme(),
    @Suppress("UNUSED_PARAMETER")
    engravedInk: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    NativeLiquidGlassCard(
        modifier = modifier,
        preset = NativeLiquidGlassPreset.REGULAR,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        useLiveBackdrop = false,
        content = content
    )
}

@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    accentColor: Color = ElectricCyan,
    cornerRadius: Dp = NativeLiquidGlassTokens.ControlCornerRadius,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null,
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
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    cornerRadius: Dp = NativeLiquidGlassTokens.ControlCornerRadius,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null,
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
fun <T> GlassSegmentedControl(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null,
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
    NativeLiquidGlassSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        valueRange = valueRange,
        steps = steps,
        accentColor = accentColor,
        showCenterTick = showCenterTick
    )
}

@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null
) {
    NativeLiquidGlassToggle(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        accentColor = accentColor
    )
}

@Composable
fun GlassNavigationDock(
    currentRoute: String,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    NativeLiquidGlassNavigation(
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        modifier = modifier
    )
}

@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    NativeLiquidGlassDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        accentColor = accentColor,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isAppDarkTheme()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        containerColor = Color.Transparent,
        scrimColor = NativeLiquidGlassTokens.dialogScrim(dark),
        dragHandle = null
    ) {
        NativeLiquidGlassCard(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            preset = NativeLiquidGlassPreset.REGULAR,
            cornerRadius = 28.dp,
            accentColor = accentColor,
            useLiveBackdrop = false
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
