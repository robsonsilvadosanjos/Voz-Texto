package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = BrandBlueDark,
    onPrimary = Color(0xFF002D73),
    primaryContainer = Color(0xFF1A3461),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = BrandIndigoDark,
    onSecondary = Color(0xFF1B1F68),
    secondaryContainer = Color(0xFF282D5C),
    onSecondaryContainer = Color(0xFFE0E2FF),
    tertiary = BrandCyanDark,
    onTertiary = Color(0xFF00354A),
    background = SurfaceCanvasDark,
    onBackground = InkPrimaryDark,
    surface = SurfaceCardDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = InkSecondaryDark,
    surfaceContainerLowest = Color(0xFF080E1A),
    surfaceContainerLow = Color(0xFF0F1728),
    surfaceContainer = SurfaceCardDark,
    surfaceContainerHigh = Color(0xFF1A253D),
    surfaceContainerHighest = SurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = Color(0xFF1E2B45),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF4C1414),
    onErrorContainer = Color(0xFFFECACA),
)

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandSkyTint,
    onPrimaryContainer = BrandBlueDeep,
    secondary = BrandIndigo,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEEF0FF),
    onSecondaryContainer = Color(0xFF2E3192),
    tertiary = BrandCyan,
    onTertiary = Color.White,
    background = SurfaceCanvasLight,
    onBackground = InkPrimaryLight,
    surface = SurfaceCardLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F9FD),
    surfaceContainer = Color(0xFFF0F4FB),
    surfaceContainerHigh = Color(0xFFE8EEF8),
    surfaceContainerHighest = Color(0xFFDEE6F4),
    outline = OutlineLight,
    outlineVariant = Color(0xFFE7ECF5),
    error = ErrorCoral,
    onError = Color.White,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

private val VozTextoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun VozTextoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VozTextoTypography,
        shapes = VozTextoShapes,
        content = content,
    )
}
