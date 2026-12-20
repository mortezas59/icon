package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val AtelierColorScheme = darkColorScheme(
    primary = IvoryCream,
    onPrimary = Color(0xFF1A1713),
    primaryContainer = LeatherElevated,
    onPrimaryContainer = IvoryCream,
    secondary = CrimsonAccent,
    onSecondary = Color(0xFFFFF8F5),
    secondaryContainer = CrimsonSoft,
    onSecondaryContainer = Color(0xFFFFD8D2),
    tertiary = ForestSuccess,
    onTertiary = Color(0xFFF6FFF3),
    tertiaryContainer = ForestSoft,
    onTertiaryContainer = Color(0xFFCDEEC4),
    background = CharcoalCanvas,
    onBackground = IvoryCream,
    surface = EspressoSurface,
    onSurface = IvoryCream,
    surfaceVariant = LeatherCard,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerLowest = Color(0xFF0E0D0B),
    surfaceContainerLow = EspressoSurface,
    surfaceContainer = LeatherCard,
    surfaceContainerHigh = LeatherElevated,
    surfaceContainerHighest = LeatherHighest,
    outline = WarmBorder,
    outlineVariant = WarmBorderSubtle,
    error = ErrorRed,
    onError = Color(0xFF2B0805),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD4)
)

private val AtelierShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun IconProTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = AtelierColorScheme,
            typography = AppTypography,
            shapes = AtelierShapes,
            content = content
        )
    }
}
