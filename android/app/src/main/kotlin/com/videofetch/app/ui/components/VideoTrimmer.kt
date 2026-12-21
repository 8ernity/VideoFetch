package com.videofetch.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.videofetch.app.ui.theme.LocalVfTokens
import java.util.Locale

@Composable
fun VideoTrimmerCard(
    durationSeconds: Long,
    enabled: Boolean,
    range: ClosedFloatingPointRange<Float>,
    onEnabledChange: (Boolean) -> Unit,
    onRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVfTokens.current
    if (durationSeconds <= 1L) return

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCut,
                        contentDescription = null,
                        tint = tokens.accent
                    )
                    Column {
                        Text(
                            text = "Trim Video",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.title
                        )
                        Text(
                            text = if (enabled) {
                                "${formatDuration(range.start.toLong())} → ${formatDuration(range.endInclusive.toLong())}"
                            } else {
                                "Download full duration (${formatDuration(durationSeconds)})"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = tokens.accent
                    )
                )
            }

            if (enabled) {
                Spacer(Modifier.height(10.dp))
                RangeSlider(
                    value = range,
                    onValueChange = onRangeChange,
                    valueRange = 0f..durationSeconds.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.accent,
                        activeTrackColor = tokens.accent,
                        inactiveTrackColor = tokens.muted.copy(alpha = 0.25f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Start: ${formatDuration(range.start.toLong())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.body,
                        fontWeight = FontWeight.Medium
                    )
                    val clipLen = (range.endInclusive - range.start).toLong().coerceAtLeast(0L)
                    Text(
                        text = "Clip: ${formatDuration(clipLen)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "End: ${formatDuration(range.endInclusive.toLong())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.body,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

fun formatDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    } else {
        String.format(Locale.US, "%02d:%02d", m, sec)
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
