package com.caltrack.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MacroColors(
  val calorie: Color,
  val calorieContainer: Color,
  val protein: Color,
  val proteinContainer: Color,
)

val LocalMacroColors = staticCompositionLocalOf {
  MacroColors(
    calorie = CalorieAccentLight,
    calorieContainer = CalorieContainerLight,
    protein = ProteinAccentLight,
    proteinContainer = ProteinContainerLight,
  )
}

private val LightColorScheme =
  lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outlineVariant = OutlineVariantLight,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outlineVariant = OutlineVariantDark,
  )

@Composable
fun CalTrackTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val macroColors =
    if (darkTheme) {
      MacroColors(
        calorie = CalorieAccentDark,
        calorieContainer = CalorieContainerDark,
        protein = ProteinAccentDark,
        proteinContainer = ProteinContainerDark,
      )
    } else {
      MacroColors(
        calorie = CalorieAccentLight,
        calorieContainer = CalorieContainerLight,
        protein = ProteinAccentLight,
        proteinContainer = ProteinContainerLight,
      )
    }

  CompositionLocalProvider(LocalMacroColors provides macroColors) {
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
  }
}
