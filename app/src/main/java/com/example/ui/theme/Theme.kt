package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeMode

val SonoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private fun buildAmoledDarkScheme(primary: Color, secondary: Color): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = if (primary.luminance() > 0.45f) Color(0xFF041318) else Color.White,
    primaryContainer = primary.copy(alpha = 0.18f),
    onPrimaryContainer = primary,
    secondary = secondary,
    onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF100720) else Color.White,
    secondaryContainer = secondary.copy(alpha = 0.22f),
    onSecondaryContainer = secondary,
    tertiary = PulseMagenta,
    background = AmoledBackground,
    onBackground = AmoledOnSurface,
    surface = AmoledSurface,
    onSurface = AmoledOnSurface,
    surfaceVariant = AmoledSurfaceContainerHigh,
    onSurfaceVariant = AmoledOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF050609),
    surfaceContainerLow = AmoledSurfaceContainerLow,
    surfaceContainer = AmoledSurfaceContainer,
    surfaceContainerHigh = AmoledSurfaceContainerHigh,
    surfaceContainerHighest = AmoledSurfaceContainerHighest,
    outline = AmoledOutline,
    outlineVariant = AmoledOutlineVariant,
    error = ErrorRose,
    onError = Color(0xFF28020A)
)

private fun buildStandardDarkScheme(primary: Color, secondary: Color): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = if (primary.luminance() > 0.45f) Color(0xFF041318) else Color.White,
    primaryContainer = primary.copy(alpha = 0.18f),
    onPrimaryContainer = primary,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondary.copy(alpha = 0.22f),
    onSecondaryContainer = secondary,
    tertiary = PulseMagenta,
    background = DarkBackground,
    onBackground = AmoledOnSurface,
    surface = DarkSurface,
    onSurface = AmoledOnSurface,
    surfaceVariant = DarkSurfaceContainerHigh,
    onSurfaceVariant = AmoledOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0C0E14),
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = AmoledOutline,
    outlineVariant = AmoledOutlineVariant,
    error = ErrorRose,
    onError = Color(0xFF28020A)
)

private fun buildLightScheme(primary: Color, secondary: Color): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = primary.copy(alpha = 0.12f),
    onPrimaryContainer = primary,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondary.copy(alpha = 0.12f),
    onSecondaryContainer = secondary,
    tertiary = PulseMagenta,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainerHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun SonoraTheme(
    themeMode: ThemeMode = ThemeMode.AMOLED,
    dynamicPrimary: Color? = null,
    dynamicSecondary: Color? = null,
    content: @Composable () -> Unit
) {
    val isLight = themeMode == ThemeMode.LIGHT
    val primary = dynamicPrimary ?: if (isLight) LightPrimary else ElectricCyan
    val secondary = dynamicSecondary ?: if (isLight) LightSecondary else ElectricViolet

    val colorScheme = when (themeMode) {
        ThemeMode.AMOLED -> buildAmoledDarkScheme(primary, secondary)
        ThemeMode.DARK -> buildStandardDarkScheme(primary, secondary)
        ThemeMode.LIGHT -> buildLightScheme(primary, secondary)
        ThemeMode.DYNAMIC -> buildAmoledDarkScheme(
            primary = dynamicPrimary ?: ElectricCyan,
            secondary = dynamicSecondary ?: ElectricViolet
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = isLight
            controller.isAppearanceLightNavigationBars = isLight
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SonoraTypography,
        shapes = SonoraShapes,
        content = content
    )
}
