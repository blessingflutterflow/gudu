package com.lokaleza.gudustokvel.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Primary,
    onPrimary = BackgroundDark,
    primaryContainer = PrimaryDark,
    onPrimaryContainer = TextWhite,
    secondary = Primary,
    onSecondary = BackgroundDark,
    background = BackgroundDark,
    onBackground = TextWhite,
    surface = SurfaceDark,
    onSurface = TextWhite,
    surfaceVariant = SurfaceDarkAlt,
    onSurfaceVariant = TextWhite60,
    error = ErrorRed,
    onError = TextWhite,
    outline = TextWhite10,
    outlineVariant = TextWhite5
)

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = BackgroundDark,
    primaryContainer = PrimaryVariant,
    onPrimaryContainer = TextDark,
    secondary = Primary,
    onSecondary = BackgroundDark,
    background = BackgroundLight,
    onBackground = BackgroundDark,
    surface = TextWhite,
    onSurface = BackgroundDark,
    surfaceVariant = BackgroundLight,
    onSurfaceVariant = TextDark,
    error = ErrorRed,
    onError = TextWhite,
    outline = TextWhite20,
    outlineVariant = TextWhite10
)

@Composable
fun GuduStokvelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Make status bar and navigation bar transparent
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            // Set icons to light/dark based on theme
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
