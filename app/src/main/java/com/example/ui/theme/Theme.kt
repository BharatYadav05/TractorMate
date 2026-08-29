package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = TractorOrangeDark,
    onPrimary = Color(0xFF2B1000),
    primaryContainer = Color(0xFF522200),
    onPrimaryContainer = Color(0xFFFFDBC9),
    secondary = TractorOrangeVariantDark,
    onSecondary = Color(0xFF2B1000),
    secondaryContainer = Color(0xFF3A3836),
    onSecondaryContainer = Color(0xFFE6E1E0),
    tertiary = SlateGreyDark,
    onTertiary = Color(0xFF1B2327),
    background = BackgroundDark,
    onBackground = Color(0xFFF0F0F0),
    surface = SurfaceDark,
    onSurface = Color(0xFFF0F0F0),
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = Color(0xFFD0D0D0)
  )

private val LightColorScheme =
  lightColorScheme(
    primary = TractorOrangeLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC8),
    onPrimaryContainer = Color(0xFF351000),
    secondary = TractorOrangeVariantLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0B2),
    onSecondaryContainer = Color(0xFF2E1500),
    tertiary = SlateGreyLight,
    onTertiary = Color.White,
    background = BackgroundLight,
    onBackground = Color(0xFF1C1B1F),
    surface = SurfaceLight,
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = Color(0xFF49454F)
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Set default dynamicColor = false so the app consistently uses our brand Orange color scheme
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
