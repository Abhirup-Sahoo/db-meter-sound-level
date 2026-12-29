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
import com.ninemoonsmusic.dbmeter.ui.glass.LocalAmbientGlassBackdrop
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTabItem
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassCard
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassDialog
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassIconButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassNavigation
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassSlider
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTabBar
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassToggle
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan

/**
 * App-level convenience controls backed by compose-glass materials where a recorded backdrop is available.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    backdrop: GlassBackdrop? = LocalAmbientGlassBackdrop.current,
    @Suppress("UNUSED_PARAMETER")
    dark: Boolean = isAppDarkTheme(),
    @Suppress("UNUSED_PARAMETER")
    engravedInk: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    AppGlassCard(
        modifier = modifier,
        preset = AppGlassPreset.REGULAR,
        cornerRadius = cornerRadius,
        accentColor = accentColor,
        useLiveBackdrop = backdrop != null,
        backdrop = backdrop,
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
    cornerRadius: Dp = AppGlassTokens.ControlCornerRadius,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null,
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
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ElectricCyan,
    cornerRadius: Dp = AppGlassTokens.ControlCornerRadius,
    @Suppress("UNUSED_PARAMETER")
    backdrop: GlassBackdrop? = null,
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
    AppGlassSlider(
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
    AppGlassToggle(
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
    AppGlassNavigation(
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
    AppGlassDialog(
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
        scrimColor = AppGlassTokens.dialogScrim(dark),
        dragHandle = null
    ) {
        AppGlassCard(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            preset = AppGlassPreset.REGULAR,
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
