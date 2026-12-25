package com.khataglass.offline.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.khataglass.offline.data.model.ThemeMode

@Immutable
data class KhataGlassColors(
    val isDark: Boolean,
    val backgroundBase: Color,
    val auroraTopStart: Color,
    val auroraTopEnd: Color,
    val auroraBottom: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassSurfaceSubtle: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassDivider: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val gave: Color,         // Crimson/Rose: You Gave / You Will Get
    val gaveSoft: Color,
    val got: Color,          // Emerald/Mint: You Got / You Will Give
    val gotSoft: Color,
    val neutralBadge: Color,
    val warning: Color
)

private val LightGlassColors = KhataGlassColors(
    isDark = false,
    backgroundBase = Color(0xFFF3F6FB),
    auroraTopStart = Color(0xFFD5E6FF),
    auroraTopEnd = Color(0xFFE7DDFB),
    auroraBottom = Color(0xFFD5F4EA),
    glassSurface = Color(0xCCFFFFFF),        // 80% white frosted glass
    glassSurfaceStrong = Color(0xEBFFFFFF),  // 92% elevated glass
    glassSurfaceSubtle = Color(0x88FFFFFF),  // 53% recessed glass
    glassBorderTop = Color(0xE6FFFFFF),
    glassBorderBottom = Color(0x45CBD5E1),
    glassDivider = Color(0x1E0F172A),
    inkPrimary = Color(0xFF0F172A),
    inkSecondary = Color(0xFF475569),
    inkTertiary = Color(0xFF64748B),
    accent = Color(0xFF2563EB),
    accentSoft = Color(0x1A2563EB),
    gave = Color(0xFFD92D4A),
    gaveSoft = Color(0x18D92D4A),
    got = Color(0xFF0D9468),
    gotSoft = Color(0x180D9468),
    neutralBadge = Color(0x120F172A),
    warning = Color(0xFFD97706)
)

private val DarkGlassColors = KhataGlassColors(
    isDark = true,
    backgroundBase = Color(0xFF090D16),
    auroraTopStart = Color(0xFF172B5E),
    auroraTopEnd = Color(0xFF2A164F),
    auroraBottom = Color(0xFF073B30),
    glassSurface = Color(0xA6161F30),        // 65% obsidian frost
    glassSurfaceStrong = Color(0xD91A2438),  // 85% elevated frost
    glassSurfaceSubtle = Color(0x66161F30),  // 40% recessed frost
    glassBorderTop = Color(0x33FFFFFF),
    glassBorderBottom = Color(0x0DFFFFFF),
    glassDivider = Color(0x1FFFFFFF),
    inkPrimary = Color(0xFFF1F5F9),
    inkSecondary = Color(0xFFCBD5E1),
    inkTertiary = Color(0xFF94A3B8),
    accent = Color(0xFF60A5FA),
    accentSoft = Color(0x2860A5FA),
    gave = Color(0xFFFB7185),
    gaveSoft = Color(0x29FB7185),
    got = Color(0xFF34D399),
    gotSoft = Color(0x2634D399),
    neutralBadge = Color(0x1EFFFFFF),
    warning = Color(0xFFFBBF24)
)

val LocalKhataColors = staticCompositionLocalOf { LightGlassColors }

object KhataTheme {
    val colors: KhataGlassColors
        @Composable get() = LocalKhataColors.current
}

private val KhataTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun KhataGlassTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val palette = if (isDark) DarkGlassColors else LightGlassColors

    val materialColors = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF0B1120),
            background = palette.backgroundBase,
            onBackground = palette.inkPrimary,
            surface = Color(0xFF141C2B),
            onSurface = palette.inkPrimary,
            surfaceVariant = Color(0xFF1F2A3F),
            onSurfaceVariant = palette.inkSecondary,
            error = palette.gave,
            outline = palette.glassDivider
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            background = palette.backgroundBase,
            onBackground = palette.inkPrimary,
            surface = Color.White,
            onSurface = palette.inkPrimary,
            surfaceVariant = Color(0xFFEFF4FA),
            onSurfaceVariant = palette.inkSecondary,
            error = palette.gave,
            outline = palette.glassDivider
        )
    }

    CompositionLocalProvider(LocalKhataColors provides palette) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = KhataTypography,
            content = content
        )
    }
}

/**
 * Helper style for crisp right/end-aligned currency numbers.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
