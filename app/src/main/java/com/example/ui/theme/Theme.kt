package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CinemaColorScheme = darkColorScheme(
    primary = CinemaRed,
    onPrimary = Color.White,
    primaryContainer = CinemaSurfaceVariant,
    onPrimaryContainer = CinemaGold,
    secondary = CinemaGold,
    onSecondary = CinemaBlack,
    secondaryContainer = CinemaSurface,
    onSecondaryContainer = CinemaGold,
    tertiary = CinemaCyan,
    background = CinemaBlack,
    onBackground = TextWhite,
    surface = CinemaSurface,
    onSurface = TextWhite,
    surfaceVariant = CinemaSurfaceVariant,
    onSurfaceVariant = TextGray,
    outline = CinemaCardBorder
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CinemaColorScheme,
        typography = Typography,
        content = content
    )
}
