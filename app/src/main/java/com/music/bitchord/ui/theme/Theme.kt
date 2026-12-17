package com.music.bitchord.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppFont

// AetherWave signature Spatial Cyber-Glass accents
val AetherCyan = Color(0xFF22D3EE)
val AetherSky = Color(0xFF38BDF8)
val AetherIndigo = Color(0xFF818CF8)
val AetherViolet = Color(0xFFA855F7)

// Retained symbol name used by Replay rank badges, updated to luminous cyber-violet-rose
val AccentRed = Color(0xFFEC4899)

private val SpatialDarkColors = darkColorScheme(
    primary = AetherSky,
    onPrimary = Color(0xFF030712),
    primaryContainer = Color(0xFF0C2A47),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = AetherViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF261447),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = AetherCyan,
    onTertiary = Color(0xFF02131D),
    background = Color(0xFF050814),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0A0F22),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF111830),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainer = Color(0xFF131C36),
    surfaceContainerHigh = Color(0xFF192445),
    outline = Color(0xFF233157),
    outlineVariant = Color(0xFF1A2544),
    error = Color(0xFFFB7185),
    onError = Color(0xFF1F0309),
)

private val AmoledDarkColors = darkColorScheme(
    primary = AetherCyan,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF072233),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = AetherViolet,
    onSecondary = Color.White,
    tertiary = AetherSky,
    background = Color.Black,
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF070A14),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF0E1324),
    onSurfaceVariant = Color(0xFF8B9BB4),
    surfaceContainer = Color(0xFF11172B),
    surfaceContainerHigh = Color(0xFF171F38),
    outline = Color(0xFF1E2946),
    outlineVariant = Color(0xFF141C33),
    error = Color(0xFFFB7185),
    onError = Color.Black,
)

private val DaylightFrostColors = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF072F49),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8FF),
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = Color(0xFF0891B2),
    background = Color(0xFFF3F7FC),
    onBackground = Color(0xFF0B1120),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B1120),
    surfaceVariant = Color(0xFFE7EEF8),
    onSurfaceVariant = Color(0xFF526077),
    surfaceContainer = Color(0xFFEDF3FB),
    surfaceContainerHigh = Color(0xFFE1EAF6),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFDCE5F2),
    error = Color(0xFFE11D48),
    onError = Color.White,
)

val SFProDisplay = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_regular, FontWeight.W500),
    Font(R.font.sf_pro_display_medium, FontWeight.W600),
    Font(R.font.sf_pro_display_semibold, FontWeight.W700),
    Font(R.font.sf_pro_display_bold, FontWeight.W800),
)

private val AetherWaveTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, letterSpacing = (-0.25).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, letterSpacing = 0.05.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, letterSpacing = 0.2.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp, letterSpacing = 0.35.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp, letterSpacing = 0.45.sp),
).withFamily(SFProDisplay)

val SFProDisplayLegacy = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_medium, FontWeight.W500),
    Font(R.font.sf_pro_display_semibold, FontWeight.W600),
    Font(R.font.sf_pro_display_bold, FontWeight.W700),
    Font(R.font.sf_pro_display_heavy, FontWeight.W800),
)

private val LegacyTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.7).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, letterSpacing = (-0.2).sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp),
).withFamily(SFProDisplayLegacy)

private fun Typography.withFamily(family: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

@Composable
fun BitChordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    font: AppFont = AppFont.DEFAULT,
    content: @Composable () -> Unit,
) {
    val colors = when {
        !darkTheme -> DaylightFrostColors
        amoled -> AmoledDarkColors
        else -> SpatialDarkColors
    }
    MaterialTheme(
        colorScheme = colors,
        typography = when (font) {
            AppFont.DEFAULT -> AetherWaveTypography
            AppFont.LEGACY -> LegacyTypography
        },
        content = content,
    )
}

@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}
