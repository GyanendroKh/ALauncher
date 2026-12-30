package com.gyanendrokh.alauncher.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

// Always dark: the launcher draws on top of the wallpaper, dimmed by a black scrim. The only colors
// are those of the wallpaper and the icons. Every role is set, as the defaults are tinted purple.
private val DarkColorPalette = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Gray700,
    onPrimaryContainer = Color.White,
    inversePrimary = Gray700,
    secondary = Gray300,
    onSecondary = Color.Black,
    secondaryContainer = Gray700,
    onSecondaryContainer = Color.White,
    tertiary = Gray300,
    onTertiary = Color.Black,
    tertiaryContainer = Gray700,
    onTertiaryContainer = Color.White,
    background = Color.Transparent,
    onBackground = Color.White,
    surface = Gray900,
    onSurface = Color.White,
    surfaceVariant = Gray750,
    onSurfaceVariant = Gray300,
    surfaceTint = Color.White,
    inverseSurface = Gray100,
    inverseOnSurface = Gray900,
    error = Red300,
    onError = Color.Black,
    errorContainer = Red900,
    onErrorContainer = Red300,
    outline = Gray500,
    outlineVariant = Gray700,
    scrim = Color.Black,
    surfaceBright = Gray700,
    surfaceDim = Gray950,
    surfaceContainerLowest = Gray950,
    surfaceContainerLow = Gray900,
    surfaceContainer = Gray850,
    surfaceContainerHigh = Gray800,
    surfaceContainerHighest = Gray750
)

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColorPalette, typography = Typography) {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}
