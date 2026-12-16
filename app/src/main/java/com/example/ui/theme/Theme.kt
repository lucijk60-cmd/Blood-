package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = CrimsonNight,
    onPrimary = Color(0xFF4F0709),
    primaryContainer = CrimsonNightContainer,
    onPrimaryContainer = OnCrimsonNightContainer,
    secondary = CrimsonAccent,
    onSecondary = Color.White,
    background = SlateBackground,
    onBackground = InkDarkPrimary,
    surface = SlateSurface,
    onSurface = InkDarkPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = InkDarkSecondary,
    outline = SlateOutline,
    outlineVariant = SlateOutline,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val LightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonSoftContainer,
    onPrimaryContainer = OnCrimsonSoftContainer,
    secondary = CrimsonAccent,
    onSecondary = Color.White,
    background = AlabasterBackground,
    onBackground = InkPrimary,
    surface = PureCardSurface,
    onSurface = InkPrimary,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutline,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalAppSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
