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

@Immutable
data class SemanticVerdictColors(
  val haramAccent: Color,
  val haramContainer: Color,
  val onHaramContainer: Color,
  val mushboohAccent: Color,
  val mushboohContainer: Color,
  val onMushboohContainer: Color,
  val halalAccent: Color,
  val halalContainer: Color,
  val onHalalContainer: Color,
)

private val LightSemanticColors =
  SemanticVerdictColors(
    haramAccent = HaramRedLight,
    haramContainer = HaramContainerLight,
    onHaramContainer = HaramOnContainerLight,
    mushboohAccent = MushboohAmberLight,
    mushboohContainer = MushboohContainerLight,
    onMushboohContainer = MushboohOnContainerLight,
    halalAccent = HalalGreenLight,
    halalContainer = HalalContainerLight,
    onHalalContainer = HalalOnContainerLight,
  )

private val DarkSemanticColors =
  SemanticVerdictColors(
    haramAccent = HaramRedDark,
    haramContainer = HaramContainerDark,
    onHaramContainer = HaramOnContainerDark,
    mushboohAccent = MushboohAmberDark,
    mushboohContainer = MushboohContainerDark,
    onMushboohContainer = MushboohOnContainerDark,
    halalAccent = HalalGreenDark,
    halalContainer = HalalContainerDark,
    onHalalContainer = HalalOnContainerDark,
  )

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme =
  lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = SageSecondary,
    onSecondary = SageOnSecondary,
    secondaryContainer = SageSecondaryContainer,
    onSecondaryContainer = SageOnSecondaryContainer,
    tertiary = GoldTertiary,
    onTertiary = GoldOnTertiary,
    tertiaryContainer = GoldTertiaryContainer,
    onTertiaryContainer = GoldOnTertiaryContainer,
    background = IvoryBackground,
    onBackground = ForestOnSurface,
    surface = IvorySurface,
    onSurface = ForestOnSurface,
    surfaceVariant = SageSurfaceVariant,
    onSurfaceVariant = ForestOnSurfaceVariant,
    outline = SoftOutline,
    error = HaramRedLight,
    onError = Color.White,
    errorContainer = HaramContainerLight,
    onErrorContainer = HaramOnContainerLight,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = MintOnPrimaryDark,
    primaryContainer = MintPrimaryContainerDark,
    onPrimaryContainer = MintOnPrimaryContainerDark,
    secondary = SageSecondaryDark,
    onSecondary = SageOnSecondaryDark,
    secondaryContainer = SageSecondaryContainerDark,
    onSecondaryContainer = SageOnSecondaryContainerDark,
    tertiary = GoldTertiaryDark,
    onTertiary = GoldOnTertiaryDark,
    tertiaryContainer = GoldTertiaryContainerDark,
    onTertiaryContainer = GoldOnTertiaryContainerDark,
    background = SlateBackgroundDark,
    onBackground = MintOnSurfaceDark,
    surface = SlateSurfaceDark,
    onSurface = MintOnSurfaceDark,
    surfaceVariant = SlateSurfaceVariantDark,
    onSurfaceVariant = MintOnSurfaceVariantDark,
    outline = DarkOutline,
    error = HaramRedDark,
    onError = Color(0xFF420606),
    errorContainer = HaramContainerDark,
    onErrorContainer = HaramOnContainerDark,
  )

private val IsItHalalShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun IsItHalalTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

  CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = IsItHalalTypography,
      shapes = IsItHalalShapes,
      content = content,
    )
  }
}
