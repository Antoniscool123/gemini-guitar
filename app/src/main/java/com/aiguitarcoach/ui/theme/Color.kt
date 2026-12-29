package com.aiguitarcoach.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// AI signature gradient (Gemini-inspired, used sparingly!)
val AiGradientStart = Color(0xFF7CACF8)
val AiGradientMid = Color(0xFFA8A2FF)
val AiGradientEnd = Color(0xFFC58AF9)
val AiGradientColors = listOf(AiGradientStart, AiGradientMid, AiGradientEnd)

// Dark tonal surface hierarchy (Primary theme - never pure #000000)
val DarkBackground = Color(0xFF131314)
val DarkSurfaceContainerLow = Color(0xFF1B1B1D)
val DarkSurfaceContainer = Color(0xFF1E1F20)
val DarkSurfaceContainerHigh = Color(0xFF282A2C)
val DarkSurfaceContainerHighest = Color(0xFF333537)
val DarkOutlineVariant = Color(0xFF2C2E30)
val DarkOutline = Color(0xFF444746)
val DarkOnSurface = Color(0xFFE3E3E3)
val DarkOnSurfaceVariant = Color(0xFF9AA0A6)
val DarkSecondaryContainer = Color(0xFF004A77)
val DarkOnSecondaryContainer = Color(0xFFC2E7FF)
val DarkError = Color(0xFFF2B8B5)
val DarkErrorContainer = Color(0xFF5A1E1E)
val DarkFloatingNavBackground = Color(0xE01E1F20) // ~88% opacity

// Light tonal surface hierarchy
val LightBackground = Color(0xFFF8F9FA)
val LightSurfaceContainerLow = Color(0xFFF1F3F4)
val LightSurfaceContainer = Color(0xFFFFFFFF)
val LightSurfaceContainerHigh = Color(0xFFEEF2F6)
val LightSurfaceContainerHighest = Color(0xFFE3E8EE)
val LightOutlineVariant = Color(0xFFE0E3E7)
val LightOutline = Color(0xFFC4C7C5)
val LightOnSurface = Color(0xFF1F1F1F)
val LightOnSurfaceVariant = Color(0xFF5F6368)
val LightSecondaryContainer = Color(0xFFC2E7FF)
val LightOnSecondaryContainer = Color(0xFF001D35)
val LightError = Color(0xFFB3261E)
val LightErrorContainer = Color(0xFFF9DEDC)
val LightFloatingNavBackground = Color(0xE6FFFFFF) // ~90% opacity

@Immutable
data class GuitarExtendedColors(
    val accentBlue: Color,
    val aiGlowStart: Color,
    val aiGlowMid: Color,
    val aiGlowEnd: Color,
    val aiGradient: List<Color>,
    val statusGood: Color,
    val statusGoodContainer: Color,
    val statusWarn: Color,
    val statusWarnContainer: Color,
    val statusMiss: Color,
    val statusMissContainer: Color,
    val userBubble: Color,
    val userBubbleText: Color,
    val floatingNavBackground: Color,
    val fretboardWood: Color,
    val fretWire: Color,
    val stringLine: Color,
    val hairline: Color
)

val DarkGuitarColors = GuitarExtendedColors(
    accentBlue = Color(0xFF8AB4F8),
    aiGlowStart = AiGradientStart,
    aiGlowMid = AiGradientMid,
    aiGlowEnd = AiGradientEnd,
    aiGradient = AiGradientColors,
    statusGood = Color(0xFF81C995),
    statusGoodContainer = Color(0xFF1E3A2A),
    statusWarn = Color(0xFFFDD663),
    statusWarnContainer = Color(0xFF3E3418),
    statusMiss = Color(0xFFF28B82),
    statusMissContainer = Color(0xFF442220),
    userBubble = DarkSurfaceContainerHigh,
    userBubbleText = DarkOnSurface,
    floatingNavBackground = DarkFloatingNavBackground,
    fretboardWood = Color(0xFF1B1C1E),
    fretWire = Color(0xFF3A3D40),
    stringLine = Color(0xFF6B7075),
    hairline = DarkOutlineVariant
)

val LightGuitarColors = GuitarExtendedColors(
    accentBlue = Color(0xFF1A73E8),
    aiGlowStart = Color(0xFF4285F4),
    aiGlowMid = Color(0xFF7B61FF),
    aiGlowEnd = Color(0xFF9334E6),
    aiGradient = listOf(Color(0xFF4285F4), Color(0xFF7B61FF), Color(0xFF9334E6)),
    statusGood = Color(0xFF137333),
    statusGoodContainer = Color(0xFFE6F4EA),
    statusWarn = Color(0xFFB06000),
    statusWarnContainer = Color(0xFFFEF7E0),
    statusMiss = Color(0xFFC5221F),
    statusMissContainer = Color(0xFFFCE8E6),
    userBubble = Color(0xFFE8EEF5),
    userBubbleText = LightOnSurface,
    floatingNavBackground = LightFloatingNavBackground,
    fretboardWood = Color(0xFFF1F3F4),
    fretWire = Color(0xFFC4C7C5),
    stringLine = Color(0xFF80868B),
    hairline = LightOutlineVariant
)
