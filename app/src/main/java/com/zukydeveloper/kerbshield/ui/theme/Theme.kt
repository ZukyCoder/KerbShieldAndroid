package com.zukydeveloper.kerbshield.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = AccentForestGreen,
    onPrimary = Color.White,
    secondary = AccentForestGreen,
    onSecondary = Color.White,
    tertiary = SystemGreenLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentForestGreen,
    onPrimary = Color.White,
    secondary = AccentForestGreen,
    onSecondary = Color.White,
    tertiary = SystemGreenDark,
)

@Composable
fun KerbShieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        // Dynamic color is deliberately disabled so the brand identity is preserved.
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}
