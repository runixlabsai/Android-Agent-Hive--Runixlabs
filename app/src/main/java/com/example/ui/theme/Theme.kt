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

private val DarkColorScheme =
  darkColorScheme(
    primary = HiveAmberPrimary,
    onPrimary = HiveObsidian,
    primaryContainer = HiveAmberDark,
    onPrimaryContainer = HiveTextPrimary,
    secondary = HiveCyanAccent,
    onSecondary = HiveObsidian,
    secondaryContainer = HiveSurfaceCardElevated,
    onSecondaryContainer = HiveCyanAccent,
    tertiary = HiveStatusRunning,
    background = HiveObsidian,
    onBackground = HiveTextPrimary,
    surface = HiveSurfaceDark,
    onSurface = HiveTextPrimary,
    surfaceVariant = HiveSurfaceCard,
    onSurfaceVariant = HiveTextSecondary,
    outline = HiveBorder,
    outlineVariant = HiveBorderActive
  )

private val LightColorScheme = DarkColorScheme // Android-Agent-Hive--Runixlabs is a specialized dark edge terminal UI

@Composable
fun AndroidAgentHiveTheme(
  darkTheme: Boolean = true, // Default to cybernetic dark for terminal/edge ops
  dynamicColor: Boolean = false, // Keep high-contrast cyber theme intact
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

