package com.planner.tracker.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = ForestDarkPrimary,
    onPrimary = ForestDarkOnPrimary,
    primaryContainer = ForestDarkPrimaryContainer,
    onPrimaryContainer = ForestDarkOnPrimaryContainer,
    secondary = ForestDarkSecondary,
    onSecondary = ForestDarkOnSecondary,
    secondaryContainer = ForestDarkSecondaryContainer,
    onSecondaryContainer = ForestDarkOnSecondaryContainer,
    tertiary = ForestInfoDark,
    onTertiary = ForestDarkOnPrimary,
    background = ForestDarkCanvas,
    onBackground = ForestDarkTextPrimary,
    surface = ForestDarkSurface,
    onSurface = ForestDarkTextPrimary,
    surfaceVariant = ForestDarkCard,
    onSurfaceVariant = ForestDarkTextSecondary,
    surfaceContainerLowest = ForestDarkCanvas,
    surfaceContainerLow = ForestDarkSurface,
    surfaceContainer = ForestDarkCard,
    surfaceContainerHigh = ForestDarkCard,
    surfaceContainerHighest = ForestDarkElevated,
    outline = ForestDarkOutline,
    outlineVariant = ForestDarkHairline,
    error = ForestDangerDark,
    onError = ForestOnDangerDark
)

private val LightColorScheme = lightColorScheme(
    primary = StoneLightPrimary,
    onPrimary = StoneLightOnPrimary,
    primaryContainer = StoneLightPrimaryContainer,
    onPrimaryContainer = StoneLightOnPrimaryContainer,
    secondary = StoneLightSecondary,
    onSecondary = StoneLightOnSecondary,
    secondaryContainer = StoneLightSecondaryContainer,
    onSecondaryContainer = StoneLightOnSecondaryContainer,
    tertiary = ForestInfoLight,
    onTertiary = StoneLightOnPrimary,
    background = StoneLightCanvas,
    onBackground = StoneLightTextPrimary,
    surface = StoneLightSurface,
    onSurface = StoneLightTextPrimary,
    surfaceVariant = StoneLightCard,
    onSurfaceVariant = StoneLightTextSecondary,
    surfaceContainerLowest = StoneLightSurface,
    surfaceContainerLow = StoneLightSurface,
    surfaceContainer = StoneLightCanvas,
    surfaceContainerHigh = StoneLightCard,
    surfaceContainerHighest = StoneLightElevated,
    outline = StoneLightOutline,
    outlineVariant = StoneLightHairline,
    error = ForestDangerLight,
    onError = ForestOnDangerLight
)

val LocalPlannerColors = staticCompositionLocalOf { DarkPlannerColors }

object PlannerTheme {
    val colors: PlannerColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPlannerColors.current
}

@Composable
fun PlannerTheme(
    themeMode: String = "DARK",
    dynamicColor: Boolean = false,
    darkTheme: Boolean = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    },
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        baseScheme
    }

    val plannerColors = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (if (darkTheme) DarkPlannerColors else LightPlannerColors).copy(
            canvas = colorScheme.background,
            surface = colorScheme.surface,
            card = colorScheme.surfaceContainerHigh,
            cardElevated = colorScheme.surfaceContainerHighest,
            hairline = colorScheme.outlineVariant,
            textPrimary = colorScheme.onSurface,
            textSecondary = colorScheme.onSurfaceVariant,
            primary = colorScheme.primary,
            onPrimary = colorScheme.onPrimary,
            primaryContainer = colorScheme.primaryContainer,
            onPrimaryContainer = colorScheme.onPrimaryContainer,
            danger = colorScheme.error,
            onDanger = colorScheme.onError
        )
    } else {
        if (darkTheme) DarkPlannerColors else LightPlannerColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalPlannerColors provides plannerColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PlannerTypography,
            shapes = PlannerShapes,
            content = content
        )
    }
}
