package com.hearth.android.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val HearthAmber = Color(0xFFE07A38)
val HearthAmberDark = Color(0xFFF49A5E)
val HearthCharcoal = Color(0xFF141218)
val HearthSurfaceDark = Color(0xFF1E1B24)
val HearthOnDark = Color(0xFFF3EDF7)

private val DarkColorScheme =
    darkColorScheme(
        primary = HearthAmberDark,
        onPrimary = Color(0xFF3E1800),
        primaryContainer = Color(0xFF5D2900),
        onPrimaryContainer = Color(0xFFFFDCC5),
        secondary = Color(0xFFD7C2B8),
        background = HearthCharcoal,
        onBackground = HearthOnDark,
        surface = HearthSurfaceDark,
        onSurface = HearthOnDark,
    )

private val LightColorScheme =
    lightColorScheme(
        primary = HearthAmber,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDCC5),
        onPrimaryContainer = Color(0xFF331200),
        secondary = Color(0xFF6B5B51),
        background = Color(0xFFFFFBF8),
        onBackground = Color(0xFF1E1B18),
        surface = Color(0xFFFFF8F4),
        onSurface = Color(0xFF1E1B18),
    )

@Composable
fun HearthTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content,
    )
}
