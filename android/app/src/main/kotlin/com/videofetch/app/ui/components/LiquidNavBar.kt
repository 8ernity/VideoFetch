package com.videofetch.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.videofetch.app.data.AppTab
import com.videofetch.app.ui.backdrop.isRenderEffectSupported
import com.videofetch.app.ui.theme.GlassTokens
import com.videofetch.app.ui.theme.LocalHazeState
import com.videofetch.app.ui.theme.LocalLayerBackdrop
import com.videofetch.app.ui.theme.LocalVfTokens
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.HOME -> Icons.Rounded.Download
    AppTab.HISTORY -> Icons.Rounded.History
    AppTab.SETTINGS -> Icons.Rounded.Settings
    AppTab.HELP -> Icons.Rounded.HelpOutline
}

/**
 * Convx floating Liquid Glass bottom navigation capsule powered by the REAL
 * vendored AGSL RuntimeShader (lens refraction + RGB chromatic aberration +
 * depth effect + vibrancy + specular rim + live puck wash).
 */
@Composable
fun LiquidNavBar(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVfTokens.current
    val layerBackdrop = LocalLayerBackdrop.current
    val hazeState = LocalHazeState.current
    val tabs = AppTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val capsuleShape = RoundedCornerShape(percent = 50)

    val useRealLiquidGlass = tokens.glassEnabled && tokens.navBarGlassEnabled &&
        layerBackdrop != null && isRenderEffectSupported()

    val barModifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .height(66.dp)
        .then(
            if (useRealLiquidGlass) {
                Modifier.convxLiquidGlass(
                    backdrop = layerBackdrop!!,
                    shape = capsuleShape,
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
                    highlightOpacity = tokens.glassHighlightOpacity,
                    elevationDp = 24.dp
                )
            } else {
                val shadowColor = if (tokens.isDark) GlassTokens.ShadowDark else GlassTokens.ShadowLight
                Modifier
                    .shadow(22.dp, capsuleShape, ambientColor = shadowColor, spotColor = shadowColor)
                    .clip(capsuleShape)
                    .then(
                        if (tokens.glassEnabled && tokens.navBarGlassEnabled && hazeState != null) {
                            Modifier.hazeEffect(
                                state = hazeState,
                                style = HazeStyle(
                                    backgroundColor = tokens.background,
                                    tint = HazeTint(tokens.glassSurfaceTint.copy(alpha = (tokens.glassSurfaceOpacity + 0.04f).coerceIn(0.05f, 0.80f))),
                                    blurRadius = tokens.glassBlurDp
                                )
                            )
                        } else {
                            Modifier.background(
                                when {
                                    tokens.isDark && tokens.pureBlack -> Color(0xF0111113)
                                    tokens.isDark -> Color(0xE618181B)
                                    else -> Color(0xF0FFFFFF)
                                }
                            )
                        }
                    )
                    .border(1.dp, tokens.glassHighlightColor.copy(alpha = tokens.glassHighlightOpacity), capsuleShape)
            }
        )
        .padding(5.dp)

    Box(modifier = barModifier) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / tabs.size
            val puckOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = 0.78f
                ),
                label = "puck_slide"
            )

            // Sliding liquid glass selection puck
            Box(
                modifier = Modifier
                    .offset(x = puckOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(capsuleShape)
                    .background(tokens.glassPuckColor.copy(alpha = tokens.glassPuckOpacity.coerceIn(0f, 1f)))
                    .border(
                        width = 0.9.dp,
                        color = tokens.glassHighlightColor.copy(alpha = (tokens.glassHighlightOpacity * 0.9f).coerceIn(0.08f, 0.75f)),
                        shape = capsuleShape
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) tokens.accent else tokens.glassContentColor.copy(alpha = 0.72f),
                        label = "tab_tint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(capsuleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onTabSelected(tab) }
                            ),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = tab.icon(),
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
