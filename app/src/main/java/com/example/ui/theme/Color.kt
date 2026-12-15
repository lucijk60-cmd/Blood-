package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Clinical Crimson & Alabaster Palette
val CrimsonPrimary = Color(0xFFB71C1C)
val CrimsonAccent = Color(0xFFD32F2F)
val CrimsonSoftContainer = Color(0xFFFDECEC)
val OnCrimsonSoftContainer = Color(0xFF690005)

val AlabasterBackground = Color(0xFFFAF8F7)
val PureCardSurface = Color(0xFFFFFFFF)
val AlabasterSurfaceVariant = Color(0xFFF2ECEB)
val AlabasterOutline = Color(0xFFE5DEDD)
val InkPrimary = Color(0xFF1A1C1E)
val InkSecondary = Color(0xFF5A5F66)

// Dark Mode Slate Palette
val CrimsonNight = Color(0xFFFF897D)
val CrimsonNightContainer = Color(0xFF681214)
val OnCrimsonNightContainer = Color(0xFFFFDAD6)
val SlateBackground = Color(0xFF101215)
val SlateSurface = Color(0xFF181B20)
val SlateSurfaceVariant = Color(0xFF23272F)
val SlateOutline = Color(0xFF323741)
val InkDarkPrimary = Color(0xFFF1EFEF)
val InkDarkSecondary = Color(0xFFB5BAC2)

@Immutable
data class AppSemanticColors(
    val whatsappGreen: Color,
    val onWhatsappGreen: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val successBorder: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val warningBorder: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val infoBorder: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val dangerBorder: Color,
    val subtleSurface: Color,
    val cardBorder: Color
)

val LightSemanticColors = AppSemanticColors(
    whatsappGreen = Color(0xFF1EAE56),
    onWhatsappGreen = Color.White,
    successContainer = Color(0xFFECFDF3),
    onSuccessContainer = Color(0xFF146C38),
    successBorder = Color(0xFFAAE4C0),
    warningContainer = Color(0xFFFFF8EB),
    onWarningContainer = Color(0xFF8A4B00),
    warningBorder = Color(0xFFFCD99B),
    infoContainer = Color(0xFFEFF6FF),
    onInfoContainer = Color(0xFF1E40AF),
    infoBorder = Color(0xFFBFDBFE),
    dangerContainer = Color(0xFFFEF2F2),
    onDangerContainer = Color(0xFF991B1B),
    dangerBorder = Color(0xFFFECACA),
    subtleSurface = Color(0xFFF6F3F2),
    cardBorder = Color(0xFFE6E0DE)
)

val DarkSemanticColors = AppSemanticColors(
    whatsappGreen = Color(0xFF22C55E),
    onWhatsappGreen = Color(0xFF042611),
    successContainer = Color(0xFF122C1D),
    onSuccessContainer = Color(0xFF86EFAC),
    successBorder = Color(0xFF1F4D33),
    warningContainer = Color(0xFF2B2110),
    onWarningContainer = Color(0xFFFCD34D),
    warningBorder = Color(0xFF4D3918),
    infoContainer = Color(0xFF13223A),
    onInfoContainer = Color(0xFF93C5FD),
    infoBorder = Color(0xFF1F3B66),
    dangerContainer = Color(0xFF331517),
    onDangerContainer = Color(0xFFFCA5A5),
    dangerBorder = Color(0xFF5C2327),
    subtleSurface = Color(0xFF1F232A),
    cardBorder = Color(0xFF2F343E)
)

val LocalAppSemanticColors = staticCompositionLocalOf { LightSemanticColors }
