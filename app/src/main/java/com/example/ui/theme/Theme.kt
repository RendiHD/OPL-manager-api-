package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = Ps2Primary,
    secondary = Ps2Secondary,
    tertiary = Ps2Secondary,
    background = Ps2Background,
    surface = Ps2Surface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = Ps2TextPrimary,
    onSurface = Ps2TextPrimary,
    error = Ps2Error
  )

private val LightColorScheme = DarkColorScheme // Force dark theme for PS2 aesthetic

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  // Dynamic color disabled to keep the aesthetic
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
