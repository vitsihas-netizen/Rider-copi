package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalNeonPalette = staticCompositionLocalOf { NeonThemes.first() }

@Composable
fun NeonRiderTheme(
  palette: NeonThemePalette = NeonThemes.first(),
  content: @Composable () -> Unit,
) {
  val colorScheme = darkColorScheme(
    primary = palette.primary,
    onPrimary = Color(0xFF050711),
    primaryContainer = palette.horizonGlow,
    onPrimaryContainer = palette.accent,
    secondary = palette.secondary,
    onSecondary = Color(0xFF050711),
    tertiary = palette.gem,
    background = palette.bgTop,
    onBackground = palette.accent,
    surface = palette.surfaceCard,
    onSurface = palette.accent,
    surfaceVariant = palette.trackFill,
    onSurfaceVariant = palette.accent.copy(alpha = 0.72f),
    error = palette.hazard,
    onError = Color.White,
  )

  CompositionLocalProvider(LocalNeonPalette provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = NeonTypography,
      content = content,
    )
  }
}
