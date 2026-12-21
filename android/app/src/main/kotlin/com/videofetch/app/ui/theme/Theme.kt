package com.videofetch.app.ui.theme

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.videofetch.app.data.AppSettings
import dev.chrisbanes.haze.HazeState

@Immutable
data class VfThemeTokens(
    val isDark: Boolean,
    val accent: Color,
    val accentSecondary: Color,
    val background: Color,
    val title: Color,
    val body: Color,
    val muted: Color,
    val danger: Color,
    val glassEnabled: Boolean,
    val highBlur: Boolean
)

val LocalVfTokens = staticCompositionLocalOf {
    VfThemeTokens(
        isDark = true,
        accent = Color(0xFF00E5FF),
        accentSecondary = Color(0xFF0077FF),
        background = GlassTokens.SurfaceBaseDark,
        title = Color.White,
        body = Color(0xCCEBEBF5),
        muted = Color(0x94EBEBF5),
        danger = GlassTokens.DangerDark,
        glassEnabled = true,
        highBlur = true
    )
}

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

private val VfTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun VideoFetchTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val accent = Color(settings.accentTheme.primaryHex)
    val accentSecondary = Color(settings.accentTheme.secondaryHex)
    val isDark = settings.darkMode

    val tokens = VfThemeTokens(
        isDark = isDark,
        accent = accent,
        accentSecondary = accentSecondary,
        background = if (isDark) GlassTokens.SurfaceBaseDark else GlassTokens.SurfaceBaseLight,
        title = GlassTokens.titleColor(isDark),
        body = GlassTokens.bodyColor(isDark),
        muted = GlassTokens.mutedColor(isDark),
        danger = if (isDark) GlassTokens.DangerDark else GlassTokens.DangerLight,
        glassEnabled = settings.liquidGlassEnabled,
        highBlur = settings.highBlurStrength
    )

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent,
            secondary = accentSecondary,
            background = GlassTokens.SurfaceBaseDark,
            surface = GlassTokens.SurfaceCardDark,
            onPrimary = Color.Black,
            onBackground = tokens.title,
            onSurface = tokens.title,
            error = GlassTokens.DangerDark
        )
    } else {
        lightColorScheme(
            primary = accent,
            secondary = accentSecondary,
            background = GlassTokens.SurfaceBaseLight,
            surface = Color.White,
            onPrimary = Color.White,
            onBackground = tokens.title,
            onSurface = tokens.title,
            error = GlassTokens.DangerLight
        )
    }

    CompositionLocalProvider(LocalVfTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VfTypography,
            content = content
        )
    }
}
