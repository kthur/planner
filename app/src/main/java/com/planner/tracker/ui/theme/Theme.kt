package com.planner.tracker.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = AccentAccessible,
    onPrimary = TextOnAccent,
    primaryContainer = AccentContainerDark,
    onPrimaryContainer = AccentOnContainerDark,
    secondary = DarkBlue,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF1C2D4D),
    onSecondaryContainer = TextPrimary,
    tertiary = Navy,
    onTertiary = TextPrimary,
    background = DarkNavy,
    onBackground = TextPrimary,
    surface = SurfaceColor,
    onSurface = TextPrimary,
    surfaceVariant = CardBackground,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = CardBackground,
    surfaceContainerLow = Navy,
    surfaceContainerLowest = DarkNavy,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF601410)
)

private val LightColorScheme = lightColorScheme(
    primary = AccentAccessible,
    onPrimary = TextOnAccent,
    primaryContainer = AccentContainerLight,
    onPrimaryContainer = AccentOnContainerLight,
    secondary = DarkBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE5F4),
    onSecondaryContainer = LightTextPrimary,
    tertiary = Navy,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCardBackground,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightCardBackground,
    surfaceContainerLow = LightSurface,
    surfaceContainerLowest = Color.White,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorColor,
    onError = Color.White
)

@Composable
fun PlannerTheme(
    themeMode: String = "DARK",
    darkTheme: Boolean = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    },
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = PlannerTypography,
        content = content
    )
}
