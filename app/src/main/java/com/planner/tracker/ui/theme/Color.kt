package com.planner.tracker.ui.theme

import androidx.compose.ui.graphics.Color

val DarkNavy = Color(0xFF1A1A2E)
val Navy = Color(0xFF16213E)
val DarkBlue = Color(0xFF0F3460)
val Accent = Color(0xFFE94560)
// WCAG AA (>= 4.5:1) primary button container with white text
val AccentAccessible = Color(0xFFC82846)
val AccentContainerDark = Color(0xFF5A1626)
val AccentContainerLight = Color(0xFFFFD9DE)
val AccentOnContainerDark = Color(0xFFFFD9DE)
val AccentOnContainerLight = Color(0xFF3E0013)

val CardBackground = Color(0xFF1E2A4A)
val SurfaceColor = Color(0xFF16213E)
val DarkSurfaceContainer = Color(0xFF1B243F)
val DarkOutline = Color(0xFF4A5578)
val DarkOutlineVariant = Color(0xFF2D3856)
val TextPrimary = Color(0xFFEEEEEE)
val TextSecondary = Color(0xFFB4BAC8)

val LightBackground = Color(0xFFF5F6FA)
val LightSurface = Color(0xFFFFFFFF)
val LightCardBackground = Color(0xFFF0F2F8)
val LightSurfaceContainer = Color(0xFFEAEEF5)
val LightOutline = Color(0xFF7B8194)
val LightOutlineVariant = Color(0xFFD6DAE6)
val TextOnAccent = Color(0xFFFFFFFF)

val LightTextPrimary = Color(0xFF1A1A2E)
val LightTextSecondary = Color(0xFF555B6E)

// Semantic status colors (WCAG-safe variants for dark & light surfaces)
val SuccessDark = Color(0xFF66BB6A)
val SuccessLight = Color(0xFF2E7D32)
val WarningDark = Color(0xFFFFB74D)
val WarningLight = Color(0xFFB26A00)
val SpilloverDark = Color(0xFFCE93D8)
val SpilloverLight = Color(0xFF7B1FA2)
val PausedContainerDark = Color(0xFF3F3D56)
val PausedContainerLight = Color(0xFFFFF3E0)
val ErrorColor = Color(0xFFB3261E)
val ErrorDark = Color(0xFFF2B8B5)

val HealthColor = Color(0xFF4CAF50)
val MindColor = Color(0xFF2196F3)
val FamilyColor = Color(0xFFFF9800)
val LanguageColor = Color(0xFF9C27B0)
val FinanceColor = Color(0xFFF44336)
val TechColor = Color(0xFF00BCD4)

private val HEX_COLOR_REGEX = Regex("^[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")

fun categoryColorFromHex(hex: String): Color {
    val cleanHex = hex.trim().removePrefix("#")
    if (!HEX_COLOR_REGEX.matches(cleanHex)) return Accent
    val fullHex = if (cleanHex.length == 6) "FF$cleanHex" else cleanHex
    return runCatching { Color(fullHex.toLong(16)) }.getOrDefault(Accent)
}

