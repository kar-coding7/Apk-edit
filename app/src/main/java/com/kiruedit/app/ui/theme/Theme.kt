package com.kiruedit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val KiruTeal = Color(0xFF0D5C56)
val KiruTealContainer = Color(0xFFD5F0EC)
val KiruOnTealContainer = Color(0xFF06332F)
val KiruSlate = Color(0xFF435B58)
val KiruAmber = Color(0xFFB45309)
val KiruAmberContainer = Color(0xFFFEF3C7)
val KiruBackground = Color(0xFFF6F8F7)
val KiruSurface = Color(0xFFFFFFFF)
val KiruSurfaceVariant = Color(0xFFEAF0EE)
val KiruTextPrimary = Color(0xFF14211F)
val KiruTextSecondary = Color(0xFF526663)
val KiruBorder = Color(0xFFD2DFDC)
val KiruError = Color(0xFFB42318)
val KiruErrorContainer = Color(0xFFFEE4E2)

private val LightColors = lightColorScheme(
    primary = KiruTeal,
    onPrimary = Color.White,
    primaryContainer = KiruTealContainer,
    onPrimaryContainer = KiruOnTealContainer,
    secondary = KiruSlate,
    onSecondary = Color.White,
    background = KiruBackground,
    onBackground = KiruTextPrimary,
    surface = KiruSurface,
    onSurface = KiruTextPrimary,
    surfaceVariant = KiruSurfaceVariant,
    onSurfaceVariant = KiruTextSecondary,
    outline = KiruBorder,
    error = KiruError,
    errorContainer = KiruErrorContainer,
    onErrorContainer = Color(0xFF7A271A)
)

@Composable
fun KiruEditTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
