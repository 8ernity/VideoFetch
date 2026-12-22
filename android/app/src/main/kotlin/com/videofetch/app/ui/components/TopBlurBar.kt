package com.videofetch.app.ui.components

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.videofetch.app.ui.theme.LocalVfTokens
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/** Height of the solid part of the top bar (below the status bar). */
val TopBarContentHeight = 52.dp

/** Distance below the bar over which the blur fades to clear. */
private val TopBarFadeRun = 56.dp

/** Peak opacity of the readability scrim at the top of the strip. */
private const val ScrimPeak = 0.42f

private const val ScrimStops = 12

/**
 * Convx-style top bar: the page name is written over a progressive backdrop blur
 * that fades to clear below the bar. Pair it with `Modifier.hazeSource(hazeState)`
 * on the scrolling content underneath.
 */
@OptIn(ExperimentalHazeMaterialsApi::class, ExperimentalHazeApi::class)
@Composable
fun TopBlurBar(
    title: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVfTokens.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeight = statusTop + TopBarContentHeight + TopBarFadeRun
    val pageColor = tokens.background
    val scrim = remember(pageColor) { scrimBrush(pageColor) }
    val progressive = remember {
        HazeProgressive.verticalGradient(
            startIntensity = 1f,
            endIntensity = 0f,
            easing = EaseOutCubic,
            preferPerformance = true
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .hazeEffect(
                    state = hazeState,
                    style = HazeMaterials.ultraThin(pageColor)
                ) {
                    this.progressive = progressive
                    noiseFactor = 0f
                    inputScale = HazeInputScale.Fixed(0.5f)
                }
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(scrim)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(TopBarContentHeight)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = tokens.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun scrimBrush(scrimColor: Color) = Brush.verticalGradient(
    colorStops = Array(ScrimStops) { i ->
        val t = i / (ScrimStops - 1f)
        t to scrimColor.copy(alpha = ScrimPeak * (1f - EaseOutCubic.transform(t)))
    }
)
