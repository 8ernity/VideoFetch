package com.videofetch.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.videofetch.app.data.GlassStyle
import com.videofetch.app.ui.backdrop.Backdrop
import com.videofetch.app.ui.backdrop.drawBackdrop
import com.videofetch.app.ui.backdrop.effects.blur
import com.videofetch.app.ui.backdrop.effects.colorControls
import com.videofetch.app.ui.backdrop.effects.lens
import com.videofetch.app.ui.backdrop.highlight.Highlight
import com.videofetch.app.ui.backdrop.highlight.HighlightStyle
import com.videofetch.app.ui.backdrop.isRenderEffectSupported
import com.videofetch.app.ui.backdrop.shadow.Shadow
import com.videofetch.app.ui.theme.GlassTokens
import com.videofetch.app.ui.theme.LocalHazeState
import com.videofetch.app.ui.theme.LocalLayerBackdrop
import com.videofetch.app.ui.theme.LocalVfTokens
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private const val LENS_MAX_DP = 40f

/**
 * Ambient multi-orb mesh backdrop so Liquid Glass surfaces always have rich
 * color behind them to blur, saturate, and refract via AGSL.
 */
@Composable
fun AmbientGlassBackdrop(modifier: Modifier = Modifier) {
    val tokens = LocalVfTokens.current
    Canvas(modifier = modifier.fillMaxSize().background(tokens.background)) {
        if (!tokens.ambientOrbsEnabled) return@Canvas
        val w = size.width
        val h = size.height
        val vibrancyScale = (tokens.glassVibrancy / 2.0f).coerceIn(0.6f, 1.5f)
        val primaryAlpha = ((if (tokens.isDark) 0.30f else 0.24f) * vibrancyScale).coerceIn(0.10f, 0.48f)
        val secondaryAlpha = ((if (tokens.isDark) 0.22f else 0.18f) * vibrancyScale).coerceIn(0.08f, 0.38f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tokens.accent.copy(alpha = primaryAlpha), Color.Transparent),
                center = Offset(w * 0.85f, h * 0.12f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.85f, h * 0.12f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tokens.accentSecondary.copy(alpha = secondaryAlpha), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.45f),
                radius = w * 0.80f
            ),
            radius = w * 0.80f,
            center = Offset(w * 0.12f, h * 0.45f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tokens.accent.copy(alpha = primaryAlpha * 0.75f), Color.Transparent),
                center = Offset(w * 0.65f, h * 0.92f),
                radius = w * 0.75f
            ),
            radius = w * 0.75f,
            center = Offset(w * 0.65f, h * 0.92f)
        )
    }
}

/**
 * Shared modifier that applies Convx's REAL AGSL pixel-warping Liquid Glass pipeline
 * (Kyant0/backdrop v2.0.0): saturation vibrancy -> Gaussian blur -> SDF lens refraction
 * with RGB chromatic aberration & depth shading -> specular highlight rim -> tint wash.
 */
fun Modifier.convxLiquidGlass(
    backdrop: Backdrop,
    shape: Shape,
    enabled: Boolean,
    style: GlassStyle,
    vibrancy: Float,
    blurDp: Dp,
    lensHeight: Float,
    lensAmount: Float,
    chromaticAberration: Boolean,
    depthEffect: Boolean,
    surfaceTint: Color,
    surfaceOpacity: Float,
    highlightColor: Color,
    highlightOpacity: Float,
    elevationDp: Dp = 0.dp
): Modifier {
    if (!enabled || !isRenderEffectSupported() || shape !is CornerBasedShape) return this

    val effectiveAlpha = when (style) {
        GlassStyle.CLEAR -> (surfaceOpacity * 0.45f).coerceIn(0f, 0.35f)
        GlassStyle.FROSTED -> (surfaceOpacity + 0.08f).coerceIn(0.06f, 0.78f)
        GlassStyle.LIQUID -> surfaceOpacity.coerceIn(0f, 0.75f)
    }
    val tintWash = surfaceTint.copy(alpha = effectiveAlpha)

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            if (vibrancy != 1f) {
                colorControls(saturation = vibrancy.coerceIn(1f, 3f))
            }
            val blurPx = blurDp.toPx()
            if (blurPx > 0.25f) {
                blur(blurPx)
            }
            if (style == GlassStyle.LIQUID && lensHeight > 0.01f && lensAmount > 0.01f) {
                lens(
                    refractionHeight = (lensHeight * LENS_MAX_DP).dp.toPx(),
                    refractionAmount = (lensAmount * LENS_MAX_DP).dp.toPx(),
                    depthEffect = depthEffect,
                    chromaticAberration = chromaticAberration
                )
            }
        },
        highlight = {
            if (highlightOpacity <= 0.01f) null
            else Highlight(
                width = 1.dp,
                blurRadius = 0.75.dp,
                alpha = highlightOpacity.coerceIn(0f, 1f),
                style = HighlightStyle.Default(color = highlightColor)
            )
        },
        shadow = {
            if (elevationDp <= 0.dp) null
            else Shadow(radius = elevationDp, color = Color.Black.copy(alpha = 0.28f))
        },
        onDrawSurface = {
            if (tintWash.alpha > 0.005f) {
                drawRect(tintWash)
            }
        }
    )
}

/**
 * Convx Liquid Glass card backed by REAL AGSL RuntimeShader refraction & dispersion
 * on Android 12+/13+, with Haze/translucent fallback on older devices.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    strong: Boolean = false,
    elevation: Dp = 0.dp,
    accentTint: Color = Color.Unspecified,
    contentPadding: Dp? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalVfTokens.current
    val layerBackdrop = LocalLayerBackdrop.current
    val hazeState = LocalHazeState.current
    val resolvedCorner = tokens.cardCornerRadius
    val resolvedShape = shape ?: RoundedCornerShape(resolvedCorner)
    val resolvedPadding = contentPadding ?: tokens.cardPadding
    val surfaceOpacity = if (strong) (tokens.glassSurfaceOpacity + 0.04f).coerceIn(0f, 0.80f) else tokens.glassSurfaceOpacity
    val tint = if (accentTint != Color.Unspecified) accentTint else tokens.glassSurfaceTint
    val tintAlpha = if (accentTint != Color.Unspecified) 0.16f else surfaceOpacity

    val bgMod = if (tokens.glassEnabled && layerBackdrop != null && isRenderEffectSupported() && resolvedShape is CornerBasedShape) {
        modifier.convxLiquidGlass(
            backdrop = layerBackdrop,
            shape = resolvedShape,
            enabled = true,
            style = tokens.glassStyle,
            vibrancy = tokens.glassVibrancy,
            blurDp = tokens.glassBlurDp,
            lensHeight = tokens.glassLensHeight,
            lensAmount = tokens.glassLensAmount,
            chromaticAberration = tokens.glassChromaticAberration,
            depthEffect = tokens.glassDepthEffect,
            surfaceTint = tint,
            surfaceOpacity = tintAlpha,
            highlightColor = tokens.glassHighlightColor,
            highlightOpacity = tokens.glassHighlightOpacity,
            elevationDp = elevation
        )
    } else {
        val shadowColor = if (tokens.isDark) GlassTokens.ShadowDark else GlassTokens.ShadowLight
        modifier
            .then(
                if (elevation > 0.dp) Modifier.shadow(elevation, resolvedShape, ambientColor = shadowColor, spotColor = shadowColor)
                else Modifier
            )
            .clip(resolvedShape)
            .then(
                if (tokens.glassEnabled && hazeState != null) {
                    Modifier.hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = tokens.background,
                            tint = HazeTint(tint.copy(alpha = tintAlpha)),
                            blurRadius = tokens.glassBlurDp
                        )
                    )
                } else {
                    Modifier.background(
                        when {
                            tokens.isDark && tokens.pureBlack -> Color(0xFF141416)
                            tokens.isDark -> Color(0xFF1C1C1E).copy(alpha = 0.94f)
                            else -> Color.White.copy(alpha = 0.94f)
                        }
                    )
                }
            )
            .border(1.dp, tokens.glassHighlightColor.copy(alpha = tokens.glassHighlightOpacity), resolvedShape)
    }

    Box(modifier = bgMod.padding(resolvedPadding), content = content)
}

/**
 * Elastic capsule button modeled after Convx's LiquidButton.
 */
@Composable
fun LiquidPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = true,
    shape: Shape = RoundedCornerShape(percent = 50),
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalVfTokens.current
    val layerBackdrop = LocalLayerBackdrop.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "liquid_press"
    )

    val rimBrush = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = if (prominent) 0.45f else 0.25f), Color.White.copy(alpha = 0.06f))
    )

    val bgModifier = if (prominent) {
        Modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (enabled) listOf(tokens.accent, tokens.accentSecondary)
                    else listOf(tokens.muted.copy(alpha = 0.25f), tokens.muted.copy(alpha = 0.18f))
                )
            )
            .border(1.dp, rimBrush, shape)
    } else if (tokens.glassEnabled && layerBackdrop != null && isRenderEffectSupported() && shape is CornerBasedShape) {
        Modifier.convxLiquidGlass(
            backdrop = layerBackdrop,
            shape = shape,
            enabled = true,
            style = tokens.glassStyle,
            vibrancy = tokens.glassVibrancy,
            blurDp = tokens.glassBlurDp,
            lensHeight = tokens.glassLensHeight,
            lensAmount = tokens.glassLensAmount,
            chromaticAberration = tokens.glassChromaticAberration,
            depthEffect = tokens.glassDepthEffect,
            surfaceTint = tokens.glassSurfaceTint,
            surfaceOpacity = tokens.glassSurfaceOpacity,
            highlightColor = tokens.glassHighlightColor,
            highlightOpacity = tokens.glassHighlightOpacity
        )
    } else {
        Modifier
            .clip(shape)
            .background(GlassTokens.glassTint(tokens.isDark, strong = true))
            .border(1.dp, rimBrush, shape)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .then(bgModifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}
