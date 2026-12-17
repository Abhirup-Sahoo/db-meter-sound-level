package com.ninemoonsmusic.dbmeter.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF031820),
    primaryContainer = Color(0xFF0A2E3D),
    onPrimaryContainer = ElectricCyan,
    secondary = SonicViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF231E49),
    onSecondaryContainer = Color(0xFFDED7FF),
    tertiary = SonicTeal,
    background = DarkBackground,
    onBackground = Color(0xFFF1F5FB),
    surface = DarkSurface,
    onSurface = Color(0xFFF3F6FB),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF93A4C0),
    outline = DarkOutline,
    outlineVariant = Color(0xFF1A2842)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF007788),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC5F0F5),
    onPrimaryContainer = Color(0xFF003239),
    secondary = Color(0xFF5D46D6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7E2FF),
    onSecondaryContainer = Color(0xFF221368),
    tertiary = Color(0xFF0B857C),
    background = LightBackground,
    onBackground = Color(0xFF0C1524),
    surface = LightSurface,
    onSurface = Color(0xFF101C2E),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF526580),
    outline = LightOutline,
    outlineVariant = Color(0xFFD7E1EE)
)

@Composable
fun SoundDbMeterTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            if (Build.VERSION.SDK_INT < 35) {
                @Suppress("DEPRECATION")
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= 29) {
                window.isNavigationBarContrastEnforced = false
            }
            insetsController.isAppearanceLightStatusBars = !darkTheme
            if (Build.VERSION.SDK_INT >= 26) {
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
