package com.sakana.reader.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

@Immutable
data class ReaderExtendedColors(
    val isDark: Boolean,
    val background: Color,
    val secondaryBackground: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val divider: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val accentBlue: Color,
    val onAccent: Color = Color.White,
    val accentBlueSoftBg: Color,
    val accentBlueSoftText: Color,
    val destructiveRed: Color,
    val success: Color = Color(0xFF1E7E34),
    val glassTint: Color,
    val glassTintStrong: Color,
    val glassHighlightTop: Color,
    val glassHighlightBottom: Color,
    val glassActivePill: Color,
    val ringTrack: Color,
    val streakUnfilled: Color,
    val bookPlaceholder: Color,
)

private val DarkExtendedColors = ReaderExtendedColors(
    isDark = true,
    background = Color(0xFF000000),
    secondaryBackground = Color(0xFF111113),
    cardSurface = Color(0xFF1C1C1E),
    elevatedSurface = Color(0xFF2C2C2E),
    divider = Color(0xFF2C2C2E),
    labelPrimary = Color(0xFFFFFFFF),
    labelSecondary = Color(0xFF98989F),
    labelTertiary = Color(0xFF8A8A91),
    accentBlue = Color(0xFF0A84FF),
    onAccent = Color.White,
    accentBlueSoftBg = Color(0xFF133256),
    accentBlueSoftText = Color(0xFF54A8FF),
    destructiveRed = Color(0xFFFF453A),
    success = Color(0xFF30D158),
    glassTint = Color(0xB81A1A1E),
    glassTintStrong = Color(0xCC1E1E23),
    glassHighlightTop = Color(0x52FFFFFF),
    glassHighlightBottom = Color(0x18FFFFFF),
    glassActivePill = Color(0x26FFFFFF),
    ringTrack = Color(0xFF262629),
    streakUnfilled = Color(0xFF232326),
    bookPlaceholder = Color(0xFF1E1E20),
)

private val LightExtendedColors = ReaderExtendedColors(
    isDark = false,
    background = Color(0xFFF5F5F7),
    secondaryBackground = Color(0xFFFFFFFF),
    cardSurface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFEBEBF0),
    divider = Color(0xFFE2E2E7),
    labelPrimary = Color(0xFF111113),
    labelSecondary = Color(0xFF686870),
    labelTertiary = Color(0xFF707078),
    accentBlue = Color(0xFF007AFF),
    onAccent = Color.White,
    accentBlueSoftBg = Color(0xFFE5F1FF),
    accentBlueSoftText = Color(0xFF006AE0),
    destructiveRed = Color(0xFFFF3B30),
    success = Color(0xFF1E7E34),
    glassTint = Color(0xAEFFFFFF),
    glassTintStrong = Color(0xC8F8F8FA),
    glassHighlightTop = Color(0xEEFFFFFF),
    glassHighlightBottom = Color(0x30000000),
    glassActivePill = Color(0x18000000),
    ringTrack = Color(0xFFE1E1E6),
    streakUnfilled = Color(0xFFE4E4EA),
    bookPlaceholder = Color(0xFFE7E7EC),
)

internal fun ReaderExtendedColors.withHighContrast(): ReaderExtendedColors = if (isDark) {
    copy(
        labelPrimary = Color.White,
        labelSecondary = Color(0xFFD1D1D6),
        labelTertiary = Color(0xFFAEAEB2),
        divider = Color(0xFF545458),
        accentBlue = Color(0xFF409CFF),
        accentBlueSoftText = Color(0xFF70B8FF),
        onAccent = Color(0xFF061529),
        destructiveRed = Color(0xFFFF6961),
        glassTint = Color(0xE61C1C1E),
        glassTintStrong = Color(0xF51C1C1E),
    )
} else {
    copy(
        labelPrimary = Color.Black,
        labelSecondary = Color(0xFF3A3A3C),
        labelTertiary = Color(0xFF545458),
        divider = Color(0xFF8E8E93),
        accentBlue = Color(0xFF0040DD),
        accentBlueSoftText = Color(0xFF0036BD),
        onAccent = Color.White,
        destructiveRed = Color(0xFFC71F16),
        glassTint = Color(0xE6FFFFFF),
        glassTintStrong = Color(0xF5F8F8FA),
    )
}

val LocalReaderColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    background = Color(0xFF000000),
    onBackground = Color.White,
    surface = Color(0xFF1C1C1E),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989F),
    outline = Color(0xFF38383A),
    error = Color(0xFFFF453A),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    background = Color(0xFFF5F5F7),
    onBackground = Color(0xFF111113),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111113),
    surfaceVariant = Color(0xFFEBEBF0),
    onSurfaceVariant = Color(0xFF686870),
    outline = Color(0xFFD1D1D6),
    error = Color(0xFFFF3B30),
)

private val AppleInspiredTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 54.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.5).sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    )
)

object ReaderTheme {
    val colors: ReaderExtendedColors
        @Composable get() = LocalReaderColors.current

    val spacing: ReaderSpacing
        @Composable get() = LocalReaderSpacing.current

    val radii: ReaderRadii
        @Composable get() = LocalReaderRadii.current

    val typography: ReaderTypography
        @Composable get() = LocalReaderTypography.current

    val accessibility: ReaderAccessibilityConfig
        @Composable get() = LocalReaderAccessibility.current

    val layout: ReaderLayoutMetrics
        @Composable get() = LocalReaderLayoutMetrics.current
}

@Composable
fun AndroidReaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceTransparency: Boolean = false,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val extendedColors = remember(baseColors, highContrast) {
        if (highContrast) baseColors.withHighContrast() else baseColors
    }
    val accessibilityConfig = remember(reduceTransparency, highContrast) {
        ReaderAccessibilityConfig(
            reduceTransparency = reduceTransparency,
            highContrast = highContrast,
        )
    }
    val spacing = remember { ReaderSpacing() }
    val radii = remember { ReaderRadii() }
    val typography = remember { ReaderTypography() }
    val layoutMetrics = rememberReaderLayoutMetrics()

    val materialScheme = remember(darkTheme, highContrast, extendedColors) {
        val base = if (darkTheme) DarkColorScheme else LightColorScheme
        if (highContrast) {
            base.copy(
                primary = extendedColors.accentBlue,
                onPrimary = extendedColors.onAccent,
                onBackground = extendedColors.labelPrimary,
                onSurface = extendedColors.labelPrimary,
                onSurfaceVariant = extendedColors.labelSecondary,
                outline = extendedColors.divider,
                error = extendedColors.destructiveRed,
            )
        } else {
            base
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalReaderColors provides extendedColors,
        LocalReaderSpacing provides spacing,
        LocalReaderRadii provides radii,
        LocalReaderTypography provides typography,
        LocalReaderAccessibility provides accessibilityConfig,
        LocalReaderLayoutMetrics provides layoutMetrics,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = AppleInspiredTypography,
            content = content
        )
    }
}
