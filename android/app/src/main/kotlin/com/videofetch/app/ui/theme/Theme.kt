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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.videofetch.app.data.AppFont
import com.videofetch.app.data.AppSettings
import com.videofetch.app.data.GlassStyle
import com.videofetch.app.ui.backdrop.backdrops.LayerBackdrop
import com.videofetch.app.ui.glass.GlassTintTokens
import com.videofetch.app.ui.glass.glassContentColorFor
import dev.chrisbanes.haze.HazeState

@Immutable
data class VfThemeTokens(
    val isDark: Boolean,
    val pureBlack: Boolean,
    val accent: Color,
    val accentSecondary: Color,
    val background: Color,
    val title: Color,
    val body: Color,
    val muted: Color,
    val danger: Color,
    // Liquid Glass optical physics
    val glassEnabled: Boolean,
    val navBarGlassEnabled: Boolean,
    val ambientOrbsEnabled: Boolean,
    val glassStyle: GlassStyle,
    val glassVibrancy: Float,
    val glassBlurDp: Dp,
    val glassLensHeight: Float,
    val glassLensAmount: Float,
    val glassChromaticAberration: Boolean,
    val glassDepthEffect: Boolean,
    val glassSurfaceTint: Color,
    val glassSurfaceOpacity: Float,
    val glassPuckColor: Color,
    val glassPuckOpacity: Float,
    val glassHighlightColor: Color,
    val glassHighlightOpacity: Float,
    val glassAdaptiveContrast: Boolean,
    val glassContentColor: Color,
    val cardCornerRadius: Dp,
    val cardPadding: Dp,
    val highBlur: Boolean
)

val LocalVfTokens = staticCompositionLocalOf {
    VfThemeTokens(
        isDark = true,
        pureBlack = false,
        accent = Color(0xFF00E5FF),
        accentSecondary = Color(0xFF0077FF),
        background = GlassTokens.SurfaceBaseDark,
        title = Color.White,
        body = Color(0xCCEBEBF5),
        muted = Color(0x94EBEBF5),
        danger = GlassTokens.DangerDark,
        glassEnabled = true,
        navBarGlassEnabled = true,
        ambientOrbsEnabled = true,
        glassStyle = GlassStyle.LIQUID,
        glassVibrancy = 2.0f,
        glassBlurDp = 4.dp,
        glassLensHeight = 0.60f,
        glassLensAmount = 0.69f,
        glassChromaticAberration = true,
        glassDepthEffect = true,
        glassSurfaceTint = Color.White,
        glassSurfaceOpacity = 0.15f,
        glassPuckColor = Color(0xFF2E2E2E),
        glassPuckOpacity = 0.80f,
        glassHighlightColor = Color.White,
        glassHighlightOpacity = 0.33f,
        glassAdaptiveContrast = true,
        glassContentColor = Color.White,
        cardCornerRadius = 26.dp,
        cardPadding = 18.dp,
        highBlur = true
    )
}

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalLayerBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

private fun fontFamilyFor(appFont: AppFont): FontFamily = when (appFont) {
    AppFont.DEFAULT -> FontFamily.Default
    AppFont.SANS -> FontFamily.SansSerif
    AppFont.SERIF -> FontFamily.Serif
    AppFont.MONO -> FontFamily.Monospace
}

private fun buildTypography(family: FontFamily) = Typography(
    headlineLarge = TextStyle(fontFamily = family, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontFamily = family, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = family, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = family, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = family, fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = family, fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = family, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = family, fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = family, fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun VideoFetchTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val accent = if (settings.useCustomAccent) Color(settings.customAccentHex) else Color(settings.accentTheme.primaryHex)
    val accentSecondary = if (settings.useCustomAccent) Color(settings.customSecondaryHex) else Color(settings.accentTheme.secondaryHex)
    val isDark = settings.darkMode
    val bgColor = when {
        isDark && settings.pureBlack -> Color.Black
        isDark -> GlassTokens.SurfaceBaseDark
        else -> GlassTokens.SurfaceBaseLight
    }

    // Convx applies the blur radius directly; style only decides which effect stage runs.
    val effectiveBlur = settings.glassBlurDp.coerceIn(0f, 100f).dp

    // Convx default tint: #171717 on dark, #FBFBFB on light (0 = adaptive theme tint).
    val surfaceTint = if (settings.glassSurfaceTintHex != 0L) {
        Color(settings.glassSurfaceTintHex)
    } else if (isDark) {
        GlassTintTokens.DefaultSurfaceDark
    } else {
        GlassTintTokens.DefaultSurfaceLight
    }

    val puckColor = if (settings.glassPuckColorHex != 0L) {
        Color(settings.glassPuckColorHex)
    } else if (isDark) {
        GlassTintTokens.DefaultPuckDark
    } else {
        GlassTintTokens.DefaultPuckLight
    }

    val highlightColor = if (settings.glassHighlightColorHex != 0L) {
        Color(settings.glassHighlightColorHex)
    } else if (isDark) {
        GlassTintTokens.DefaultHighlightDark
    } else {
        Color.White
    }

    // Convx adaptive contrast: pick readable text from the tint composited over the background.
    val alpha = settings.glassSurfaceOpacity.coerceIn(0f, 1f)
    val glassContentColor = if (settings.glassAdaptiveContrast) {
        glassContentColorFor(bgColor, surfaceTint, alpha)
    } else {
        if (isDark) Color.White else Color(0xFF1A1A1A)
    }

    val tokens = VfThemeTokens(
        isDark = isDark,
        pureBlack = settings.pureBlack,
        accent = accent,
        accentSecondary = accentSecondary,
        background = bgColor,
        title = GlassTokens.titleColor(isDark),
        body = GlassTokens.bodyColor(isDark),
        muted = GlassTokens.mutedColor(isDark),
        danger = if (isDark) GlassTokens.DangerDark else GlassTokens.DangerLight,
        glassEnabled = settings.liquidGlassEnabled,
        navBarGlassEnabled = settings.navBarGlassEnabled,
        ambientOrbsEnabled = settings.ambientOrbsEnabled,
        glassStyle = settings.glassStyle,
        glassVibrancy = settings.glassVibrancy,
        glassBlurDp = effectiveBlur,
        glassLensHeight = settings.glassLensHeight,
        glassLensAmount = settings.glassLensAmount,
        glassChromaticAberration = settings.glassChromaticAberration,
        glassDepthEffect = settings.glassDepthEffect,
        glassSurfaceTint = surfaceTint,
        glassSurfaceOpacity = alpha,
        glassPuckColor = puckColor,
        glassPuckOpacity = settings.glassPuckOpacity,
        glassHighlightColor = highlightColor,
        glassHighlightOpacity = settings.glassHighlightOpacity,
        glassAdaptiveContrast = settings.glassAdaptiveContrast,
        glassContentColor = glassContentColor,
        cardCornerRadius = settings.cardCornerRadiusDp.dp,
        cardPadding = settings.uiDensity.cardPaddingDp.dp,
        highBlur = settings.highBlurStrength
    )

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent,
            secondary = accentSecondary,
            background = bgColor,
            surface = if (settings.pureBlack) Color(0xFF0E0E10) else GlassTokens.SurfaceCardDark,
            onPrimary = Color.Black,
            onBackground = tokens.title,
            onSurface = tokens.title,
            error = GlassTokens.DangerDark
        )
    } else {
        lightColorScheme(
            primary = accent,
            secondary = accentSecondary,
            background = bgColor,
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
            typography = buildTypography(fontFamilyFor(settings.appFont)),
            content = content
        )
    }
}
