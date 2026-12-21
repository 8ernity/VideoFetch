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
import com.videofetch.app.ui.theme.GlassTokens
import com.videofetch.app.ui.theme.LocalHazeState
import com.videofetch.app.ui.theme.LocalVfTokens
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Ambient multi-orb mesh backdrop so Convx Liquid Glass surfaces always have
 * rich color behind them to refract and blur.
 */
@Composable
fun AmbientGlassBackdrop(modifier: Modifier = Modifier) {
    val tokens = LocalVfTokens.current
    Canvas(modifier = modifier.fillMaxSize().background(tokens.background)) {
        val w = size.width
        val h = size.height
        val primaryAlpha = if (tokens.isDark) 0.24f else 0.20f
        val secondaryAlpha = if (tokens.isDark) 0.18f else 0.16f

        // Top-right primary orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tokens.accent.copy(alpha = primaryAlpha), Color.Transparent),
                center = Offset(w * 0.85f, h * 0.12f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.85f, h * 0.12f)
        )
        // Mid-left secondary orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tokens.accentSecondary.copy(alpha = secondaryAlpha), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.45f),
                radius = w * 0.80f
            ),
            radius = w * 0.80f,
            center = Offset(w * 0.12f, h * 0.45f)
        )
        // Bottom accent glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tokens.accent.copy(alpha = primaryAlpha * 0.7f), Color.Transparent),
                center = Offset(w * 0.65f, h * 0.92f),
                radius = w * 0.75f
            ),
            radius = w * 0.75f,
            center = Offset(w * 0.65f, h * 0.92f)
        )
    }
}

/**
 * Convx-inspired frosted Liquid Glass surface using Haze blur + specular rim gradient.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    strong: Boolean = false,
    elevation: Dp = 0.dp,
    accentTint: Color = Color.Unspecified,
    contentPadding: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalVfTokens.current
    val hazeState = LocalHazeState.current
    val baseFill = GlassTokens.glassTint(tokens.isDark, strong)
    val rimBrush = Brush.verticalGradient(
        colors = if (tokens.isDark) {
            listOf(GlassTokens.BorderDarkTop, GlassTokens.BorderDarkBottom)
        } else {
            listOf(GlassTokens.BorderLightTop, GlassTokens.BorderLightBottom)
        }
    )

    val blurRadius = if (tokens.highBlur) GlassTokens.CardBlurRadius else 10.dp
    val shadowColor = if (tokens.isDark) GlassTokens.ShadowDark else GlassTokens.ShadowLight

    val surfaceMod = modifier
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(elevation, shape, ambientColor = shadowColor, spotColor = shadowColor)
            } else Modifier
        )
        .clip(shape)
        .then(
            if (tokens.glassEnabled && hazeState != null) {
                val tintColor = if (accentTint != Color.Unspecified) accentTint.copy(alpha = 0.14f) else baseFill
                Modifier.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tokens.background,
                        tint = HazeTint(tintColor),
                        blurRadius = blurRadius,
                        noiseFactor = 0.04f
                    )
                )
            } else {
                val fallback = if (tokens.isDark) {
                    Color(0xFF1A1A1E).copy(alpha = 0.92f)
                } else {
                    Color.White.copy(alpha = 0.92f)
                }
                Modifier.background(fallback)
            }
        )
        .border(width = 1.dp, brush = rimBrush, shape = shape)
        .padding(contentPadding)

    Box(modifier = surfaceMod, content = content)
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
    val hazeState = LocalHazeState.current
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
        Modifier.background(
            Brush.linearGradient(
                colors = if (enabled) {
                    listOf(tokens.accent, tokens.accentSecondary)
                } else {
                    listOf(tokens.muted.copy(alpha = 0.25f), tokens.muted.copy(alpha = 0.18f))
                }
            )
        )
    } else if (tokens.glassEnabled && hazeState != null) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = tokens.background,
                tint = HazeTint(GlassTokens.glassTint(tokens.isDark, strong = true)),
                blurRadius = GlassTokens.NavBlurRadius
            )
        )
    } else {
        Modifier.background(GlassTokens.glassTint(tokens.isDark, strong = true))
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .clip(shape)
            .then(bgModifier)
            .border(1.dp, rimBrush, shape)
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
