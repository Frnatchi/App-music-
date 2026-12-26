package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = OneUiBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = OneUiBlueContainer,
    onPrimaryContainer = OneUiBlueLight,
    secondary = OneUiViolet,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = OneUiVioletContainer,
    onSecondaryContainer = Color(0xFFD8D2FF),
    tertiary = OneUiCyan,
    onTertiary = Color(0xFF042030),
    tertiaryContainer = OneUiCyanContainer,
    onTertiaryContainer = Color(0xFFB3E8FF),
    error = OneUiRose,
    onError = Color(0xFF3F0B14),
    background = MidnightBg,
    onBackground = DarkOnSurface,
    surface = MidnightSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = MidnightSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightSurfaceLow,
    surfaceContainer = MidnightSurfaceContainer,
    surfaceContainerHigh = MidnightSurfaceHigh,
    surfaceContainerHighest = MidnightSurfaceHighest,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimaryBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = LightSecondaryViolet,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = LightTertiaryCyan,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = Color(0xFF0C4A6E),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    background = AlabasterBg,
    onBackground = LightOnSurface,
    surface = AlabasterSurface,
    onSurface = LightOnSurface,
    surfaceVariant = AlabasterSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = AlabasterSurface,
    surfaceContainerLow = AlabasterSurfaceLow,
    surfaceContainer = AlabasterSurfaceContainer,
    surfaceContainerHigh = AlabasterSurfaceHigh,
    surfaceContainerHighest = AlabasterSurfaceHighest,
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutlineVariant,
)

private val OneUiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SawtMusicTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = OneUiShapes,
        content = content,
    )
}
