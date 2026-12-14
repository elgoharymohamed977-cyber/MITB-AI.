package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MitbDarkColorScheme = darkColorScheme(
    primary = MitbCyan,
    onPrimary = MitbOnCyan,
    primaryContainer = MitbCyanContainer,
    onPrimaryContainer = MitbCyan,
    secondary = MitbMint,
    onSecondary = MitbOnCyan,
    secondaryContainer = MitbMintContainer,
    onSecondaryContainer = MitbMint,
    tertiary = MitbAmber,
    onTertiary = MitbNavyDeep,
    tertiaryContainer = MitbAmberContainer,
    onTertiaryContainer = MitbAmber,
    background = MitbNavyDeep,
    onBackground = MitbDarkText,
    surface = MitbNavySurface,
    onSurface = MitbDarkText,
    surfaceVariant = MitbNavyCard,
    onSurfaceVariant = MitbDarkTextMuted,
    surfaceContainerLowest = MitbNavyDeep,
    surfaceContainerLow = MitbNavySurface,
    surfaceContainer = MitbNavyCard,
    surfaceContainerHigh = MitbNavyElevated,
    outline = MitbOutlineDark,
    error = MitbCoralError,
    errorContainer = MitbCoralContainer,
    onErrorContainer = MitbCoralError
)

private val MitbLightColorScheme = lightColorScheme(
    primary = MitbLightPrimary,
    onPrimary = MitbLightSurface,
    primaryContainer = MitbLightPrimaryContainer,
    onPrimaryContainer = MitbNavyDeep,
    secondary = MitbMint,
    onSecondary = MitbLightSurface,
    secondaryContainer = MitbLightSurfaceVariant,
    onSecondaryContainer = MitbNavyDeep,
    tertiary = MitbAmber,
    onTertiary = MitbLightSurface,
    background = MitbLightBackground,
    onBackground = MitbLightText,
    surface = MitbLightSurface,
    onSurface = MitbLightText,
    surfaceVariant = MitbLightSurfaceVariant,
    onSurfaceVariant = MitbLightTextMuted,
    surfaceContainerLowest = MitbLightSurface,
    surfaceContainerLow = MitbLightBackground,
    surfaceContainer = MitbLightSurfaceVariant,
    outline = MitbOutlineLight,
    error = MitbCoralError
)

val MitbShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MitbTheme(
    darkTheme: Boolean = true,
    useSystemTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = if (useSystemTheme) isSystemInDarkTheme() else darkTheme
    val colorScheme = if (isDark) MitbDarkColorScheme else MitbLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = MitbShapes,
        content = content
    )
}
