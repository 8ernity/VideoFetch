package com.videofetch.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Glassmorphism / Liquid Glass design tokens adapted directly from
 * Convx (https://github.com/cosmictaserdev-creator/Convx).
 *
 * Key Convx principles:
 * - Dark glass uses a subtle WHITE LIFT (0.13–0.15 alpha) over blurred backdrop,
 *   not dark smoke, so cards float cleanly above pitch-black / ambient gradients.
 * - Specular rim ("pluck") uses a top-lit white gradient hairline.
 * - Light glass uses #F5F5F7 base at ~0.40 alpha with a dark 0.08 alpha hairline.
 * - Floating chrome uses soft wide drop shadows and capsule pill shapes.
 */
object GlassTokens {
    // Base surfaces
    val SurfaceBaseDark = Color(0xFF0A0A0C)
    val SurfaceCardDark = Color(0xFF171717)
    val SurfaceBaseLight = Color(0xFFF5F5F7)

    // Convx dark-mode white lift vs light-mode frosted fill
    const val BaseSurfaceOpacityDark = 0.14f
    const val BaseSurfaceOpacityLight = 0.45f

    const val ChromeSurfaceOpacityDark = 0.17f
    const val ChromeSurfaceOpacityLight = 0.62f

    // Specular rim / border ("pluck")
    val BorderDarkTop = Color.White.copy(alpha = 0.28f)
    val BorderDarkBottom = Color.White.copy(alpha = 0.06f)
    val BorderDarkHairline = Color.White.copy(alpha = 0.12f)

    val BorderLightTop = Color.White.copy(alpha = 0.85f)
    val BorderLightBottom = Color.Black.copy(alpha = 0.08f)
    val BorderLightHairline = Color.Black.copy(alpha = 0.08f)

    // Nav bar selection puck
    val PuckDark = Color.White.copy(alpha = 0.18f)
    val PuckLight = Color.Black.copy(alpha = 0.08f)

    // Text opacities matching Convx
    const val TitleOpacityDark = 0.96f
    const val BodyOpacityDark = 0.80f
    const val MutedOpacityDark = 0.58f

    val TitleLight = Color(0xFF000000)
    val BodyLight = Color(0xFF1C1C1E)
    val MutedLight = Color(0xFF636366)

    // Blur radii (used by Haze)
    val NavBlurRadius: Dp = 18.dp
    val CardBlurRadius: Dp = 20.dp
    val SheetBlurRadius: Dp = 26.dp

    // Shadows
    val ShadowDark = Color(0x66000000)
    val ShadowLight = Color(0x1F000000)

    // Semantic
    val DangerDark = Color(0xFFFF453A)
    val DangerLight = Color(0xFFFF3B30)
    val Success = Color(0xFF30D158)

    fun glassTint(isDark: Boolean, strong: Boolean = false): Color = if (isDark) {
        Color.White.copy(alpha = if (strong) ChromeSurfaceOpacityDark else BaseSurfaceOpacityDark)
    } else {
        Color.White.copy(alpha = if (strong) ChromeSurfaceOpacityLight else BaseSurfaceOpacityLight)
    }

    fun titleColor(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = TitleOpacityDark) else TitleLight

    fun bodyColor(isDark: Boolean): Color =
        if (isDark) Color(0xFFEBEBF5).copy(alpha = BodyOpacityDark) else BodyLight

    fun mutedColor(isDark: Boolean): Color =
        if (isDark) Color(0xFFEBEBF5).copy(alpha = MutedOpacityDark) else MutedLight
}
