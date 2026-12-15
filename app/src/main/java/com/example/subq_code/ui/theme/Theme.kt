package com.example.subq_code.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SubQColorScheme = darkColorScheme(
    primary = SubQAccent,
    onPrimary = SubQBlack,
    primaryContainer = SubQAccentSoft,
    onPrimaryContainer = SubQAccent,
    secondary = SubQAccent,
    onSecondary = SubQBlack,
    secondaryContainer = SubQSurfaceHigh,
    onSecondaryContainer = SubQText,
    tertiary = SubQBlue,
    onTertiary = SubQBlack,
    background = SubQCanvas,
    onBackground = SubQText,
    surface = SubQSurface,
    onSurface = SubQText,
    surfaceVariant = SubQSurfaceHigh,
    onSurfaceVariant = SubQMuted,
    outline = SubQBorder,
    outlineVariant = SubQBorder,
    error = SubQError,
    onError = SubQBlack
)

@Composable
fun SubQCodeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SubQColorScheme,
        typography = SubQTypography,
        content = content
    )
}
