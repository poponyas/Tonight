package com.example.tonight.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = PrimaryText,
    secondary = DarkOrange,
    onSecondary = CardBackground,
    background = ScreenBackground,
    onBackground = PrimaryText,
    surface = CardBackground,
    onSurface = PrimaryText,
    onSurfaceVariant = SecondaryText,
    outline = BorderColor,
    error = ErrorColor,
    onError = CardBackground
)

@Composable
fun TonightTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        content = content
    )
}
