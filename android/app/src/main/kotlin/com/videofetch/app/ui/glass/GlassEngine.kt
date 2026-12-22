/*
 * Liquid Glass engine ported from Convx (https://github.com/cosmictaserdev-creator/Convx)
 * Licensed under GPL-3.0. Uses the vendored Kyant0/backdrop v2.0.0 pipeline.
 */
package com.videofetch.app.ui.glass

import android.app.ActivityManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.videofetch.app.data.GlassStyle
import com.videofetch.app.ui.backdrop.Backdrop
import com.videofetch.app.ui.backdrop.BackdropEffectScope
import com.videofetch.app.ui.backdrop.backdrops.LayerBackdrop
import com.videofetch.app.ui.backdrop.drawBackdrop
import com.videofetch.app.ui.backdrop.effects.blur
import com.videofetch.app.ui.backdrop.effects.colorControls
import com.videofetch.app.ui.backdrop.effects.lens
import com.videofetch.app.ui.backdrop.highlight.Highlight
import com.videofetch.app.ui.backdrop.highlight.HighlightStyle
import com.videofetch.app.ui.backdrop.isRenderEffectSupported
import com.videofetch.app.ui.backdrop.isRuntimeShaderSupported
import com.videofetch.app.ui.backdrop.poolLens
import com.videofetch.app.ui.backdrop.shadow.Shadow
import com.videofetch.app.ui.theme.LocalVfTokens
import com.videofetch.app.ui.theme.VfThemeTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * User-configurable parameters of the liquid glass effect, matching Convx's
 * GlassEffectConfig. Defaults are Convx's defaults.
 */
@Stable
data class GlassEffectConfig(
    val globalEnabled: Boolean = true,
    val cardsEnabled: Boolean = true,
    val navBarEnabled: Boolean = true,
    /** Rendering mode: LIQUID (refraction + rim), BLUR (frosted only), TRANSPARENT (tint only). */
    val style: GlassStyle = GlassStyle.LIQUID,
    /** 0..2, mapped to a saturation multiplier by [glassSaturation]. */
    val vibrancy: Float = 2.0f,
    /** Blur in dp applied to glass surfaces. */
    val blurRadiusDp: Float = 3f,
    /** 0..1+, mapped to 0..[LENS_MAX_DP] dp of lens refraction height. */
    val lensHeight: Float = 0.60f,
    /** 0..1+, mapped to 0..[LENS_MAX_DP] dp of lens refraction amount. */
    val lensAmount: Float = 0.69f,
    val chromaticAberration: Boolean = false,
    val depthEffect: Boolean = false,
    /** [Color.Unspecified] means adaptive: derived from the theme surface. */
    val surfaceTintColor: Color = Color.Unspecified,
    val surfaceOpacity: Float = 0.5f,
    /** Specular rim ("pluck") colour. [Color.Unspecified] keeps the default white. */
    val highlightColor: Color = Color.Unspecified,
    /** Specular rim opacity, 0..1. */
    val highlightOpacity: Float = GlassTintTokens.DefaultHighlightOpacityDark,
    /** Wash painted over the nav bar's selection puck. */
    val puckColor: Color = Color.Unspecified,
    val puckOpacity: Float = GlassTintTokens.DefaultPuckOpacityDark,
    /** [Color.Unspecified] means adaptive monochromatic label. */
    val textColor: Color = Color.Unspecified,
    val adaptiveContrast: Boolean = true,
) {
    fun isEnabledFor(component: GlassComponent): Boolean = globalEnabled && when (component) {
        GlassComponent.CARDS -> cardsEnabled
        GlassComponent.NAV_BAR -> navBarEnabled
    }
}

enum class GlassComponent {
    CARDS,
    NAV_BAR
}

/** Maximum lens height and amount at a preference value of 1. */
const val LENS_MAX_DP = 40f

/** Minimum backdrop resolution used for heavily blurred surfaces. */
const val MIN_GLASS_RESOLUTION_SCALE = 0.30f

/** Blur radius at which the capture can use [MIN_GLASS_RESOLUTION_SCALE]. */
const val FULL_QUALITY_BLUR_DP = 2.5f

/** Scales capture resolution with blur; clear surfaces remain full resolution. */
fun glassResolutionScale(blurRadiusDp: Float): Float {
    val t = (blurRadiusDp / FULL_QUALITY_BLUR_DP).coerceIn(0f, 1f)
    return 1f - t * (1f - MIN_GLASS_RESOLUTION_SCALE)
}

/** Maps the 0..2 vibrancy preference to a saturation multiplier (Convx formula). */
fun glassSaturation(vibrancy: Float): Float = 1f + 0.5f * vibrancy.coerceIn(0f, 2f)

/** Picks readable content colour from the glass tint composited over [behind]. */
fun glassContentColorFor(behind: Color, tint: Color, opacity: Float): Color {
    val effective = if (tint.isSpecified) {
        lerp(behind, tint, opacity.coerceIn(0f, 1f))
    } else {
        behind
    }
    return if (effective.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
}

/** Whether the backdrop blur pipeline can run (Android 12+). */
fun isGlassSupported(): Boolean = isRenderEffectSupported()

/** Whether Android classifies this device as low-RAM. */
@Composable
fun isLowRamDevice(): Boolean {
    val context = LocalContext.current
    return remember {
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice ?: false
    }
}

/** API-level check plus the low-RAM check; use this to gate glass. */
@Composable
fun isGlassAllowed(): Boolean = isGlassSupported() && !isLowRamDevice()

/** Width of the subtle top-edge highlight. */
val EdgeHighlightWidth: Dp = 0.8.dp
const val EdgeHighlightAlpha = 0.55f

/** Frozen midpoint of Convx's 25..65 degree highlight sweep. */
const val HighlightAngleFrozen = 45f

private const val DarkRimWidthDp = 1.6f
private const val DarkRimAlpha = 0.32f

/** Length of the light-to-dark glass crossfade. */
private const val GlassThemeFadeMillis = 280

/** Processed backdrop shared by surfaces with matching blur and vibrancy settings. */
@Stable
class PooledGlass(
    val backdrop: LayerBackdrop,
    val blurRadiusDp: Float,
    val vibrancy: Float,
)

val LocalPooledGlass = staticCompositionLocalOf<PooledGlass?> { null }

val LocalGlassEffectConfig = staticCompositionLocalOf { GlassEffectConfig() }

/** Resolves Convx's glass colour tokens against the current theme. */
object GlassTintTokens {
    val SurfaceBaseLight = Color(0xFFF5F5F7)
    val DefaultSurfaceDark = Color(0xFF171717)
    val DefaultSurfaceLight = Color(0xFFFBFBFB)
    val DefaultPuckDark = Color(0xFF2E2E2E)
    val DefaultPuckLight = Color(0xFFD1D1D1)
    val DefaultHighlightDark = Color(0xFFE8E8E8)

    const val DefaultSurfaceOpacityDark = 0.50f
    const val DefaultSurfaceOpacityLight = 0.40f
    const val DefaultPuckOpacityDark = 0.80f
    const val DefaultPuckOpacityLight = 0.67f
    const val DefaultHighlightOpacityDark = 0.33f
    const val DefaultHighlightOpacityLight = 0.60f

    const val BaseSurfaceOpacityDark = 0.15f
    const val BaseSurfaceOpacityLight = 0.40f

    private val PluckDefault = Color.White
    private const val PluckAlphaNeutralDark = 0.30f
    private const val PluckAlphaNeutralLight = 0.40f
    private const val PluckAlphaHeroDark = 0.48f
    private const val PluckAlphaHeroLight = 0.55f

    fun pluckColor(isDark: Boolean, rimTintColor: Color = Color.Unspecified): Color =
        if (rimTintColor.isSpecified) rimTintColor else PluckDefault

    fun pluckOpacity(isDark: Boolean, isHeroContext: Boolean): Float = if (isDark) {
        if (isHeroContext) PluckAlphaHeroDark else PluckAlphaNeutralDark
    } else {
        if (isHeroContext) PluckAlphaHeroLight else PluckAlphaNeutralLight
    }

    fun neutralTintColor(isDark: Boolean): Color =
        if (isDark) Color(0xFFEBEBF5).copy(alpha = 0f) else Color(0xFF3C3C43).copy(alpha = 0.05f)

    fun glassBaseColor(isDark: Boolean): Color = if (isDark) Color.White else SurfaceBaseLight
}

/** Builds a [GlassEffectConfig] from the resolved app theme tokens. */
fun VfThemeTokens.toGlassConfig(): GlassEffectConfig = GlassEffectConfig(
    globalEnabled = glassEnabled,
    cardsEnabled = glassEnabled,
    navBarEnabled = glassEnabled && navBarGlassEnabled,
    style = glassStyle,
    vibrancy = glassVibrancy,
    blurRadiusDp = glassBlurDp.value,
    lensHeight = glassLensHeight,
    lensAmount = glassLensAmount,
    chromaticAberration = glassChromaticAberration,
    depthEffect = glassDepthEffect,
    surfaceTintColor = glassSurfaceTint,
    surfaceOpacity = glassSurfaceOpacity,
    highlightColor = glassHighlightColor,
    highlightOpacity = glassHighlightOpacity,
    puckColor = glassPuckColor,
    puckOpacity = glassPuckOpacity,
    adaptiveContrast = glassAdaptiveContrast
)

/**
 * Convx's liquid glass modifier: saturation vibrancy -> blur -> SDF lens refraction
 * (depth + chromatic dispersion) -> specular rim -> outer dark rim -> tint wash.
 * Uses the shared [LocalPooledGlass] blur when its settings match, scales the
 * backdrop capture with blur for performance, and falls back to a translucent
 * tint on unsupported / low-RAM devices or with [GlassStyle.TRANSPARENT].
 */
@Composable
fun Modifier.liquidGlass(
    config: GlassEffectConfig,
    shape: CornerBasedShape = RoundedCornerShape(0.dp),
    backdrop: Backdrop,
    applyEdgeEffects: Boolean = true,
    highlightAlpha: Float = EdgeHighlightAlpha,
    backdropScale: Float = glassResolutionScale(config.blurRadiusDp),
    rimTintColor: Color = Color.Unspecified,
    outerShadow: Boolean = true,
    shadowRadius: Dp? = null,
): Modifier {
    val tokens = LocalVfTokens.current
    val isDark = tokens.isDark
    val glassAllowed = isGlassAllowed()

    val baseSurfaceColor = GlassTintTokens.glassBaseColor(isDark)
    val baseSurfaceOpacity = if (config.surfaceTintColor.isSpecified) {
        0f
    } else if (isDark) {
        GlassTintTokens.BaseSurfaceOpacityDark
    } else {
        GlassTintTokens.BaseSurfaceOpacityLight
    }
    val tintColor = when {
        config.surfaceTintColor.isSpecified -> config.surfaceTintColor
        else -> GlassTintTokens.neutralTintColor(isDark)
    }
    val tintOpacity = if (config.surfaceTintColor.isSpecified) {
        config.surfaceOpacity.coerceIn(0f, 1f)
    } else {
        1f
    }
    val effectiveTintAlpha = (tintColor.alpha * tintOpacity).coerceIn(0f, 1f)

    if (!glassAllowed || config.style == GlassStyle.TRANSPARENT) {
        return this
            .clip(shape)
            .background(baseSurfaceColor.copy(alpha = baseSurfaceOpacity))
            .background(tintColor.copy(alpha = effectiveTintAlpha))
    }

    val pool = LocalPooledGlass.current
    val usePool = pool != null &&
        config.blurRadiusDp == pool.blurRadiusDp &&
        config.vibrancy == pool.vibrancy &&
        !config.chromaticAberration
    val activeBackdrop = if (usePool) pool!!.backdrop else backdrop

    val density = LocalDensity.current
    val resolutionScale = if (usePool) 1f else backdropScale.coerceIn(0.05f, 1f)
    val blurPx = with(density) { config.blurRadiusDp.dp.toPx() } * resolutionScale
    val saturation = glassSaturation(config.vibrancy)
    val lensHeightPx = with(density) { (config.lensHeight * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val lensAmountPx = with(density) { (config.lensAmount * LENS_MAX_DP).dp.toPx() } * resolutionScale

    val rimColor = when {
        config.highlightColor.isSpecified -> config.highlightColor
        rimTintColor.isSpecified -> rimTintColor
        else -> GlassTintTokens.pluckColor(isDark)
    }
    val baseHighlightAlpha = if (highlightAlpha != EdgeHighlightAlpha) {
        highlightAlpha
    } else {
        GlassTintTokens.pluckOpacity(isDark, isHeroContext = rimTintColor.isSpecified)
    }
    val rimAlpha = (baseHighlightAlpha * (config.highlightOpacity / EdgeHighlightAlpha)).coerceIn(0f, 1f)
    val darkRimAlpha = (DarkRimAlpha * (config.highlightOpacity / EdgeHighlightAlpha)).coerceIn(0f, 1f)

    val glassFade = tween<Color>(GlassThemeFadeMillis)
    val animBaseColor = animateColorAsState(
        baseSurfaceColor.copy(alpha = baseSurfaceOpacity), glassFade, label = "glassBase"
    )
    val animTintColor = animateColorAsState(
        tintColor.copy(alpha = effectiveTintAlpha), glassFade, label = "glassTint"
    )
    val animRim = animateColorAsState(rimColor, glassFade, label = "glassRim")

    val plainBlur = config.style == GlassStyle.BLUR
    val shapeBlock: () -> Shape = remember(shape) { { shape } }

    val effectsBlock: BackdropEffectScope.() -> Unit = remember(
        saturation, blurPx, applyEdgeEffects, plainBlur,
        lensHeightPx, lensAmountPx, config.depthEffect, config.chromaticAberration, usePool
    ) {
        {
            if (!usePool && saturation != 1f) {
                colorControls(saturation = saturation)
            }
            if (!usePool && blurPx > 0f) {
                blur(blurPx)
            }
            if (!plainBlur &&
                applyEdgeEffects &&
                isRuntimeShaderSupported() &&
                (lensHeightPx > 0f || lensAmountPx > 0f)
            ) {
                if (usePool) {
                    // The pool refracts this surface's region in its single multi-shape pass.
                    poolLens(
                        refractionHeight = lensHeightPx,
                        refractionAmount = lensAmountPx,
                        depthEffect = config.depthEffect
                    )
                } else {
                    lens(
                        refractionHeight = lensHeightPx,
                        refractionAmount = lensAmountPx,
                        depthEffect = config.depthEffect,
                        chromaticAberration = config.chromaticAberration
                    )
                }
            }
        }
    }

    val highlightBlock: (() -> Highlight?)? = remember(applyEdgeEffects, plainBlur, rimAlpha) {
        if (applyEdgeEffects && !plainBlur && rimAlpha > 0f) {
            {
                Highlight(
                    width = EdgeHighlightWidth,
                    alpha = rimAlpha,
                    style = HighlightStyle.Default(
                        color = animRim.value,
                        angle = HighlightAngleFrozen
                    )
                )
            }
        } else {
            null
        }
    }

    val shadowBlock: (() -> Shadow?)? = remember(applyEdgeEffects, outerShadow, shadowRadius) {
        if (applyEdgeEffects && outerShadow) {
            {
                if (shadowRadius != null) {
                    Shadow(
                        radius = shadowRadius,
                        offset = DpOffset(0.dp, shadowRadius / 6),
                        color = Color.Black.copy(alpha = 0.10f)
                    )
                } else {
                    Shadow.Default
                }
            }
        } else {
            null
        }
    }

    val surfaceBlock: DrawScope.() -> Unit = remember(shape, usePool) {
        {
            val outline = if (usePool) shape.createOutline(size, layoutDirection, this) else null
            val base = animBaseColor.value
            if (base.alpha > 0f) {
                if (outline != null) drawOutline(outline, base) else drawRect(color = base, size = size)
            }
            val tint = animTintColor.value
            if (tint.alpha > 0f) {
                if (outline != null) drawOutline(outline, tint) else drawRect(color = tint, size = size)
            }
        }
    }

    return drawBackdrop(
        backdrop = activeBackdrop,
        shape = shapeBlock,
        effects = effectsBlock,
        highlight = highlightBlock,
        shadow = shadowBlock,
        onDrawSurface = surfaceBlock,
        backdropScale = resolutionScale,
        frozen = { false }
    ).then(
        if (applyEdgeEffects && !plainBlur && darkRimAlpha > 0f) {
            Modifier.outerDarkRim(
                shape = shape,
                width = DarkRimWidthDp.dp,
                alpha = darkRimAlpha,
                angle = HighlightAngleFrozen,
                insideOnly = usePool
            )
        } else {
            Modifier
        }
    )
}

/**
 * Dark outer outline paired with the light rim, from Convx. Drawn without clipping
 * so half the stroke sits outside the bounds. Applied by [liquidGlass] itself.
 */
fun Modifier.outerDarkRim(
    shape: Shape,
    width: Dp = 1.6.dp,
    alpha: Float = 0.32f,
    angle: Float = 45f,
    insideOnly: Boolean = false,
): Modifier = drawWithCache {
    val inset = if (insideOnly) width.toPx() / 4f else 0f
    val outline = shape.createOutline(
        Size(size.width - inset * 2f, size.height - inset * 2f),
        layoutDirection,
        this
    )
    val stroke = Stroke(width = if (insideOnly) width.toPx() / 2f else width.toPx())
    val center = Offset(size.width / 2f, size.height / 2f)
    fun flankBrush(axisDeg: Float): Brush {
        val a = axisDeg * (PI / 180f).toFloat()
        val dir = Offset(cos(a), sin(a))
        val reach = dir * (abs(dir.x) * size.width + abs(dir.y) * size.height) / 2f
        return Brush.linearGradient(
            0f to Color.Black.copy(alpha = alpha),
            0.5f to Color.Transparent,
            1f to Color.Black.copy(alpha = alpha),
            start = center - reach,
            end = center + reach
        )
    }
    val firstBrush = flankBrush(angle)
    val secondBrush = flankBrush(angle + 90f)
    onDrawWithContent {
        drawContent()
        translate(inset, inset) {
            drawOutline(outline = outline, brush = firstBrush, style = stroke)
            drawOutline(outline = outline, brush = secondBrush, style = stroke)
        }
    }
}
