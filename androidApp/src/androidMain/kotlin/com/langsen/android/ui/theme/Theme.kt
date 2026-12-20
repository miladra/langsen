package com.langsen.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Premium Google-inspired palette with a calm, modern product feel.
private val Primary = Color(0xFF1A73E8)
private val PrimaryDark = Color(0xFF8AB4F8)
private val OnPrimary = Color(0xFFFFFFFF)
private val PrimaryContainer = Color(0xFFD3E3FD)
private val OnPrimaryContainer = Color(0xFF0B1F33)

private val Secondary = Color(0xFF34A853)
private val SecondaryDark = Color(0xFF81C995)
private val OnSecondary = Color(0xFFFFFFFF)
private val SecondaryContainer = Color(0xFFD7F5E0)
private val OnSecondaryContainer = Color(0xFF113524)

private val Tertiary = Color(0xFFFBBC04)
private val TertiaryDark = Color(0xFFFDD663)
private val OnTertiary = Color(0xFF1F1F1F)
private val TertiaryContainer = Color(0xFFFFF2CC)
private val OnTertiaryContainer = Color(0xFF433100)

private val Background = Color(0xFFF6F9FF)
private val BackgroundDark = Color(0xFF111827)
private val Surface = Color(0xFFFFFFFF)
private val SurfaceDark = Color(0xFF1B2430)
private val SurfaceVariant = Color(0xFFE9EEF7)
private val SurfaceVariantDark = Color(0xFF2B3340)

private val Error = Color(0xFFEA4335)
private val ErrorDark = Color(0xFFF28B82)
private val OnError = Color(0xFFFFFFFF)
private val ErrorContainer = Color(0xFFFDE7E7)
private val OnErrorContainer = Color(0xFF5C1A1A)

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    tertiaryContainer = TertiaryContainer,
    onTertiaryContainer = OnTertiaryContainer,
    background = Background,
    surface = Surface,
    surfaceVariant = SurfaceVariant,
    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF234B88),
    onPrimaryContainer = Color(0xFFE6F1FF),
    secondary = SecondaryDark,
    onSecondary = Color(0xFF0D2515),
    secondaryContainer = Color(0xFF29563A),
    onSecondaryContainer = Color(0xFFE7F9ED),
    tertiary = TertiaryDark,
    onTertiary = Color(0xFF2B1D00),
    tertiaryContainer = Color(0xFF8A6900),
    onTertiaryContainer = Color(0xFFFFF4CF),
    background = BackgroundDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    error = ErrorDark,
    onError = Color(0xFF2E0A09),
    errorContainer = Color(0xFF8C2F2F),
    onErrorContainer = Color(0xFFFFE3E3),
)

private val LangsenTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
)

@Composable
fun LangsenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = LangsenTypography,
        content = content
    )
}
