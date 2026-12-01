package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val StudioLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceDim = LightSurfaceDim,
    surfaceBright = LightSurfaceBright,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary,
)

private val StudioDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary,
)

val PebbleShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Immutable
data class StudioGlassColors(
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassInnerSurface: Color,
    val glassBorder: Color,
    val glassSheen: Color,
    val success: Color,
    val warning: Color,
    val isDark: Boolean,
)

val LocalStudioGlass = staticCompositionLocalOf {
    StudioGlassColors(
        glassSurface = LightSurfaceContainerLowest.copy(alpha = 0.85f),
        glassSurfaceElevated = LightSurfaceContainerLowest.copy(alpha = 0.92f),
        glassInnerSurface = LightSurfaceContainerLow.copy(alpha = 0.85f),
        glassBorder = LightOutlineVariant,
        glassSheen = Color.White.copy(alpha = 0.55f),
        success = StudioSuccess,
        warning = StudioWarning,
        isDark = false,
    )
}

@Composable
fun HardikAudioTheme(
    themeMode: ThemeMode = ThemeMode.AUTO,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.AUTO -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDark) StudioDarkColorScheme else StudioLightColorScheme
    val glassColors = if (useDark) {
        StudioGlassColors(
            glassSurface = DarkSurfaceContainerLowest.copy(alpha = 0.82f),
            glassSurfaceElevated = DarkSurfaceContainerLow.copy(alpha = 0.90f),
            glassInnerSurface = DarkSurfaceContainerLow.copy(alpha = 0.85f),
            glassBorder = DarkOutlineVariant,
            glassSheen = Color.White.copy(alpha = 0.09f),
            success = StudioSuccessDark,
            warning = StudioWarningDark,
            isDark = true,
        )
    } else {
        StudioGlassColors(
            glassSurface = LightSurfaceContainerLowest.copy(alpha = 0.85f),
            glassSurfaceElevated = LightSurfaceContainerLowest.copy(alpha = 0.92f),
            glassInnerSurface = LightSurfaceContainerLow.copy(alpha = 0.88f),
            glassBorder = LightOutlineVariant,
            glassSheen = Color.White.copy(alpha = 0.60f),
            success = StudioSuccess,
            warning = StudioWarning,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalStudioGlass provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HardikTypography,
            shapes = PebbleShapes,
            content = content,
        )
    }
}
