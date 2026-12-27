package com.planner.tracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// ─── Confirmed Palette: A안 · Obsidian & Coral-Rose ──────────────────────────
// Dark surfaces (L0 → L2)
val ForestDarkCanvas = Color(0xFF0E1117)
val ForestDarkSurface = Color(0xFF12161E)
val ForestDarkCard = Color(0xFF161B24)
val ForestDarkElevated = Color(0xFF1E2532)
val ForestDarkHairline = Color(0xFF2A3241)
val ForestDarkOutline = Color(0xFF465166)
val ForestDarkTextPrimary = Color(0xFFF0F3F8)
val ForestDarkTextSecondary = Color(0xFF9BA5B6)
val ForestDarkPrimary = Color(0xFFFF6B81)
val ForestDarkOnPrimary = Color(0xFF24060D)
val ForestDarkPrimaryContainer = Color(0xFF3A1922)
val ForestDarkOnPrimaryContainer = Color(0xFFFFC2CC)
val ForestDarkSecondary = Color(0xFFFF8FA0)
val ForestDarkOnSecondary = Color(0xFF24060D)
val ForestDarkSecondaryContainer = Color(0xFF2A1D24)
val ForestDarkOnSecondaryContainer = Color(0xFFF0D5DC)

// Light surfaces (L0 → L2)
val StoneLightCanvas = Color(0xFFF7F8FA)
val StoneLightSurface = Color(0xFFFFFFFF)
val StoneLightCard = Color(0xFFFFFFFF)
val StoneLightElevated = Color(0xFFEEF1F6)
val StoneLightHairline = Color(0xFFE2E6EE)
val StoneLightOutline = Color(0xFF757E8F)
val StoneLightTextPrimary = Color(0xFF111827)
val StoneLightTextSecondary = Color(0xFF525C6E)
val StoneLightPrimary = Color(0xFFD12F4B)
val StoneLightOnPrimary = Color(0xFFFFFFFF)
val StoneLightPrimaryContainer = Color(0xFFFCE4E8)
val StoneLightOnPrimaryContainer = Color(0xFF5C0F20)
val StoneLightSecondary = Color(0xFFB0253E)
val StoneLightOnSecondary = Color(0xFFFFFFFF)
val StoneLightSecondaryContainer = Color(0xFFF4E8EB)
val StoneLightOnSecondaryContainer = Color(0xFF4A1522)

// Semantic status tokens (all WCAG AA >= 4.98:1 on their card surface)
val ForestSuccessDark = Color(0xFF4ADE80)
val ForestSuccessLight = Color(0xFF15803D)
val ForestWarningDark = Color(0xFFFBBF24)
val ForestWarningLight = Color(0xFFB45309)
val ForestInfoDark = Color(0xFF60A5FA)
val ForestInfoLight = Color(0xFF1D4ED8)
val ForestSpilloverDark = Color(0xFFC084FC)
val ForestSpilloverLight = Color(0xFF7E22CE)
val ForestDangerDark = Color(0xFFF87171)
val ForestOnDangerDark = Color(0xFF2B0A0A)
val ForestDangerLight = Color(0xFFB91C1C)
val ForestOnDangerLight = Color(0xFFFFFFFF)

val ForestPausedContainerDark = Color(0xFF2F2918)
val ForestPausedContainerLight = Color(0xFFFEF3C7)
val OverlayScrim = Color(0x80000000)
val PureWhite = Color(0xFFFFFFFF)
val DeepInk = Color(0xFF111827)

// Legacy compatibility aliases used by defaults / fallbacks
val DarkNavy = ForestDarkCanvas
val Accent = StoneLightPrimary

// Default category palette
val HealthColor = Color(0xFF2E7D32)
val MindColor = Color(0xFF1D4ED8)
val FamilyColor = Color(0xFFB45309)
val LanguageColor = Color(0xFF6D28D9)
val FinanceColor = Color(0xFFB91C1C)
val TechColor = Color(0xFF0E7490)

@Immutable
data class PlannerColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val card: Color,
    val cardElevated: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val success: Color,
    val warning: Color,
    val info: Color,
    val spillover: Color,
    val danger: Color,
    val onDanger: Color,
    val pausedContainer: Color,
    val scrim: Color,
    val white: Color,
    val onLightSurface: Color
)

val DarkPlannerColors = PlannerColors(
    isDark = true,
    canvas = ForestDarkCanvas,
    surface = ForestDarkSurface,
    card = ForestDarkCard,
    cardElevated = ForestDarkElevated,
    hairline = ForestDarkHairline,
    textPrimary = ForestDarkTextPrimary,
    textSecondary = ForestDarkTextSecondary,
    primary = ForestDarkPrimary,
    onPrimary = ForestDarkOnPrimary,
    primaryContainer = ForestDarkPrimaryContainer,
    onPrimaryContainer = ForestDarkOnPrimaryContainer,
    success = ForestSuccessDark,
    warning = ForestWarningDark,
    info = ForestInfoDark,
    spillover = ForestSpilloverDark,
    danger = ForestDangerDark,
    onDanger = ForestOnDangerDark,
    pausedContainer = ForestPausedContainerDark,
    scrim = OverlayScrim,
    white = PureWhite,
    onLightSurface = DeepInk
)

val LightPlannerColors = PlannerColors(
    isDark = false,
    canvas = StoneLightCanvas,
    surface = StoneLightSurface,
    card = StoneLightCard,
    cardElevated = StoneLightElevated,
    hairline = StoneLightHairline,
    textPrimary = StoneLightTextPrimary,
    textSecondary = StoneLightTextSecondary,
    primary = StoneLightPrimary,
    onPrimary = StoneLightOnPrimary,
    primaryContainer = StoneLightPrimaryContainer,
    onPrimaryContainer = StoneLightOnPrimaryContainer,
    success = ForestSuccessLight,
    warning = ForestWarningLight,
    info = ForestInfoLight,
    spillover = ForestSpilloverLight,
    danger = ForestDangerLight,
    onDanger = ForestOnDangerLight,
    pausedContainer = ForestPausedContainerLight,
    scrim = OverlayScrim,
    white = PureWhite,
    onLightSurface = StoneLightTextPrimary
)

private val HEX_COLOR_REGEX = Regex("^[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")

fun categoryColorFromHex(hex: String): Color {
    val cleanHex = hex.trim().removePrefix("#")
    if (!HEX_COLOR_REGEX.matches(cleanHex)) return ForestDarkPrimary
    val fullHex = if (cleanHex.length == 6) "FF$cleanHex" else cleanHex
    return runCatching { Color(fullHex.toLong(16)) }.getOrDefault(ForestDarkPrimary)
}
