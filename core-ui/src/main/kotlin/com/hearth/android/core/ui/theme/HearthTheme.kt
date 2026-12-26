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

val HearthDarkColorScheme =
    darkColorScheme(
        primary = HearthAmberDark,
        onPrimary = Color(0xFF3E1800),
        primaryContainer = Color(0xFF5D2900),
        onPrimaryContainer = Color(0xFFFFDCC5),
        secondary = Color(0xFFD7C2B8),
        onSecondary = Color(0xFF3B2E26),
        secondaryContainer = Color(0xFF52443C),
        onSecondaryContainer = Color(0xFFF3DDD2),
        background = HearthCharcoal,
        onBackground = HearthOnDark,
        surface = HearthSurfaceDark,
        onSurface = HearthOnDark,
        surfaceVariant = Color(0xFF352F2C),
        onSurfaceVariant = Color(0xFFD0C4BC),
        surfaceContainerLowest = Color(0xFF100E13),
        surfaceContainerLow = Color(0xFF1B181F),
        surfaceContainer = Color(0xFF211D23),
        surfaceContainerHigh = Color(0xFF2B262C),
        surfaceContainerHighest = Color(0xFF363034),
        outline = Color(0xFF998E86),
        outlineVariant = Color(0xFF4F4540),
    )

private val LightColorScheme =
    lightColorScheme(
        primary = HearthAmber,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDCC5),
        onPrimaryContainer = Color(0xFF331200),
        secondary = Color(0xFF6B5B51),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF3DDD2),
        onSecondaryContainer = Color(0xFF251912),
        background = Color(0xFFFFFBF8),
        onBackground = Color(0xFF1E1B18),
        surface = Color(0xFFFFF8F4),
        onSurface = Color(0xFF1E1B18),
        surfaceVariant = Color(0xFFF0E6DE),
        onSurfaceVariant = Color(0xFF52453D),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFAF2EC),
        surfaceContainer = Color(0xFFF4ECE5),
        surfaceContainerHigh = Color(0xFFEEE6DF),
        surfaceContainerHighest = Color(0xFFE8E0D9),
        outline = Color(0xFF83756C),
        outlineVariant = Color(0xFFD5C6BC),
    )

@Composable
fun HearthTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) HearthDarkColorScheme else LightColorScheme,
        content = content,
    )
}
