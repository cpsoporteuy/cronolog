package com.example.ui.theme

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

@Immutable
data class CronoLogColors(
    val isDark: Boolean,
    val canvas: Color,
    val panelSurface: Color,
    val stageBg: Color,
    val gridLine: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val subtleBorder: Color,
    val defaultCardSurface: Color
)

private val DarkCronoColors = CronoLogColors(
    isDark = true,
    canvas = DarkCanvas,
    panelSurface = DarkPanelSurface,
    stageBg = DarkStageBg,
    gridLine = DarkGridLine,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    subtleBorder = DarkSubtleBorder,
    defaultCardSurface = DarkDefaultSurface
)

private val LightCronoColors = CronoLogColors(
    isDark = false,
    canvas = LightCanvas,
    panelSurface = LightPanelSurface,
    stageBg = LightStageBg,
    gridLine = LightGridLine,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    subtleBorder = LightSubtleBorder,
    defaultCardSurface = LightDefaultSurface
)

val LocalCronoColors = staticCompositionLocalOf { DarkCronoColors }

private val DarkMaterialScheme = darkColorScheme(
    primary = DarkTextPrimary,
    onPrimary = DarkCanvas,
    secondary = DarkTextSecondary,
    onSecondary = DarkCanvas,
    error = RecordRedBright,
    onError = Color.White,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkPanelSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkStageBg,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkSubtleBorder,
    outlineVariant = DarkSubtleBorder
)

private val LightMaterialScheme = lightColorScheme(
    primary = LightTextPrimary,
    onPrimary = LightPanelSurface,
    secondary = LightTextSecondary,
    onSecondary = LightPanelSurface,
    error = RecordRed,
    onError = Color.White,
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightPanelSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightStageBg,
    onSurfaceVariant = LightTextSecondary,
    outline = LightSubtleBorder,
    outlineVariant = LightSubtleBorder
)

private val CronoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CronoLogTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val cronoColors = if (darkTheme) DarkCronoColors else LightCronoColors
    val materialScheme = if (darkTheme) DarkMaterialScheme else LightMaterialScheme

    CompositionLocalProvider(LocalCronoColors provides cronoColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = CronoLogTypography,
            shapes = CronoShapes,
            content = content
        )
    }
}
