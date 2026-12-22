package com.caltrack.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MacroColors(
  val calorie: Color,
  val calorieContainer: Color,
  val calorieBorder: Color,
  val protein: Color,
  val proteinContainer: Color,
  val proteinBorder: Color,
  val elevatedSurface: Color,
)

val LocalMacroColors = staticCompositionLocalOf {
  MacroColors(
    calorie = SolarEmber,
    calorieContainer = SolarEmberContainer,
    calorieBorder = SolarEmberBorder,
    protein = ElectricMint,
    proteinContainer = ElectricMintContainer,
    proteinBorder = ElectricMintBorder,
    elevatedSurface = GraphiteElevated,
  )
}

private val CalTrackDarkColorScheme =
  darkColorScheme(
    primary = ElectricMint,
    onPrimary = OnElectricMint,
    primaryContainer = ElectricMintContainer,
    onPrimaryContainer = ElectricMint,
    secondary = SkyAccent,
    onSecondary = Color(0xFF061E33),
    secondaryContainer = Color(0xFF12263A),
    onSecondaryContainer = SkyAccent,
    tertiary = SolarEmber,
    onTertiary = Color(0xFF2B0F04),
    tertiaryContainer = SolarEmberContainer,
    onTertiaryContainer = SolarEmber,
    background = ObsidianCanvas,
    onBackground = IceWhite,
    surface = CarbonSurface,
    onSurface = IceWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = CoolSlate,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = CarbonSurface,
    surfaceContainerHigh = GraphiteElevated,
    surfaceContainerHighest = Color(0xFF222B3A),
    outline = MutedSlate,
    outlineVariant = SteelBorder,
    error = RoseError,
    onError = Color(0xFF33060C),
    errorContainer = RoseErrorContainer,
    onErrorContainer = OnRoseErrorContainer,
  )

@Composable
fun CalTrackTheme(content: @Composable () -> Unit) {
  val macroColors =
    MacroColors(
      calorie = SolarEmber,
      calorieContainer = SolarEmberContainer,
      calorieBorder = SolarEmberBorder,
      protein = ElectricMint,
      proteinContainer = ElectricMintContainer,
      proteinBorder = ElectricMintBorder,
      elevatedSurface = GraphiteElevated,
    )

  CompositionLocalProvider(LocalMacroColors provides macroColors) {
    MaterialTheme(
      colorScheme = CalTrackDarkColorScheme,
      typography = Typography,
      content = content,
    )
  }
}
