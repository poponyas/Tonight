package com.example.tonight.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = PrimaryText,
    secondary = DarkOrange,
    onSecondary = CardBackground,
    tertiaryContainer = SoftGreen,
    onTertiaryContainer = DarkGreen,
    background = ScreenBackground,
    onBackground = PrimaryText,
    surface = CardBackground,
    surfaceVariant = FieldBackground,
    onSurface = PrimaryText,
    onSurfaceVariant = SecondaryText,
    outline = BorderColor,
    error = ErrorColor,
    errorContainer = ErrorBackground,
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
