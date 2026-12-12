package com.example.samsungremote.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * A quiet, near-monochrome palette with one accent.
 *
 * background            the screen
 * surfaceContainer      large quiet areas (touchpad, D-pad ring, status)
 * secondaryContainer    keys
 * primary               the single accent: OK, the selected mode, links
 * error                 power
 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CB0FF),
    onPrimary = Color(0xFF06121F),
    primaryContainer = Color(0xFF16263B),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondaryContainer = Color(0xFF1D2026),
    onSecondaryContainer = Color(0xFFE8EAEE),
    error = Color(0xFFFF6259),
    errorContainer = Color(0xFF2A1615),
    onErrorContainer = Color(0xFFFF6259),
    background = Color(0xFF0A0B0D),
    onBackground = Color(0xFFE8EAEE),
    surface = Color(0xFF0A0B0D),
    onSurface = Color(0xFFE8EAEE),
    onSurfaceVariant = Color(0xFF8B909A),
    surfaceContainerLow = Color(0xFF111316),
    surfaceContainer = Color(0xFF131519),
    surfaceContainerHigh = Color(0xFF1D2026),
    surfaceContainerHighest = Color(0xFF272B32),
    outline = Color(0xFF3A3F48),
    outlineVariant = Color(0xFF262A31),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2ECFF),
    onPrimaryContainer = Color(0xFF0B2A66),
    secondaryContainer = Color(0xFFFFFFFF),
    onSecondaryContainer = Color(0xFF14161A),
    error = Color(0xFFE5392F),
    errorContainer = Color(0xFFFDECEA),
    onErrorContainer = Color(0xFFE5392F),
    background = Color(0xFFF1F2F5),
    onBackground = Color(0xFF14161A),
    surface = Color(0xFFF1F2F5),
    onSurface = Color(0xFF14161A),
    onSurfaceVariant = Color(0xFF6A707B),
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFE7E9ED),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFDDE0E6),
    outline = Color(0xFFB4B9C2),
    outlineVariant = Color(0xFFD9DCE2),
)

@Composable
fun SamsungRemoteTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
