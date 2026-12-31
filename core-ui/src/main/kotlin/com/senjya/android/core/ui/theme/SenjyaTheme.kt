package com.senjya.android.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senjya.android.core.ui.R

val SenjyaDarkBg = Color(0xFF140F2A)
val SenjyaDarkSurface = Color(0xFF1E1740)
val SenjyaDarkSurfaceRaised = Color(0xFF2A2155)
val SenjyaDarkBorder = Color(0xFF3A2F6B)
val SenjyaDarkBorderStrong = Color(0xFF756AAE)
val SenjyaDarkText = Color(0xFFFFF1E0)
val SenjyaDarkTextMuted = Color(0xFFBDB3D9)
val SenjyaDarkAccent = Color(0xFFFF8A65)
val SenjyaDarkOnAccent = Color(0xFF140F2A)
val SenjyaDarkFocus = Color(0xFFFFD166)
val SenjyaDarkSuccess = Color(0xFF6FD6A8)
val SenjyaDarkWarning = Color(0xFFFFD166)
val SenjyaDarkDanger = Color(0xFFFF7A8A)

val SenjyaLightBg = Color(0xFFFFF4E6)
val SenjyaLightSurface = Color(0xFFFFFFFF)
val SenjyaLightSurfaceRaised = Color(0xFFFFE8CC)
val SenjyaLightBorder = Color(0xFFE8D5BC)
val SenjyaLightBorderStrong = Color(0xFF93806A)
val SenjyaLightText = Color(0xFF2E1F66)
val SenjyaLightTextMuted = Color(0xFF655A86)
val SenjyaLightAccent = Color(0xFFB8353F)
val SenjyaLightOnAccent = Color(0xFFFFFFFF)
val SenjyaLightFocus = Color(0xFF2E1F66)
val SenjyaLightSuccess = Color(0xFF17694A)
val SenjyaLightWarning = Color(0xFF805300)
val SenjyaLightDanger = Color(0xFFA51D3A)

@Immutable
data class SenjyaSemanticColors(
    val focus: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val border: Color,
    val borderStrong: Color,
    val surfaceRaised: Color,
)

val SenjyaDarkSemanticColors =
    SenjyaSemanticColors(
        focus = SenjyaDarkFocus,
        success = SenjyaDarkSuccess,
        warning = SenjyaDarkWarning,
        danger = SenjyaDarkDanger,
        border = SenjyaDarkBorder,
        borderStrong = SenjyaDarkBorderStrong,
        surfaceRaised = SenjyaDarkSurfaceRaised,
    )

val SenjyaLightSemanticColors =
    SenjyaSemanticColors(
        focus = SenjyaLightFocus,
        success = SenjyaLightSuccess,
        warning = SenjyaLightWarning,
        danger = SenjyaLightDanger,
        border = SenjyaLightBorder,
        borderStrong = SenjyaLightBorderStrong,
        surfaceRaised = SenjyaLightSurfaceRaised,
    )

val LocalSenjyaColors = staticCompositionLocalOf { SenjyaDarkSemanticColors }

object SenjyaThemeTokens {
    val colors: SenjyaSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSenjyaColors.current
}

val SenjyaDarkColorScheme =
    darkColorScheme(
        primary = SenjyaDarkAccent,
        onPrimary = SenjyaDarkOnAccent,
        primaryContainer = Color(0xFF4A253D),
        onPrimaryContainer = Color(0xFFFFDDD0),
        secondary = SenjyaDarkTextMuted,
        onSecondary = SenjyaDarkBg,
        secondaryContainer = SenjyaDarkSurfaceRaised,
        onSecondaryContainer = SenjyaDarkText,
        tertiary = SenjyaDarkFocus,
        onTertiary = SenjyaDarkBg,
        tertiaryContainer = Color(0xFF3E3522),
        onTertiaryContainer = Color(0xFFFFEAB3),
        background = SenjyaDarkBg,
        onBackground = SenjyaDarkText,
        surface = SenjyaDarkSurface,
        onSurface = SenjyaDarkText,
        surfaceVariant = SenjyaDarkSurfaceRaised,
        onSurfaceVariant = SenjyaDarkTextMuted,
        surfaceContainerLowest = Color(0xFF0E0A1F),
        surfaceContainerLow = SenjyaDarkSurface,
        surfaceContainer = Color(0xFF231B4A),
        surfaceContainerHigh = SenjyaDarkSurfaceRaised,
        surfaceContainerHighest = Color(0xFF342A66),
        outline = SenjyaDarkBorderStrong,
        outlineVariant = SenjyaDarkBorder,
        error = SenjyaDarkDanger,
        onError = SenjyaDarkBg,
    )

val SenjyaLightColorScheme =
    lightColorScheme(
        primary = SenjyaLightAccent,
        onPrimary = SenjyaLightOnAccent,
        primaryContainer = Color(0xFFFFDAD9),
        onPrimaryContainer = Color(0xFF410008),
        secondary = SenjyaLightTextMuted,
        onSecondary = Color.White,
        secondaryContainer = SenjyaLightSurfaceRaised,
        onSecondaryContainer = SenjyaLightText,
        tertiary = SenjyaLightWarning,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE7B8),
        onTertiaryContainer = Color(0xFF291900),
        background = SenjyaLightBg,
        onBackground = SenjyaLightText,
        surface = SenjyaLightSurface,
        onSurface = SenjyaLightText,
        surfaceVariant = SenjyaLightSurfaceRaised,
        onSurfaceVariant = SenjyaLightTextMuted,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFFFAF2),
        surfaceContainer = Color(0xFFFFF0DD),
        surfaceContainerHigh = SenjyaLightSurfaceRaised,
        surfaceContainerHighest = Color(0xFFF5DBC0),
        outline = SenjyaLightBorderStrong,
        outlineVariant = SenjyaLightBorder,
        error = SenjyaLightDanger,
        onError = Color.White,
    )

val OutfitFontFamily =
    FontFamily(
        Font(R.font.outfit_regular, FontWeight.Normal),
        Font(R.font.outfit_medium, FontWeight.Medium),
        Font(R.font.outfit_semibold, FontWeight.SemiBold),
    )

val SenjyaTypography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 57.sp,
                lineHeight = 64.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-0.25).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 45.sp,
                lineHeight = 52.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 36.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 32.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 24.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.15.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.5.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.25.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.4.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
            ),
    )

val SenjyaShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

@Composable
fun SenjyaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> SenjyaDarkColorScheme
            else -> SenjyaLightColorScheme
        }
    val semanticColors = if (darkTheme) SenjyaDarkSemanticColors else SenjyaLightSemanticColors
    CompositionLocalProvider(LocalSenjyaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SenjyaTypography,
            shapes = SenjyaShapes,
            content = content,
        )
    }
}
