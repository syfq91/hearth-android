package com.hearth.android.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val HearthAmber = Color(0xFFE07A38)
val HearthAmberDark = Color(0xFFF49A5E)
val HearthCharcoal = Color(0xFF171311)
val HearthSurfaceDark = Color(0xFF1E1916)
val HearthOnDark = Color(0xFFF4EAE2)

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
        tertiary = Color(0xFFC6CB94),
        onTertiary = Color(0xFF2F330A),
        tertiaryContainer = Color(0xFF454A1E),
        onTertiaryContainer = Color(0xFFE2E7AE),
        background = HearthCharcoal,
        onBackground = HearthOnDark,
        surface = HearthSurfaceDark,
        onSurface = HearthOnDark,
        surfaceVariant = Color(0xFF352F2C),
        onSurfaceVariant = Color(0xFFD0C4BC),
        surfaceContainerLowest = Color(0xFF120E0C),
        surfaceContainerLow = Color(0xFF1C1714),
        surfaceContainer = Color(0xFF231D1A),
        surfaceContainerHigh = Color(0xFF2D2622),
        surfaceContainerHighest = Color(0xFF38302B),
        outline = Color(0xFF998E86),
        outlineVariant = Color(0xFF73655D),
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
        tertiary = Color(0xFF5D6234),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE2E7AE),
        onTertiaryContainer = Color(0xFF1A1D00),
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

val HearthTypography =
    Typography(
        displayLarge = TextStyle(fontSize = 57.sp, lineHeight = 64.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.25).sp),
        displayMedium = TextStyle(fontSize = 45.sp, lineHeight = 52.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.5.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.25.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
        labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
    )

val HearthShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

@Composable
fun HearthTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) HearthDarkColorScheme else LightColorScheme,
        typography = HearthTypography,
        shapes = HearthShapes,
        content = content,
    )
}
